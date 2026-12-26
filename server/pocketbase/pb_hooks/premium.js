// SWIPIZY — fonctions « premium » (chargé par swipizy.pb.js, dans chaque fonction).
// Avis vérifiés, Garantie SWIPIZY, recherche, vitrine des grossistes, page de partage,
// statistiques anonymes et historique des numéros pour le gérant.

const s = require(`${__hooks}/swipizy.js`);
const prix = require(`${__hooks}/prix.js`);

const MOTIFS = ["ABIME", "DIFFERENT", "INCOMPLET", "AUTRE"];

/** Photo envoyée avec le formulaire, ou null (une requête JSON n'a pas de fichier). */
function photoEnvoyee(e) {
  try {
    const f = e.findUploadedFiles("photo");
    return f && f.length > 0 ? f[0] : null;
  } catch (_) {
    return null;
  }
}

/** Valeur d'un champ de formulaire (multipart ou JSON) : PocketBase peut donner une liste. */
function champ(body, k) {
  const v = body ? body[k] : undefined;
  return s.texte(Array.isArray(v) ? v[0] : v);
}

/** Ce que les clientes voient d'un produit : jamais de prix de gros, de marge ni de compteur. */
function produitPublic(rec) {
  return {
    id: rec.id,
    titre: rec.getString("titre"),
    description: rec.getString("description"),
    titreAr: rec.getString("titreAr"),
    descriptionAr: rec.getString("descriptionAr"),
    categorie: rec.getString("categorie"),
    video: rec.getString("video"),
    affiche: rec.getString("affiche"),
    stock: rec.getInt("stock"),
    prixDetailDzd: rec.getInt("prixDetailDzd"),
    grossiste: rec.getString("grossiste"),
    vendeurNom: rec.getString("vendeurNom"),
    vendeurVerifie: rec.getBool("vendeurVerifie"),
    noteX10: rec.getInt("noteX10"),
    nbAvis: rec.getInt("nbAvis"),
  };
}

/** Commande d'une cliente retrouvée avec son code et son téléphone (comme le suivi). */
function commandeDeCliente(app, code, telephone) {
  const c = s.texte(code).toUpperCase();
  const t = prix.telephoneMobile(telephone);
  if (!/^[A-Z0-9]{8}$/.test(c) || !t) throw new NotFoundError("Commande introuvable.");
  try {
    return app.findFirstRecordByFilter("commandes", "code = {:c} && telephone = {:t}", { c: c, t: t });
  } catch (_) {
    throw new NotFoundError("Commande introuvable.");
  }
}

function prenomDe(nom) {
  const p = s.texte(nom).split(/\s+/)[0] || "";
  return p.slice(0, 20);
}

function reclamationDe(app, commandeId) {
  try { return app.findFirstRecordByFilter("reclamations", "commande = {:c}", { c: commandeId }); } catch (_) { return null; }
}

/** Jours écoulés depuis la livraison, ou -1 quand la commande n'est pas livrée. */
function joursDepuisLivraison(rec) {
  if (rec.getString("statut") !== "LIVREE") return -1;
  const d = rec.getString("livreeLe") || rec.getString("updated");
  const t = Date.parse(String(d).replace(" ", "T"));
  if (!Number.isFinite(t)) return 0;
  return Math.floor((Date.now() - t) / 86400000);
}

/** Suivi complet pour la cliente : statut, avis déjà donné, garantie. */
function suiviComplet(app, rec) {
  const out = s.suivi(rec);
  const livree = rec.getString("statut") === "LIVREE";
  const delai = s.reglages(app).delaiReclamationJours;
  const jours = joursDepuisLivraison(rec);
  const r = reclamationDe(app, rec.id);
  out.livreeLe = rec.getString("livreeLe");
  out.avisDonne = rec.getBool("avisDonne");
  out.peutDonnerAvis = livree && !rec.getBool("avisDonne");
  out.peutReclamer = livree && !r && jours >= 0 && jours <= delai;
  out.delaiReclamationJours = delai;
  out.reclamation = r ? { statut: r.getString("statut"), reponse: r.getString("reponse") } : null;
  return out;
}

/** Recalcule la note moyenne et le nombre d'avis publiés d'un produit. */
function recalculerNote(app, produitId) {
  const row = new DynamicModel({ n: 0, somme: 0 });
  app.db().newQuery("SELECT COUNT(*) AS n, COALESCE(SUM(note), 0) AS somme FROM avis WHERE produit = {:p} AND statut = 'PUBLIE'")
    .bind({ p: produitId }).one(row);
  let p;
  try { p = app.findRecordById("produits", produitId); } catch (_) { return; }
  p.set("nbAvis", row.n);
  p.set("noteX10", row.n > 0 ? Math.round((row.somme * 10) / row.n) : 0);
  app.saveNoValidate(p);
}

/** Avis d'une cliente sur une commande livrée. La photo est facultative. */
function deposerAvis(e) {
  const app = e.app;
  const b = e.requestInfo().body || {};
  const c = commandeDeCliente(app, champ(b, "code"), champ(b, "telephone"));
  if (c.getString("statut") !== "LIVREE") s.fail("Vous pourrez donner votre avis une fois la commande livrée.");
  if (c.getBool("avisDonne")) s.fail("Vous avez déjà donné votre avis sur cette commande. Merci !");
  const note = s.entier(champ(b, "note"));
  if (!(note >= 1 && note <= 5)) s.fail("Choisissez une note de 1 à 5 étoiles.");
  const texte = champ(b, "texte");
  if (texte.length > 300) s.fail("Votre avis est trop long (300 caractères au plus).");
  const a = new Record(app.findCollectionByNameOrId("avis"));
  a.set("commande", c.id);
  a.set("produit", c.getString("produit"));
  a.set("grossiste", c.getString("grossiste"));
  a.set("prenom", prenomDe(c.getString("nom")));
  a.set("note", note);
  a.set("texte", texte);
  a.set("statut", "EN_ATTENTE");
  const photo = photoEnvoyee(e);
  if (photo) a.set("photo", photo);
  app.runInTransaction((tx) => {
    tx.save(a);
    const c2 = tx.findRecordById("commandes", c.id);
    c2.set("avisDonne", true);
    tx.save(c2);
  });
  return { ok: true, message: "Merci ! Votre avis sera visible après vérification." };
}

function avisPublic(a) {
  return {
    id: a.id,
    prenom: a.getString("prenom"),
    note: a.getInt("note"),
    texte: a.getString("texte"),
    photo: a.getString("photo"),
    created: a.getString("created"),
  };
}

function avisDuProduit(app, produitId) {
  let p;
  try { p = app.findRecordById("produits", produitId); } catch (_) { throw new NotFoundError("Produit introuvable."); }
  const list = app.findRecordsByFilter("avis", "produit = {:p} && statut = 'PUBLIE'", "-created", 30, 0, { p: produitId });
  return { noteX10: p.getInt("noteX10"), nbAvis: p.getInt("nbAvis"), items: list.map(avisPublic) };
}

function avisPourGerant(app, a) {
  const out = avisPublic(a);
  out.statut = a.getString("statut");
  out.produit = a.getString("produit");
  try { out.titreProduit = app.findRecordById("produits", a.getString("produit")).getString("titre"); } catch (_) { out.titreProduit = ""; }
  return out;
}

/** Réclamation « Garantie SWIPIZY » : commande livrée depuis peu, une seule par commande. */
function deposerReclamation(e) {
  const app = e.app;
  const b = e.requestInfo().body || {};
  const c = commandeDeCliente(app, champ(b, "code"), champ(b, "telephone"));
  const suivi = suiviComplet(app, c);
  if (c.getString("statut") !== "LIVREE") s.fail("La garantie commence à la livraison.");
  if (suivi.reclamation) s.fail("Un problème est déjà signalé pour cette commande. Nous vous appelons.");
  if (!suivi.peutReclamer) s.fail("Le délai de " + suivi.delaiReclamationJours + " jours après la livraison est passé.");
  const motif = champ(b, "motif");
  if (MOTIFS.indexOf(motif) < 0) s.fail("Choisissez le problème.");
  const texte = champ(b, "texte");
  if (texte.length < 5 || texte.length > 600) s.fail("Décrivez le problème en quelques mots.");
  const r = new Record(app.findCollectionByNameOrId("reclamations"));
  r.set("commande", c.id);
  r.set("motif", motif);
  r.set("texte", texte);
  r.set("statut", "OUVERTE");
  r.set("reponse", "");
  const photo = photoEnvoyee(e);
  if (photo) r.set("photo", photo);
  app.save(r);
  return { ok: true, message: "Problème signalé. Nous vous appelons pour trouver une solution." };
}

function reclamationPourGerant(app, r) {
  const out = {
    id: r.id,
    motif: r.getString("motif"),
    texte: r.getString("texte"),
    photo: r.getString("photo"),
    statut: r.getString("statut"),
    reponse: r.getString("reponse"),
    created: r.getString("created"),
  };
  try {
    const c = app.findRecordById("commandes", r.getString("commande"));
    out.commande = s.commandePourGerant(c);
  } catch (_) {
    out.commande = null;
  }
  return out;
}

/** Livrées, retournées et annulées par numéro de téléphone (pour repérer les refus répétés). */
function historiques(app, telephones) {
  const out = {};
  const uniques = [];
  for (const t of telephones) if (t && uniques.indexOf(t) < 0) uniques.push(t);
  for (const t of uniques) {
    const row = new DynamicModel({ livrees: 0, retournees: 0, annulees: 0 });
    app.db().newQuery(
      "SELECT COALESCE(SUM(CASE WHEN statut = 'LIVREE' THEN 1 ELSE 0 END), 0) AS livrees, " +
      "COALESCE(SUM(CASE WHEN statut = 'RETOURNEE' THEN 1 ELSE 0 END), 0) AS retournees, " +
      "COALESCE(SUM(CASE WHEN statut = 'ANNULEE' THEN 1 ELSE 0 END), 0) AS annulees FROM commandes WHERE telephone = {:t}",
    ).bind({ t: t }).one(row);
    out[t] = { livrees: row.livrees || 0, retournees: row.retournees || 0, annulees: row.annulees || 0 };
  }
  return out;
}

/** Liste des commandes du gérant, avec l'historique du numéro et un signal « à risque ». */
function commandesAvecHistorique(app, list) {
  const h = historiques(app, list.map((c) => c.getString("telephone")));
  return list.map((c) => {
    const out = s.commandePourGerant(c);
    const x = h[c.getString("telephone")] || { livrees: 0, retournees: 0, annulees: 0 };
    out.historique = x;
    out.aRisque = x.retournees >= 2;
    return out;
  });
}

/** Le gérant a appelé la cliente (sans réponse ou pour confirmer). */
function noterAppel(app, id) {
  let c;
  try { c = app.findRecordById("commandes", s.texte(id)); } catch (_) { throw new NotFoundError("Commande introuvable."); }
  c.set("tentativesAppel", c.getInt("tentativesAppel") + 1);
  c.set("dernierAppel", new DateTime());
  app.save(c);
  return commandesAvecHistorique(app, [c])[0];
}

/** Badge « grossiste vérifié » : donné par le gérant, recopié sur tous ses produits. */
function verifierGrossiste(app, id, verifie) {
  let u;
  try { u = app.findRecordById("users", s.texte(id)); } catch (_) { throw new NotFoundError("Compte introuvable."); }
  if (u.getString("role") !== "GROSSISTE" || u.getString("statutGrossiste") !== "VALIDE") s.fail("Validez d'abord ce grossiste.");
  u.set("verifieLe", verifie ? new DateTime() : "");
  app.save(u);
  recopierVendeur(app, u);
  return u;
}

/** Nom et badge du vendeur recopiés sur ses produits (le fil n'a pas accès aux comptes). */
function recopierVendeur(app, u) {
  const nom = u.getString("entreprise") || u.getString("name");
  const verifie = !!u.getString("verifieLe");
  const list = app.findRecordsByFilter("produits", "grossiste = {:g}", "", 0, 0, { g: u.id });
  for (const p of list) {
    p.set("vendeurNom", nom);
    p.set("vendeurVerifie", verifie);
    app.saveNoValidate(p);
  }
}

/** Vitrine publique d'un grossiste : nom commercial, badge, note, ventes. Jamais de téléphone. */
function vitrine(app, id) {
  let u;
  try { u = app.findRecordById("users", s.texte(id)); } catch (_) { throw new NotFoundError("Vendeur introuvable."); }
  if (u.getString("role") !== "GROSSISTE" || u.getString("statutGrossiste") !== "VALIDE") throw new NotFoundError("Vendeur introuvable.");
  const notes = new DynamicModel({ n: 0, somme: 0 });
  app.db().newQuery("SELECT COUNT(*) AS n, COALESCE(SUM(note), 0) AS somme FROM avis WHERE grossiste = {:g} AND statut = 'PUBLIE'")
    .bind({ g: u.id }).one(notes);
  const ventes = new DynamicModel({ n: 0 });
  app.db().newQuery("SELECT COUNT(*) AS n FROM commandes WHERE grossiste = {:g} AND statut = 'LIVREE'").bind({ g: u.id }).one(ventes);
  const produits = app.findRecordsByFilter("produits", "grossiste = {:g} && statut = 'PUBLIE' && stock > 0", "-publieLe", 60, 0, { g: u.id });
  return {
    id: u.id,
    nom: u.getString("entreprise") || u.getString("name"),
    verifie: !!u.getString("verifieLe"),
    wilayaCode: u.getInt("wilayaCode"),
    depuis: u.getString("created"),
    noteX10: notes.n > 0 ? Math.round((notes.somme * 10) / notes.n) : 0,
    nbAvis: notes.n,
    ventes: ventes.n,
    produits: produits.map(produitPublic),
  };
}

/** Recherche : titre et description (français et arabe), mots-clés du gérant, nom du vendeur. */
function recherche(app, q) {
  const mots = s.texte(q.q).toLowerCase().split(/\s+/).filter((m) => m.length >= 2).slice(0, 5);
  const params = {};
  const filtres = ["statut = 'PUBLIE'", "stock > 0"];
  mots.forEach((m, i) => {
    params["m" + i] = m;
    filtres.push("(titre ~ {:m" + i + "} || description ~ {:m" + i + "} || titreAr ~ {:m" + i + "} || descriptionAr ~ {:m" + i +
      "} || motsCles ~ {:m" + i + "} || vendeurNom ~ {:m" + i + "})");
  });
  const cat = s.texte(q.categorie);
  if (cat) { params.cat = cat; filtres.push("categorie = {:cat}"); }
  const max = s.entier(q.prixMax);
  if (max > 0) { params.max = max; filtres.push("prixDetailDzd <= {:max}"); }
  const tri = s.texte(q.tri) === "prix" ? "prixDetailDzd" : "-publieLe";
  const list = app.findRecordsByFilter("produits", filtres.join(" && "), tri, 60, 0, params);
  return { items: list.map(produitPublic) };
}

const TYPES_STAT = { vue: "nbVues", partage: "nbPartages", favori: "nbFavoris" };

/** Compteurs anonymes (vues, partages, favoris) pour les statistiques des grossistes. */
function compter(app, body) {
  const b = body || {};
  const colonne = TYPES_STAT[s.texte(b.type)];
  if (!colonne) s.fail("Type inconnu.");
  const id = s.texte(b.produit);
  if (!/^[a-z0-9]{15}$/.test(id)) s.fail("Produit inconnu.");
  const delta = s.texte(b.type) === "favori" && b.retire === true ? -1 : 1;
  app.db().newQuery("UPDATE produits SET " + colonne + " = MAX(0, " + colonne + " + {:d}) WHERE id = {:id} AND statut = 'PUBLIE'")
    .bind({ d: delta, id: id }).execute();
  return { ok: true };
}

/** Statistiques du grossiste par produit : vues, partages, favoris, commandes, livrées, refusées. */
function statsGrossiste(app, grossisteId, produits) {
  const out = {};
  for (const p of produits) {
    const row = new DynamicModel({ commandes: 0, livrees: 0, retournees: 0 });
    app.db().newQuery(
      "SELECT COUNT(*) AS commandes, COALESCE(SUM(CASE WHEN statut = 'LIVREE' THEN 1 ELSE 0 END), 0) AS livrees, " +
      "COALESCE(SUM(CASE WHEN statut = 'RETOURNEE' THEN 1 ELSE 0 END), 0) AS retournees FROM commandes " +
      "WHERE grossiste = {:g} AND produit = {:p} AND statut != 'ANNULEE'",
    ).bind({ g: grossisteId, p: p.id }).one(row);
    out[p.id] = {
      vues: p.getInt("nbVues"),
      partages: p.getInt("nbPartages"),
      favoris: p.getInt("nbFavoris"),
      commandes: row.commandes || 0,
      livrees: row.livrees || 0,
      retournees: row.retournees || 0,
      noteX10: p.getInt("noteX10"),
      nbAvis: p.getInt("nbAvis"),
    };
  }
  return out;
}

function html(t) {
  return String(t === null || t === undefined ? "" : t)
    .replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;").replace(/'/g, "&#39;");
}

/** Page web légère d'un produit partagé (WhatsApp, Facebook) : image, prix, ouvrir l'appli. */
function pageProduit(app, id, base) {
  let p = null;
  try { p = app.findRecordById("produits", s.texte(id)); } catch (_) {}
  if (!p || p.getString("statut") !== "PUBLIE") {
    return "<!doctype html><html lang=\"fr\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
      "<title>SWIPIZY</title><body style=\"font-family:sans-serif;background:#09090e;color:#f6f6f8;text-align:center;padding:40px\">" +
      "<h1>SWIPIZY</h1><p>Ce produit n'est plus en vente.</p></body></html>";
  }
  const titre = p.getString("titre");
  const prixTexte = String(p.getInt("prixDetailDzd")).replace(/\B(?=(\d{3})+(?!\d))/g, " ") + " DA";
  const image = p.getString("affiche") ? base + "/api/files/produits/" + p.id + "/" + p.getString("affiche") + "?thumb=400x0" : "";
  const video = base + "/api/files/produits/" + p.id + "/" + p.getString("video");
  const lien = "swipizy://produit/" + p.id;
  const note = p.getInt("nbAvis") > 0 ? (p.getInt("noteX10") / 10).toFixed(1).replace(".", ",") + " ★ (" + p.getInt("nbAvis") + " avis)" : "";
  return "<!doctype html><html lang=\"fr\"><head><meta charset=\"utf-8\">" +
    "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
    "<title>" + html(titre) + " · SWIPIZY</title>" +
    "<meta property=\"og:title\" content=\"" + html(titre + " · " + prixTexte) + "\">" +
    "<meta property=\"og:description\" content=\"Paiement à la livraison partout en Algérie.\">" +
    (image ? "<meta property=\"og:image\" content=\"" + html(image) + "\">" : "") +
    "<style>body{margin:0;font-family:system-ui,sans-serif;background:#09090e;color:#f6f6f8}" +
    "main{max-width:480px;margin:auto;padding:16px}video{width:100%;border-radius:18px;background:#000}" +
    "h1{font-size:22px;margin:14px 0 4px}.prix{font-size:28px;font-weight:800;color:#ff8a3d}" +
    ".info{color:#a6a6b8;font-size:14px}.btn{display:block;text-align:center;padding:16px;border-radius:16px;" +
    "background:linear-gradient(90deg,#ff3d6e,#ff8a3d);color:#fff;font-weight:700;text-decoration:none;margin-top:18px}</style>" +
    "</head><body><main><strong style=\"letter-spacing:2px\">SWIPIZY</strong>" +
    "<video src=\"" + html(video) + "\" " + (image ? "poster=\"" + html(image) + "\" " : "") + "controls playsinline preload=\"none\"></video>" +
    "<h1>" + html(titre) + "</h1><div class=\"prix\">" + html(prixTexte) + "</div>" +
    (note ? "<div class=\"info\">" + html(note) + "</div>" : "") +
    "<p class=\"info\">Paiement à la livraison · Vendu par " + html(p.getString("vendeurNom")) + "</p>" +
    "<a class=\"btn\" href=\"" + html(lien) + "\">Commander dans l'appli SWIPIZY</a></main></body></html>";
}

module.exports = {
  champ: champ,
  produitPublic: produitPublic,
  commandeDeCliente: commandeDeCliente,
  suiviComplet: suiviComplet,
  recalculerNote: recalculerNote,
  deposerAvis: deposerAvis,
  avisDuProduit: avisDuProduit,
  avisPourGerant: avisPourGerant,
  deposerReclamation: deposerReclamation,
  reclamationPourGerant: reclamationPourGerant,
  historiques: historiques,
  commandesAvecHistorique: commandesAvecHistorique,
  noterAppel: noterAppel,
  verifierGrossiste: verifierGrossiste,
  recopierVendeur: recopierVendeur,
  vitrine: vitrine,
  recherche: recherche,
  compter: compter,
  statsGrossiste: statsGrossiste,
  pageProduit: pageProduit,
  MOTIFS: MOTIFS,
};
