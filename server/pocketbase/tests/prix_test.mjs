// Tests du calcul du prix (pb_hooks/prix.js), sans serveur : node --test server/pocketbase/tests/prix_test.mjs
import { test } from "node:test";
import assert from "node:assert/strict";
import { createRequire } from "node:module";
const require = createRequire(import.meta.url);
const prix = require("../pb_hooks/prix.js");

test("exemple du plan : 3 boutiques, le plus bas moins 50 DA, arrondi à 50", () => {
  const r = prix.calculer([2800, 3100, 2990], 1300, {});
  assert.equal(r.plusBasDzd, 2800);
  assert.equal(r.prixDetailDzd, 2750);
  assert.equal(r.reserveDzd, 100);
  assert.equal(r.margeDzd, 2750 - 1300 - 100);
  assert.equal(r.ok, true);
});

test("arrondi vers le bas : 2 240 − 50 = 2 190 → 2 150", () => {
  assert.equal(prix.calculer([2240, 2500, 2600], 1000, {}).prixDetailDzd, 2150);
});

test("pistolet de massage : marge trop faible, pas publié", () => {
  const r = prix.calculer([2250, 2450, 2500], 1900, {});
  assert.equal(r.prixDetailDzd, 2200);
  assert.equal(r.margeDzd, 2200 - 1900 - 100);
  assert.equal(r.ok, false);
  assert.match(r.motif, /500 DA/);
});

test("marge pile au minimum : publié", () => {
  // 2 150 − 1 550 − 100 = 500
  assert.equal(prix.calculer([2200, 2300, 2400], 1550, {}).ok, true);
  assert.equal(prix.calculer([2200, 2300, 2400], 1551, {}).ok, false);
});

test("il faut 3 prix relevés et un prix de gros", () => {
  assert.equal(prix.calculer([2800, 2900], 1000, {}).ok, false);
  assert.equal(prix.calculer([2800, 0, 2900], 1000, {}).ok, false);
  assert.equal(prix.calculer([2800, 2900, 3000], 0, {}).ok, false);
  assert.equal(prix.calculer(null, 1000, {}).ok, false);
});

test("réglages du gérant pris en compte", () => {
  const r = prix.calculer([3000, 3000, 3000], 1000, { ecartDzd: 100, arrondiDzd: 10, margeMinDzd: 1000, tauxRefusPct: 0, fraisRetourDzd: 400 });
  assert.equal(r.prixDetailDzd, 2900);
  assert.equal(r.reserveDzd, 0);
  assert.equal(r.margeDzd, 1900);
  assert.equal(r.ok, true);
});

test("réglages absents ou faux : valeurs de départ", () => {
  const r = prix.reglagesComplets({ ecartDzd: "abc", arrondiDzd: 0, tauxRefusPct: 99 });
  assert.equal(r.ecartDzd, 50);
  assert.equal(r.arrondiDzd, 1);
  assert.equal(r.tauxRefusPct, 90);
});

test("numéros de mobile algériens", () => {
  assert.equal(prix.telephoneMobile("0555 12 34 56"), "0555123456");
  assert.equal(prix.telephoneMobile("+213 661-23-45-67"), "0661234567");
  assert.equal(prix.telephoneMobile("00213770123456"), "0770123456");
  assert.equal(prix.telephoneMobile("213770123456"), "0770123456");
  assert.equal(prix.telephoneMobile("041234567"), null);
  assert.equal(prix.telephoneMobile("0455123456"), null);
  assert.equal(prix.telephoneMobile(""), null);
});

test("total de la commande avec la livraison", () => {
  assert.deepEqual(prix.totalCommande(2750, 2, "DOMICILE", {}), { livraisonDzd: 600, totalDzd: 6100 });
  assert.deepEqual(prix.totalCommande(2750, 1, "RELAIS", {}), { livraisonDzd: 400, totalDzd: 3150 });
});

test("statuts de commande : qui peut faire quoi", () => {
  assert.equal(prix.transitionPermise("NOUVELLE", "CONFIRMEE", "GERANT"), true);
  assert.equal(prix.transitionPermise("NOUVELLE", "CONFIRMEE", "GROSSISTE"), false);
  assert.equal(prix.transitionPermise("TRANSMISE", "EXPEDIEE", "GROSSISTE"), true);
  assert.equal(prix.transitionPermise("NOUVELLE", "LIVREE", "GERANT"), false);
  assert.equal(prix.transitionPermise("LIVREE", "RETOURNEE", "GERANT"), false);
  assert.equal(prix.transitionPermise("INCONNU", "LIVREE", "GERANT"), false);
});
