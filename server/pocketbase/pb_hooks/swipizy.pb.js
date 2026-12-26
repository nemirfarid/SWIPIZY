/// <reference path="../pb_data/types.d.ts" />
// SWIPIZY — routes et vérifications du serveur. La logique est dans swipizy.js et prix.js,
// chargés dans chaque fonction (PocketBase n'y voit pas le reste de ce fichier).

// ---------- Comptes : seuls des grossistes s'inscrivent dans l'appli ----------

onRecordCreateRequest((e) => {
  if (!e.hasSuperuserAuth()) {
    const s = require(`${__hooks}/swipizy.js`);
    const tel = require(`${__hooks}/prix.js`).telephoneMobile(e.record.get("telephone"));
    if (!tel) s.fail("Indiquez un numéro de mobile (05, 06 ou 07).");
    const entreprise = s.texte(e.record.get("entreprise"));
    if (entreprise.length < 2) s.fail("Indiquez le nom de votre commerce.");
    const w = e.record.getInt("wilayaCode");
    if (!(w >= 1 && w <= 69)) s.fail("Choisissez votre wilaya.");
    e.record.set("telephone", tel);
    e.record.set("entreprise", entreprise);
    // Le rôle n'est jamais choisi par l'appli : le gérant valide chaque grossiste.
    e.record.set("role", "");
    e.record.set("statutGrossiste", "EN_ATTENTE");
    e.record.set("motifRefus", "");
  }
  e.next();
}, "users");

onRecordUpdateRequest((e) => {
  if (!e.hasSuperuserAuth()) {
    const avant = e.record.original();
    for (const k of ["role", "statutGrossiste", "motifRefus"]) e.record.set(k, avant.get(k));
  }
  e.next();
}, "users");

// ---------- Produits ----------

onRecordCreateRequest((e) => {
  if (!e.hasSuperuserAuth()) require(`${__hooks}/swipizy.js`).preparerNouveauProduit(e.record, e.requestInfo().body, e.auth);
  e.next();
}, "produits");

onRecordUpdateRequest((e) => {
  if (!e.hasSuperuserAuth()) require(`${__hooks}/swipizy.js`).preparerModificationProduit(e.app, e.record, e.requestInfo().body);
  e.next();
}, "produits");

// ---------- Routes publiques ----------

// Page de santé : http://ADRESSE:8090/api/swipizy/sante
routerAdd("GET", "/api/swipizy/sante", (e) => {
  try {
    const row = new DynamicModel({ n: 0 });
    $app.db().newQuery("SELECT COUNT(*) AS n FROM produits WHERE statut = 'PUBLIE'").one(row);
    return e.json(200, { etat: "ok", produitsPublies: row.n, heure: new Date().toISOString() });
  } catch (_) {
    return e.json(503, { etat: "panne", heure: new Date().toISOString() });
  }
});

// Prix de la livraison, affichés à la cliente avant qu'elle commande.
routerAdd("GET", "/api/swipizy/livraison", (e) => {
  const r = require(`${__hooks}/swipizy.js`).reglages(e.app);
  return e.json(200, { domicileDzd: r.livraisonDomicileDzd, relaisDzd: r.livraisonRelaisDzd });
});

// Commande d'une cliente, sans compte, paiement à la livraison.
routerAdd("POST", "/api/swipizy/commander", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  return e.json(200, s.commander(e.app, e.requestInfo().body));
});

// Suivi : le code de la commande et le téléphone utilisé.
routerAdd("GET", "/api/swipizy/suivi", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  const q = e.requestInfo().query;
  const code = s.texte(q.code).toUpperCase();
  const tel = require(`${__hooks}/prix.js`).telephoneMobile(q.telephone);
  if (!/^[A-Z0-9]{8}$/.test(code) || !tel) throw new NotFoundError("Commande introuvable.");
  let c;
  try { c = e.app.findFirstRecordByFilter("commandes", "code = {:c} && telephone = {:t}", { c: code, t: tel }); }
  catch (_) { throw new NotFoundError("Commande introuvable."); }
  return e.json(200, require(`${__hooks}/premium.js`).suiviComplet(e.app, c));
});

// ---------- Grossiste ----------

routerAdd("GET", "/api/swipizy/grossiste/produits", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGrossiste(e);
  const list = e.app.findRecordsByFilter("produits", "grossiste = {:g}", "-created", 200, 0, { g: e.auth.id });
  const stats = require(`${__hooks}/premium.js`).statsGrossiste(e.app, e.auth.id, list);
  return e.json(200, { items: list.map((r) => Object.assign(s.produitPourGrossiste(r), { stats: stats[r.id] })) });
});

routerAdd("GET", "/api/swipizy/grossiste/commandes", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGrossiste(e);
  // Le grossiste voit les commandes une fois confirmées par téléphone par le gérant.
  const list = e.app.findRecordsByFilter("commandes",
    "grossiste = {:g} && (statut = 'TRANSMISE' || statut = 'EXPEDIEE' || statut = 'LIVREE' || statut = 'RETOURNEE')",
    "-updated", 200, 0, { g: e.auth.id });
  return e.json(200, { items: list.map((r) => s.commandePourGrossiste(r)) });
});

// Le grossiste a remis le colis au livreur.
routerAdd("POST", "/api/swipizy/grossiste/colis-remis", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGrossiste(e);
  const c = s.changerStatut(e.app, s.texte(e.requestInfo().body.id), "EXPEDIEE", "GROSSISTE", e.auth.id);
  return e.json(200, s.commandePourGrossiste(c));
});

// ---------- Gérant ----------

routerAdd("GET", "/api/swipizy/gerant/produits", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const statut = s.texte(e.requestInfo().query.statut);
  const ok = ["A_PRIXER", "PUBLIE", "MARGE_TROP_FAIBLE", "REFUSE", "RETIRE"].indexOf(statut) >= 0;
  const list = ok
    ? e.app.findRecordsByFilter("produits", "statut = {:s}", "-updated", 200, 0, { s: statut })
    : e.app.findRecordsByFilter("produits", "", "-updated", 200, 0);
  return e.json(200, { items: list.map((r) => s.produitPourGerant(e.app, r)) });
});

// Le gérant entre les 3 prix relevés en boutique : le serveur calcule et publie si la marge suffit.
routerAdd("POST", "/api/swipizy/gerant/prixer", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  let p;
  try { p = e.app.findRecordById("produits", s.texte(b.id)); } catch (_) { throw new NotFoundError("Produit introuvable."); }
  if (p.getString("statut") === "RETIRE") s.fail("Le grossiste a retiré ce produit de la vente.");
  const m = Array.isArray(b.prixMarche) ? b.prixMarche : [];
  for (let i = 0; i < 3; i++) {
    const n = s.entier(m[i]);
    if (!(n > 0 && n <= 100000000)) s.fail("Entrez les 3 prix relevés en boutique.");
    p.set("prixMarche" + (i + 1) + "Dzd", n);
  }
  const sources = s.texte(b.sources);
  if (sources.length > 600) s.fail("Les sources sont trop longues.");
  p.set("sourcesMarche", sources);
  // Facultatif : titre et description en arabe, mots-clés de recherche (darija comprise).
  if (b.titreAr !== undefined) p.set("titreAr", s.texte(b.titreAr).slice(0, 90));
  if (b.descriptionAr !== undefined) p.set("descriptionAr", s.texte(b.descriptionAr).slice(0, 1200));
  if (b.motsCles !== undefined) p.set("motsCles", s.texte(b.motsCles).slice(0, 300));
  const r = s.appliquerPrix(e.app, p);
  e.app.save(p);
  return e.json(200, { calcul: r, produit: s.produitPourGerant(e.app, p) });
});

routerAdd("POST", "/api/swipizy/gerant/refuser", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  let p;
  try { p = e.app.findRecordById("produits", s.texte(b.id)); } catch (_) { throw new NotFoundError("Produit introuvable."); }
  const motif = s.texte(b.motif);
  if (motif.length < 3 || motif.length > 300) s.fail("Expliquez au grossiste pourquoi.");
  p.set("statut", "REFUSE");
  p.set("motif", motif);
  e.app.save(p);
  return e.json(200, s.produitPourGerant(e.app, p));
});

routerAdd("GET", "/api/swipizy/gerant/commandes", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const statut = s.texte(e.requestInfo().query.statut);
  const valides = ["NOUVELLE", "CONFIRMEE", "TRANSMISE", "EXPEDIEE", "LIVREE", "RETOURNEE", "ANNULEE"];
  const list = valides.indexOf(statut) >= 0
    ? e.app.findRecordsByFilter("commandes", "statut = {:s}", "-created", 300, 0, { s: statut })
    : e.app.findRecordsByFilter("commandes", "", "-created", 300, 0);
  return e.json(200, { items: require(`${__hooks}/premium.js`).commandesAvecHistorique(e.app, list) });
});

routerAdd("POST", "/api/swipizy/gerant/commande-statut", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  const c = s.changerStatut(e.app, s.texte(b.id), s.texte(b.statut), "GERANT", "");
  return e.json(200, require(`${__hooks}/premium.js`).commandesAvecHistorique(e.app, [c])[0]);
});

routerAdd("GET", "/api/swipizy/gerant/grossistes", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const list = e.app.findRecordsByFilter("users", "statutGrossiste != ''", "-created", 300, 0);
  return e.json(200, { items: list.map((u) => s.grossistePourGerant(u)) });
});

routerAdd("POST", "/api/swipizy/gerant/grossiste-decision", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  let u;
  try { u = e.app.findRecordById("users", s.texte(b.id)); } catch (_) { throw new NotFoundError("Compte introuvable."); }
  if (u.getString("role") === "GERANT") s.fail("Ce compte est celui d'un gérant.");
  if (b.accepter === true) {
    u.set("role", "GROSSISTE");
    u.set("statutGrossiste", "VALIDE");
    u.set("motifRefus", "");
  } else {
    const motif = s.texte(b.motif);
    if (motif.length < 3) s.fail("Expliquez au grossiste pourquoi.");
    u.set("role", "");
    u.set("statutGrossiste", "REFUSE");
    u.set("motifRefus", motif.slice(0, 300));
  }
  e.app.save(u);
  if (b.accepter === true) require(`${__hooks}/premium.js`).recopierVendeur(e.app, u);
  return e.json(200, s.grossistePourGerant(u));
});

routerAdd("GET", "/api/swipizy/gerant/reglages", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  return e.json(200, s.reglages(e.app));
});

routerAdd("POST", "/api/swipizy/gerant/reglages", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  const limites = {
    ecartDzd: [0, 100000], arrondiDzd: [1, 1000], margeMinDzd: [0, 1000000], tauxRefusPct: [0, 90],
    fraisRetourDzd: [0, 100000], livraisonDomicileDzd: [0, 100000], livraisonRelaisDzd: [0, 100000],
    delaiReclamationJours: [1, 30],
  };
  const r = e.app.findFirstRecordByFilter("reglages", "cle = 'principal'");
  for (const k in limites) {
    if (b[k] === undefined || b[k] === null || b[k] === "") continue;
    const n = s.entier(b[k]);
    if (!(n >= limites[k][0] && n <= limites[k][1])) s.fail("Valeur hors limites : " + k + ".");
    r.set(k, n);
  }
  e.app.save(r);
  return e.json(200, s.reglages(e.app));
});

// ---------- Fonctions premium (avis, garantie, recherche, vitrine, partage) ----------

// Un produit publié, pour un lien partagé.
routerAdd("GET", "/api/swipizy/produit", (e) => {
  const x = require(`${__hooks}/premium.js`);
  let p;
  try { p = e.app.findRecordById("produits", require(`${__hooks}/swipizy.js`).texte(e.requestInfo().query.id)); } catch (_) { throw new NotFoundError("Produit introuvable."); }
  if (p.getString("statut") !== "PUBLIE") throw new NotFoundError("Ce produit n'est plus en vente.");
  return e.json(200, x.produitPublic(p));
});

routerAdd("GET", "/api/swipizy/recherche", (e) => {
  return e.json(200, require(`${__hooks}/premium.js`).recherche(e.app, e.requestInfo().query));
});

routerAdd("GET", "/api/swipizy/vitrine", (e) => {
  return e.json(200, require(`${__hooks}/premium.js`).vitrine(e.app, e.requestInfo().query.id));
});

routerAdd("GET", "/api/swipizy/avis", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  return e.json(200, require(`${__hooks}/premium.js`).avisDuProduit(e.app, s.texte(e.requestInfo().query.produit)));
});

// Avis d'une cliente (code + téléphone d'une commande livrée), photo facultative.
routerAdd("POST", "/api/swipizy/avis", (e) => {
  return e.json(200, require(`${__hooks}/premium.js`).deposerAvis(e));
});

// Garantie SWIPIZY : signaler un problème après la livraison.
routerAdd("POST", "/api/swipizy/reclamation", (e) => {
  return e.json(200, require(`${__hooks}/premium.js`).deposerReclamation(e));
});

// Compteurs anonymes : vue, partage, favori.
routerAdd("POST", "/api/swipizy/stat", (e) => {
  return e.json(200, require(`${__hooks}/premium.js`).compter(e.app, e.requestInfo().body));
});

// Page web d'un produit partagé : http://ADRESSE/p/ID
routerAdd("GET", "/p/{id}", (e) => {
  const r = e.request;
  const base = (r.tls ? "https://" : "http://") + r.host;
  return e.html(200, require(`${__hooks}/premium.js`).pageProduit(e.app, e.request.pathValue("id"), base));
});

routerAdd("POST", "/api/swipizy/gerant/appel", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  return e.json(200, require(`${__hooks}/premium.js`).noterAppel(e.app, e.requestInfo().body.id));
});

routerAdd("POST", "/api/swipizy/gerant/grossiste-verifier", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const b = e.requestInfo().body;
  const u = require(`${__hooks}/premium.js`).verifierGrossiste(e.app, b.id, b.verifie === true);
  return e.json(200, s.grossistePourGerant(u));
});

routerAdd("GET", "/api/swipizy/gerant/avis", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const x = require(`${__hooks}/premium.js`);
  const statut = s.texte(e.requestInfo().query.statut) || "EN_ATTENTE";
  const list = e.app.findRecordsByFilter("avis", "statut = {:s}", "-created", 200, 0, { s: statut });
  return e.json(200, { items: list.map((a) => x.avisPourGerant(e.app, a)) });
});

routerAdd("POST", "/api/swipizy/gerant/avis-decision", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const x = require(`${__hooks}/premium.js`);
  const b = e.requestInfo().body;
  let a;
  try { a = e.app.findRecordById("avis", s.texte(b.id)); } catch (_) { throw new NotFoundError("Avis introuvable."); }
  a.set("statut", b.publier === true ? "PUBLIE" : "REFUSE");
  e.app.save(a);
  x.recalculerNote(e.app, a.getString("produit"));
  return e.json(200, x.avisPourGerant(e.app, a));
});

routerAdd("GET", "/api/swipizy/gerant/reclamations", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const x = require(`${__hooks}/premium.js`);
  const statut = s.texte(e.requestInfo().query.statut);
  const list = ["OUVERTE", "ACCEPTEE", "REFUSEE"].indexOf(statut) >= 0
    ? e.app.findRecordsByFilter("reclamations", "statut = {:s}", "-created", 200, 0, { s: statut })
    : e.app.findRecordsByFilter("reclamations", "", "-created", 200, 0);
  return e.json(200, { items: list.map((r) => x.reclamationPourGerant(e.app, r)) });
});

routerAdd("POST", "/api/swipizy/gerant/reclamation-decision", (e) => {
  const s = require(`${__hooks}/swipizy.js`);
  s.exigerGerant(e);
  const x = require(`${__hooks}/premium.js`);
  const b = e.requestInfo().body;
  let r;
  try { r = e.app.findRecordById("reclamations", s.texte(b.id)); } catch (_) { throw new NotFoundError("Réclamation introuvable."); }
  const reponse = s.texte(b.reponse);
  if (reponse.length < 3 || reponse.length > 600) s.fail("Écrivez la solution proposée à la cliente.");
  r.set("statut", b.accepter === true ? "ACCEPTEE" : "REFUSEE");
  r.set("reponse", reponse);
  e.app.save(r);
  return e.json(200, x.reclamationPourGerant(e.app, r));
});
