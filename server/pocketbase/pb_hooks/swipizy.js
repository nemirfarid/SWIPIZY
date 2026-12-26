// SWIPIZY — règles métier qui touchent la base (chargé par swipizy.pb.js, dans chaque fonction :
// PocketBase ne partage pas les variables d'un fichier .pb.js entre ses fonctions).

const prix = require(`${__hooks}/prix.js`);
const CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
const MAX_OUVERTES_PAR_TELEPHONE = 3;
// Compteurs et note tenus par le serveur seulement.
const CHAMPS_SERVEUR = ["noteX10", "nbAvis", "nbVues", "nbPartages", "nbFavoris"];
const CATEGORIES = ["MAISON", "CUISINE", "BEAUTE", "MODE", "ENFANTS", "ELECTRONIQUE", "SPORT", "AUTO", "AUTRE"];

function fail(message) {
  throw new BadRequestError(message);
}

function texte(v) {
  if (v === null || v === undefined) return "";
  return String(v).trim();
}

function entier(v) {
  const n = Number(v);
  return Number.isFinite(n) ? Math.round(n) : NaN;
}

function reglages(app) {
  try {
    const r = app.findFirstRecordByFilter("reglages", "cle = 'principal'");
    const out = {};
    for (const k in prix.DEFAUTS) out[k] = r.getInt(k);
    return prix.reglagesComplets(out);
  } catch (_) {
    return prix.reglagesComplets({});
  }
}

function estGerant(e) {
  if (e.hasSuperuserAuth()) return true;
  return !!e.auth && e.auth.collection().name === "users" && e.auth.getString("role") === "GERANT";
}

function exigerGerant(e) {
  if (!e.auth) throw new UnauthorizedError("Connectez-vous.");
  if (!estGerant(e)) throw new ForbiddenError("Réservé au gérant de SWIPIZY.");
}

function exigerGrossiste(e) {
  if (!e.auth) throw new UnauthorizedError("Connectez-vous.");
  if (e.auth.collection().name !== "users" || e.auth.getString("role") !== "GROSSISTE") {
    throw new ForbiddenError("Réservé aux grossistes validés.");
  }
  if (e.auth.getString("statutGrossiste") !== "VALIDE") throw new ForbiddenError("Votre compte grossiste n'est pas encore validé.");
}

function fichiers(rec) {
  return { video: rec.getString("video"), affiche: rec.getString("affiche") };
}

/** Ce que le grossiste voit de son produit : son prix de gros, mais pas les prix relevés ni la marge. */
function produitPourGrossiste(rec) {
  const f = fichiers(rec);
  return {
    id: rec.id,
    titre: rec.getString("titre"),
    description: rec.getString("description"),
    titreAr: rec.getString("titreAr"),
    descriptionAr: rec.getString("descriptionAr"),
    categorie: rec.getString("categorie"),
    video: f.video,
    affiche: f.affiche,
    stock: rec.getInt("stock"),
    prixGrosDzd: rec.getInt("prixGrosDzd"),
    statut: rec.getString("statut"),
    motif: rec.getString("motif"),
    created: rec.getString("created"),
  };
}

/** Tout, pour le gérant. */
function produitPourGerant(app, rec) {
  const out = produitPourGrossiste(rec);
  out.prixMarche = [rec.getInt("prixMarche1Dzd"), rec.getInt("prixMarche2Dzd"), rec.getInt("prixMarche3Dzd")];
  out.sourcesMarche = rec.getString("sourcesMarche");
  out.prixDetailDzd = rec.getInt("prixDetailDzd");
  out.margeDzd = rec.getInt("margeDzd");
  out.grossisteId = rec.getString("grossiste");
  out.motsCles = rec.getString("motsCles");
  out.vendeurVerifie = rec.getBool("vendeurVerifie");
  try {
    const g = app.findRecordById("users", out.grossisteId);
    out.grossisteNom = g.getString("entreprise") || g.getString("name");
    out.grossisteTelephone = g.getString("telephone");
  } catch (_) {
    out.grossisteNom = "";
    out.grossisteTelephone = "";
  }
  return out;
}

/** Recalcule le prix à partir des prix relevés et du prix de gros ; change le statut. */
function appliquerPrix(app, rec) {
  const marche = [rec.getInt("prixMarche1Dzd"), rec.getInt("prixMarche2Dzd"), rec.getInt("prixMarche3Dzd")];
  const r = prix.calculer(marche, rec.getInt("prixGrosDzd"), reglages(app));
  rec.set("prixDetailDzd", r.prixDetailDzd);
  rec.set("margeDzd", r.margeDzd);
  if (r.ok) {
    if (rec.getString("statut") !== "PUBLIE") rec.set("publieLe", new DateTime());
    rec.set("statut", "PUBLIE");
    rec.set("motif", "");
  } else {
    rec.set("statut", "MARGE_TROP_FAIBLE");
    rec.set("motif", r.motif);
  }
  return r;
}

function aDesPrixReleves(rec) {
  return rec.getInt("prixMarche1Dzd") > 0 && rec.getInt("prixMarche2Dzd") > 0 && rec.getInt("prixMarche3Dzd") > 0;
}

/** Produit déposé par un grossiste : le serveur fixe le statut et vide les champs du gérant. */
function preparerNouveauProduit(rec, body, auth) {
  // Champ caché : PocketBase ne le prend pas dans la requête d'un grossiste. L'appli l'envoie sous le nom « prixGros ».
  rec.set("prixGrosDzd", prixGrosDemande(body, 0));
  verifierChampsProduit(rec);
  // Nom public du vendeur et badge : recopiés du compte, jamais choisis par l'appli.
  rec.set("vendeurNom", auth ? (auth.getString("entreprise") || auth.getString("name")) : "");
  rec.set("vendeurVerifie", !!(auth && auth.getString("verifieLe")));
  for (const k of CHAMPS_SERVEUR) rec.set(k, 0);
  rec.set("motsCles", "");
  for (const k of ["prixMarche1Dzd", "prixMarche2Dzd", "prixMarche3Dzd", "margeDzd", "prixDetailDzd"]) rec.set(k, 0);
  rec.set("sourcesMarche", "");
  rec.set("statut", "A_PRIXER");
  rec.set("motif", "");
  rec.set("publieLe", "");
}

function prixGrosDemande(body, defaut) {
  if (!body || body.prixGros === undefined || body.prixGros === null || body.prixGros === "") return defaut;
  const n = entier(body.prixGros);
  return Number.isFinite(n) && n >= 0 && n <= 100000000 ? n : 0;
}

function verifierChampsProduit(rec) {
  rec.set("titre", texte(rec.get("titre")));
  rec.set("description", texte(rec.get("description")));
  rec.set("titreAr", texte(rec.get("titreAr")).slice(0, 90));
  rec.set("descriptionAr", texte(rec.get("descriptionAr")).slice(0, 1200));
  if (rec.getString("titre").length < 3) fail("Donnez un nom au produit.");
  if (CATEGORIES.indexOf(rec.getString("categorie")) < 0) fail("Choisissez une catégorie.");
  if (!(rec.getInt("prixGrosDzd") > 0)) fail("Indiquez votre prix de gros.");
  if (rec.getInt("stock") < 0) fail("Le stock ne peut pas être négatif.");
}

/** Modification par le grossiste : il ne touche ni aux prix relevés, ni au prix affiché, ni à la publication. */
function preparerModificationProduit(app, rec, body) {
  const avant = rec.original();
  rec.set("prixGrosDzd", prixGrosDemande(body, avant.getInt("prixGrosDzd")));
  for (const k of ["grossiste", "prixMarche1Dzd", "prixMarche2Dzd", "prixMarche3Dzd", "sourcesMarche", "margeDzd", "prixDetailDzd", "publieLe", "motif",
    "vendeurNom", "vendeurVerifie", "motsCles"].concat(CHAMPS_SERVEUR)) {
    rec.set(k, avant.get(k));
  }
  verifierChampsProduit(rec);
  const statutAvant = avant.getString("statut");
  const demande = rec.getString("statut");
  if (demande === "RETIRE") {
    rec.set("statut", "RETIRE");
    return;
  }
  if (demande !== statutAvant && demande !== "A_PRIXER" && !(statutAvant === "RETIRE" && demande === "PUBLIE")) {
    fail("Seul le gérant publie ou refuse un produit.");
  }
  const videoChangee = rec.getString("video") !== avant.getString("video");
  if (videoChangee || statutAvant === "REFUSE" || !aDesPrixReleves(rec)) {
    // Nouvelle vidéo ou produit refusé : le gérant le revoit avant publication.
    rec.set("statut", "A_PRIXER");
    rec.set("motif", "");
    return;
  }
  rec.set("statut", statutAvant === "RETIRE" ? "A_PRIXER" : statutAvant);
  if (statutAvant !== "RETIRE") appliquerPrix(app, rec);
}

function genererCode(app) {
  for (let i = 0; i < 10; i++) {
    const code = $security.randomStringWithAlphabet(8, CODE_ALPHABET);
    if (app.countRecords("commandes", $dbx.hashExp({ code: code })) === 0) return code;
  }
  throw new InternalServerError("Code de commande indisponible, réessayez.");
}

/** Commande d'une cliente (sans compte). Renvoie ce qu'elle doit garder pour suivre sa commande. */
function commander(app, body) {
  const b = body || {};
  let produit;
  try { produit = app.findRecordById("produits", texte(b.produit)); } catch (_) { fail("Ce produit n'existe plus."); }
  if (produit.getString("statut") !== "PUBLIE") fail("Ce produit n'est plus en vente.");
  const quantite = entier(b.quantite);
  if (!(quantite >= 1 && quantite <= 5)) fail("Choisissez une quantité entre 1 et 5.");
  if (produit.getInt("stock") < quantite) fail(produit.getInt("stock") > 0 ? "Il ne reste que " + produit.getInt("stock") + " pièce(s)." : "Ce produit est en rupture de stock.");
  const nom = texte(b.nom);
  if (nom.length < 2 || nom.length > 80) fail("Indiquez votre nom et prénom.");
  const telephone = prix.telephoneMobile(b.telephone);
  if (!telephone) fail("Indiquez un numéro de mobile algérien (05, 06 ou 07).");
  const wilaya = entier(b.wilayaCode);
  if (!(wilaya >= 1 && wilaya <= 69)) fail("Choisissez votre wilaya.");
  const commune = texte(b.commune);
  if (commune.length < 2 || commune.length > 80) fail("Indiquez votre commune.");
  const mode = texte(b.modeLivraison) === "RELAIS" ? "RELAIS" : "DOMICILE";
  const adresse = texte(b.adresse);
  if (mode === "DOMICILE" && adresse.length < 4) fail("Indiquez votre adresse pour la livraison à domicile.");
  if (adresse.length > 240) fail("L'adresse est trop longue.");
  const note = texte(b.note);
  if (note.length > 300) fail("La remarque est trop longue.");

  const ouvertes = app.countRecords("commandes", $dbx.and(
    $dbx.hashExp({ telephone: telephone }),
    $dbx.in("statut", "NOUVELLE", "CONFIRMEE"),
  ));
  if (ouvertes >= MAX_OUVERTES_PAR_TELEPHONE) {
    fail("Vous avez déjà " + MAX_OUVERTES_PAR_TELEPHONE + " commandes en cours. Nous vous appelons pour les confirmer.");
  }

  const pu = produit.getInt("prixDetailDzd");
  const t = prix.totalCommande(pu, quantite, mode, reglages(app));
  const c = new Record(app.findCollectionByNameOrId("commandes"));
  c.set("code", genererCode(app));
  c.set("produit", produit.id);
  c.set("grossiste", produit.getString("grossiste"));
  c.set("titreProduit", produit.getString("titre"));
  c.set("quantite", quantite);
  c.set("prixUnitaireDzd", pu);
  c.set("livraisonDzd", t.livraisonDzd);
  c.set("totalDzd", t.totalDzd);
  c.set("duAuGrossisteDzd", produit.getInt("prixGrosDzd") * quantite);
  c.set("nom", nom);
  c.set("telephone", telephone);
  c.set("wilayaCode", wilaya);
  c.set("commune", commune);
  c.set("adresse", adresse);
  c.set("modeLivraison", mode);
  c.set("note", note);
  c.set("statut", "NOUVELLE");
  c.set("stockRetire", false);
  app.save(c);
  return {
    code: c.getString("code"),
    titreProduit: c.getString("titreProduit"),
    quantite: quantite,
    prixUnitaireDzd: pu,
    livraisonDzd: t.livraisonDzd,
    totalDzd: t.totalDzd,
    statut: "NOUVELLE",
  };
}

function suivi(rec) {
  return {
    code: rec.getString("code"),
    titreProduit: rec.getString("titreProduit"),
    quantite: rec.getInt("quantite"),
    totalDzd: rec.getInt("totalDzd"),
    modeLivraison: rec.getString("modeLivraison"),
    statut: rec.getString("statut"),
    created: rec.getString("created"),
    updated: rec.getString("updated"),
  };
}

/** Le grossiste prépare le colis : il ne voit ni le téléphone ni l'adresse de la cliente. */
function commandePourGrossiste(rec) {
  return {
    id: rec.id,
    code: rec.getString("code"),
    titreProduit: rec.getString("titreProduit"),
    quantite: rec.getInt("quantite"),
    duAuGrossisteDzd: rec.getInt("duAuGrossisteDzd"),
    wilayaCode: rec.getInt("wilayaCode"),
    statut: rec.getString("statut"),
    created: rec.getString("created"),
    updated: rec.getString("updated"),
  };
}

function commandePourGerant(rec) {
  const out = suivi(rec);
  out.id = rec.id;
  out.produit = rec.getString("produit");
  out.grossiste = rec.getString("grossiste");
  out.prixUnitaireDzd = rec.getInt("prixUnitaireDzd");
  out.livraisonDzd = rec.getInt("livraisonDzd");
  out.duAuGrossisteDzd = rec.getInt("duAuGrossisteDzd");
  out.nom = rec.getString("nom");
  out.telephone = rec.getString("telephone");
  out.wilayaCode = rec.getInt("wilayaCode");
  out.commune = rec.getString("commune");
  out.adresse = rec.getString("adresse");
  out.note = rec.getString("note");
  out.tentativesAppel = rec.getInt("tentativesAppel");
  out.dernierAppel = rec.getString("dernierAppel");
  return out;
}

/** Change le statut d'une commande et le stock du produit, dans une seule transaction. */
function changerStatut(app, commandeId, vers, role, grossisteId) {
  let resultat = null;
  app.runInTransaction((tx) => {
    let c;
    try { c = tx.findRecordById("commandes", commandeId); } catch (_) { throw new NotFoundError("Commande introuvable."); }
    if (role === "GROSSISTE" && c.getString("grossiste") !== grossisteId) throw new NotFoundError("Commande introuvable.");
    const de = c.getString("statut");
    if (!prix.transitionPermise(de, vers, role)) fail("Impossible de passer de " + de + " à " + vers + ".");
    let produit = null;
    try { produit = tx.findRecordById("produits", c.getString("produit")); } catch (_) {}
    if (vers === "CONFIRMEE" && produit) {
      const reste = produit.getInt("stock") - c.getInt("quantite");
      if (reste < 0) fail("Stock insuffisant chez le grossiste pour confirmer.");
      produit.set("stock", reste);
      tx.save(produit);
      c.set("stockRetire", true);
    }
    if ((vers === "ANNULEE" || vers === "RETOURNEE") && c.getBool("stockRetire") && produit) {
      produit.set("stock", produit.getInt("stock") + c.getInt("quantite"));
      tx.save(produit);
      c.set("stockRetire", false);
    }
    if (vers === "LIVREE") c.set("livreeLe", new DateTime());
    c.set("statut", vers);
    tx.save(c);
    resultat = c;
  });
  return resultat;
}

function grossistePourGerant(u) {
  return {
    id: u.id,
    nom: u.getString("name"),
    entreprise: u.getString("entreprise"),
    telephone: u.getString("telephone"),
    wilayaCode: u.getInt("wilayaCode"),
    email: u.getString("email"),
    statutGrossiste: u.getString("statutGrossiste"),
    motifRefus: u.getString("motifRefus"),
    verifie: !!u.getString("verifieLe"),
    created: u.getString("created"),
  };
}

module.exports = {
  CHAMPS_SERVEUR: CHAMPS_SERVEUR,
  fail: fail,
  texte: texte,
  entier: entier,
  reglages: reglages,
  estGerant: estGerant,
  exigerGerant: exigerGerant,
  exigerGrossiste: exigerGrossiste,
  produitPourGrossiste: produitPourGrossiste,
  produitPourGerant: produitPourGerant,
  appliquerPrix: appliquerPrix,
  preparerNouveauProduit: preparerNouveauProduit,
  preparerModificationProduit: preparerModificationProduit,
  commander: commander,
  suivi: suivi,
  commandePourGrossiste: commandePourGrossiste,
  commandePourGerant: commandePourGerant,
  changerStatut: changerStatut,
  grossistePourGerant: grossistePourGerant,
};
