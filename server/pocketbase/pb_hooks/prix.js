// SWIPIZY — calcul du prix de détail et des statuts de commande (logique pure, sans base).
// Chargé par swipizy.pb.js sur le serveur et par tests/prix_test.mjs sur un ordinateur.
//
// Règle : prix affiché = (plus bas des 3 prix relevés en boutique − écart), arrondi vers le bas
// à l'arrondi près. Le produit n'est publié que s'il reste au moins la marge minimum, après la
// réserve pour les colis refusés : taux de refus / (1 − taux) × frais de retour.
// Exemple avec les réglages de départ : 20 % de refus et 400 DA de retour donnent 100 DA de réserve.

const DEFAUTS = {
  ecartDzd: 50,
  arrondiDzd: 50,
  margeMinDzd: 500,
  tauxRefusPct: 20,
  fraisRetourDzd: 400,
  livraisonDomicileDzd: 600,
  livraisonRelaisDzd: 400,
  // Garantie SWIPIZY : nombre de jours après la livraison pour signaler un problème.
  delaiReclamationJours: 3,
};

function entier(v) {
  const n = Number(v);
  return Number.isFinite(n) ? Math.round(n) : NaN;
}

function reglagesComplets(r) {
  const out = {};
  for (const k in DEFAUTS) {
    const v = r ? entier(r[k]) : NaN;
    out[k] = Number.isFinite(v) && v >= 0 ? v : DEFAUTS[k];
  }
  if (out.arrondiDzd < 1) out.arrondiDzd = 1;
  if (out.tauxRefusPct > 90) out.tauxRefusPct = 90;
  if (out.delaiReclamationJours < 1) out.delaiReclamationJours = DEFAUTS.delaiReclamationJours;
  if (out.delaiReclamationJours > 30) out.delaiReclamationJours = 30;
  return out;
}

function reserveRetours(r) {
  const taux = r.tauxRefusPct / 100;
  return Math.round((taux / (1 - taux)) * r.fraisRetourDzd);
}

/**
 * prixMarche : les 3 prix de détail relevés en boutique ; prixGros : le prix du grossiste.
 * Renvoie { ok, prixDetailDzd, margeDzd, reserveDzd, plusBasDzd, motif }.
 */
function calculer(prixMarche, prixGros, reglages) {
  const r = reglagesComplets(reglages);
  const liste = Array.isArray(prixMarche) ? prixMarche : [];
  const valeurs = [];
  for (let i = 0; i < liste.length; i++) {
    const n = entier(liste[i]);
    if (Number.isFinite(n) && n > 0) valeurs.push(n);
  }
  const gros = entier(prixGros);
  if (valeurs.length < 3) {
    return { ok: false, prixDetailDzd: 0, margeDzd: 0, reserveDzd: reserveRetours(r), plusBasDzd: 0, motif: "Il faut 3 prix relevés en boutique." };
  }
  if (!(gros > 0)) {
    return { ok: false, prixDetailDzd: 0, margeDzd: 0, reserveDzd: reserveRetours(r), plusBasDzd: 0, motif: "Le prix de gros manque." };
  }
  const plusBas = Math.min.apply(null, valeurs);
  const prix = Math.max(0, Math.floor((plusBas - r.ecartDzd) / r.arrondiDzd) * r.arrondiDzd);
  const reserve = reserveRetours(r);
  const marge = prix - gros - reserve;
  const ok = prix > 0 && marge >= r.margeMinDzd;
  return {
    ok: ok,
    prixDetailDzd: prix,
    margeDzd: marge,
    reserveDzd: reserve,
    plusBasDzd: plusBas,
    motif: ok ? "" : "Il reste " + marge + " DA de marge, sous le minimum de " + r.margeMinDzd + " DA.",
  };
}

/** Changements de statut permis, et qui peut les faire. */
const TRANSITIONS = {
  NOUVELLE: { CONFIRMEE: ["GERANT"], ANNULEE: ["GERANT"] },
  CONFIRMEE: { TRANSMISE: ["GERANT"], ANNULEE: ["GERANT"] },
  TRANSMISE: { EXPEDIEE: ["GERANT", "GROSSISTE"], ANNULEE: ["GERANT"] },
  EXPEDIEE: { LIVREE: ["GERANT"], RETOURNEE: ["GERANT"] },
  LIVREE: {},
  RETOURNEE: {},
  ANNULEE: {},
};

function transitionPermise(de, vers, role) {
  const depuis = TRANSITIONS[de];
  if (!depuis || !depuis[vers]) return false;
  return depuis[vers].indexOf(role) >= 0;
}

/** "0555 12 34 56", "+213 555123456" ou "00213555123456" → "0555123456" ; null si ce n'est pas un mobile. */
function telephoneMobile(brut) {
  let t = String(brut === null || brut === undefined ? "" : brut).replace(/[\s.\-()]/g, "");
  if (t.indexOf("+213") === 0) t = "0" + t.slice(4);
  else if (t.indexOf("00213") === 0) t = "0" + t.slice(5);
  else if (t.indexOf("213") === 0 && t.length === 12) t = "0" + t.slice(3);
  return /^0[567][0-9]{8}$/.test(t) ? t : null;
}

function totalCommande(prixUnitaire, quantite, mode, reglages) {
  const r = reglagesComplets(reglages);
  const livraison = mode === "RELAIS" ? r.livraisonRelaisDzd : r.livraisonDomicileDzd;
  return { livraisonDzd: livraison, totalDzd: prixUnitaire * quantite + livraison };
}

module.exports = {
  DEFAUTS: DEFAUTS,
  reglagesComplets: reglagesComplets,
  reserveRetours: reserveRetours,
  calculer: calculer,
  TRANSITIONS: TRANSITIONS,
  transitionPermise: transitionPermise,
  telephoneMobile: telephoneMobile,
  totalCommande: totalCommande,
};
