// Vérifie les règles de SWIPIZY sur un vrai PocketBase lancé avec pb_migrations et pb_hooks.
// Usage : PB_URL=http://127.0.0.1:8090 PB_ADMIN_EMAIL=... PB_ADMIN_PASSWORD=... node swipizy_contract.mjs
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dirname, join } from "node:path";

const BASE = (process.env.PB_URL || "http://127.0.0.1:8090").replace(/\/$/, "");
const ADMIN_EMAIL = process.env.PB_ADMIN_EMAIL;
const ADMIN_PASSWORD = process.env.PB_ADMIN_PASSWORD;
if (!ADMIN_EMAIL || !ADMIN_PASSWORD) throw new Error("PB_ADMIN_EMAIL et PB_ADMIN_PASSWORD sont requis");
const FIX = join(dirname(fileURLToPath(import.meta.url)), "fixtures");

let passed = 0;
let failed = 0;
function check(name, ok, detail = "") {
  if (ok) { passed++; console.log(`OK   ${name}`); }
  else { failed++; console.log(`FAIL ${name} ${typeof detail === "string" ? detail : JSON.stringify(detail)}`); }
}

async function call(method, path, body, token) {
  const headers = {};
  if (token) headers.Authorization = token;
  let payload;
  if (body instanceof FormData) payload = body;
  else if (body !== undefined) { headers["Content-Type"] = "application/json"; payload = JSON.stringify(body); }
  const res = await fetch(BASE + path, { method, headers, body: payload });
  let json = null;
  try { json = await res.json(); } catch (_) {}
  return { status: res.status, json };
}

const run = Date.now().toString(36);
const admin = await call("POST", "/api/collections/_superusers/auth-with-password", { identity: ADMIN_EMAIL, password: ADMIN_PASSWORD });
if (admin.status !== 200) throw new Error("connexion administrateur impossible");
const A = admin.json.token;
const U = "/api/collections/users/records";
const P = "/api/collections/produits/records";
const C = "/api/collections/commandes/records";

async function signup(tag, extra = {}) {
  const email = `${tag}-${run}@test.swipizy.dz`;
  const password = "Motdepasse123";
  const r = await call("POST", U, {
    email, password, passwordConfirm: password, name: tag, entreprise: "Commerce " + tag,
    telephone: "0555 12 34 56", wilayaCode: 16, ...extra,
  });
  return { r, email, password };
}
async function login(email, password) {
  const a = await call("POST", "/api/collections/users/auth-with-password", { identity: email, password });
  if (a.status !== 200) throw new Error("connexion " + email);
  return { id: a.json.record.id, token: a.json.token, record: a.json.record };
}

// --- Comptes ---
const g = await signup("grossiste", { role: "GERANT", statutGrossiste: "VALIDE" });
check("inscription grossiste acceptée", g.r.status === 200, g.r.json);
check("l'appli ne choisit pas son rôle", g.r.json?.role === "" && g.r.json?.statutGrossiste === "EN_ATTENTE", g.r.json);
check("téléphone remis au format 0XXXXXXXXX", g.r.json?.telephone === "0555123456", g.r.json);
const bad = await signup("sansTel", { telephone: "12" });
check("inscription refusée sans mobile valable", bad.r.status === 400, bad.r.json);

const ge = await signup("gerant");
const gerantId = (await login(ge.email, ge.password)).id;
await call("PATCH", `${U}/${gerantId}`, { role: "GERANT" }, A);
const gerant = await login(ge.email, ge.password);
check("le gérant a reçu son rôle par l'administrateur", gerant.record.role === "GERANT", gerant.record);

let grossiste = await login(g.email, g.password);
const self = await call("PATCH", `${U}/${grossiste.id}`, { role: "GERANT", statutGrossiste: "VALIDE" }, grossiste.token);
check("un grossiste ne se valide pas lui-même", self.json?.role === "" && self.json?.statutGrossiste === "EN_ATTENTE", self.json);

const video = new Blob([readFileSync(join(FIX, "video-test.mp4"))], { type: "video/mp4" });
function form(fields, withVideo = true) {
  const f = new FormData();
  for (const [k, v] of Object.entries(fields)) f.append(k, String(v));
  if (withVideo) f.append("video", video, "produit.mp4");
  return f;
}
const produitBase = { titre: "Pèse-personne connecté", description: "Bluetooth, 180 kg", categorie: "MAISON", prixGros: 1300, stock: 10 };

let early = await call("POST", P, form({ ...produitBase, grossiste: grossiste.id }), grossiste.token);
check("grossiste en attente : dépôt refusé", early.status === 400 || early.status === 403, early.status);

const nonGerant = await call("GET", "/api/swipizy/gerant/grossistes", undefined, grossiste.token);
check("liste des grossistes réservée au gérant", nonGerant.status === 403, nonGerant.status);
const liste = await call("GET", "/api/swipizy/gerant/grossistes", undefined, gerant.token);
check("le gérant voit la demande", liste.status === 200 && liste.json.items.some((x) => x.id === grossiste.id), liste.json);
const ok = await call("POST", "/api/swipizy/gerant/grossiste-decision", { id: grossiste.id, accepter: true }, gerant.token);
check("le gérant valide le grossiste", ok.status === 200 && ok.json.statutGrossiste === "VALIDE", ok.json);
grossiste = await login(g.email, g.password);

// --- Produits ---
const forged = await call("POST", P, form({ ...produitBase, grossiste: grossiste.id, statut: "PUBLIE", prixDetailDzd: 99, prixMarche1Dzd: 5 }), grossiste.token);
check("dépôt d'un produit avec vidéo", forged.status === 200, forged.json);
const pid = forged.json?.id;
check("le produit attend les prix relevés", forged.json?.statut === "A_PRIXER" && forged.json?.prixDetailDzd === 0, forged.json);
check("le prix de gros n'est jamais renvoyé par l'API", forged.json && !("prixGrosDzd" in forged.json) && !("margeDzd" in forged.json), forged.json);
const noVideo = await call("POST", P, form({ ...produitBase, grossiste: grossiste.id }, false), grossiste.token);
check("vidéo obligatoire", noVideo.status === 400, noVideo.status);
const noPrice = await call("POST", P, form({ ...produitBase, prixGros: 0, grossiste: grossiste.id }), grossiste.token);
check("prix de gros obligatoire", noPrice.status === 400, noPrice.json);

const publicBefore = await call("GET", `${P}?filter=${encodeURIComponent("statut='PUBLIE'")}`);
check("produit pas encore visible des clientes", publicBefore.status === 200 && !publicBefore.json.items.some((x) => x.id === pid));

const mine = await call("GET", "/api/swipizy/grossiste/produits", undefined, grossiste.token);
const mineP = mine.json?.items?.find((x) => x.id === pid);
check("le grossiste voit son prix de gros", mineP?.prixGrosDzd === 1300, mine.json);
check("le grossiste ne voit pas la marge", mineP && !("margeDzd" in mineP) && !("prixMarche" in mineP), mineP);

const aPrixer = await call("GET", "/api/swipizy/gerant/produits?statut=A_PRIXER", undefined, gerant.token);
check("le gérant voit le produit à prixer", aPrixer.json?.items?.some((x) => x.id === pid && x.prixGrosDzd === 1300), aPrixer.json);
const deux = await call("POST", "/api/swipizy/gerant/prixer", { id: pid, prixMarche: [2800, 3000] }, gerant.token);
check("il faut 3 prix relevés", deux.status === 400, deux.json);
const prixe = await call("POST", "/api/swipizy/gerant/prixer", { id: pid, prixMarche: [2800, 3100, 2990], sources: "Ouedkniss, Jumia, boutique Oran" }, gerant.token);
check("prix calculé : 2 750 DA, publié", prixe.status === 200 && prixe.json.produit.prixDetailDzd === 2750 && prixe.json.produit.statut === "PUBLIE", prixe.json);

const feed = await call("GET", `${P}?filter=${encodeURIComponent("statut='PUBLIE' && stock>0")}&sort=-publieLe`);
const fp = feed.json?.items?.find((x) => x.id === pid);
check("produit visible dans le fil des clientes", !!fp && fp.prixDetailDzd === 2750 && !!fp.video, feed.json);
check("aucun prix caché dans le fil", fp && !("prixGrosDzd" in fp) && !("prixMarche1Dzd" in fp) && !("margeDzd" in fp) && !("sourcesMarche" in fp), fp);
const vid = await fetch(`${BASE}/api/files/produits/${pid}/${fp?.video}`, { headers: { Range: "bytes=0-99" } });
check("la vidéo se lit par morceaux (Range)", vid.status === 206, vid.status);

const lowP = await call("POST", P, form({ ...produitBase, titre: "Pistolet de massage", prixGros: 1900, grossiste: grossiste.id }), grossiste.token);
const low = await call("POST", "/api/swipizy/gerant/prixer", { id: lowP.json.id, prixMarche: [2250, 2450, 2500] }, gerant.token);
check("marge trop faible : pas publié", low.json?.produit?.statut === "MARGE_TROP_FAIBLE" && /500 DA/.test(low.json?.produit?.motif), low.json);

const tamper = await call("PATCH", `${P}/${pid}`, { statut: "PUBLIE", prixDetailDzd: 10 }, grossiste.token);
check("le grossiste ne change pas le prix affiché", tamper.status === 200 && tamper.json.prixDetailDzd === 2750, tamper.json);
const other = await signup("autre");
const otherG = await login(other.email, other.password);
await call("POST", "/api/swipizy/gerant/grossiste-decision", { id: otherG.id, accepter: true }, gerant.token);
const otherL = await login(other.email, other.password);
const steal = await call("PATCH", `${P}/${pid}`, { stock: 0 }, otherL.token);
check("un autre grossiste ne touche pas au produit", steal.status === 404, steal.status);
const raise = await call("PATCH", `${P}/${pid}`, { prixGros: 1500 }, grossiste.token);
check("nouveau prix de gros : prix recalculé, toujours publié", raise.json?.statut === "PUBLIE" && raise.json?.prixDetailDzd === 2750, raise.json);

// --- Commandes ---
const order = { produit: pid, quantite: 2, nom: "Amina B.", telephone: "+213 661 23 45 67", wilayaCode: 27, commune: "Mostaganem", adresse: "Cité 500 logements, bloc 3", modeLivraison: "DOMICILE" };
const cmd = await call("POST", "/api/swipizy/commander", order);
check("commande sans compte acceptée", cmd.status === 200 && /^[A-Z0-9]{8}$/.test(cmd.json?.code), cmd.json);
check("total calculé par le serveur : 2×2 750 + 600", cmd.json?.totalDzd === 6100, cmd.json);
const forgedPrice = await call("POST", "/api/swipizy/commander", { ...order, prixUnitaireDzd: 1, totalDzd: 1, quantite: 1 });
check("l'appli ne choisit pas le prix", forgedPrice.json?.totalDzd === 3350, forgedPrice.json);
check("mobile obligatoire", (await call("POST", "/api/swipizy/commander", { ...order, telephone: "021234567" })).status === 400);
check("adresse obligatoire à domicile", (await call("POST", "/api/swipizy/commander", { ...order, adresse: "" })).status === 400);
check("point relais sans adresse accepté", (await call("POST", "/api/swipizy/commander", { ...order, adresse: "", modeLivraison: "RELAIS", quantite: 1 })).json?.totalDzd === 3150);
const tooMany = await call("POST", "/api/swipizy/commander", { ...order, quantite: 1 });
check("plus de 3 commandes en cours pour un même numéro : refusé", tooMany.status === 400, tooMany.json);
check("commande de 5 pièces acceptée", (await call("POST", "/api/swipizy/commander", { ...order, telephone: "0770000001", quantite: 5, produit: pid })).status === 200);
check("produit non publié : commande refusée", (await call("POST", "/api/swipizy/commander", { ...order, telephone: "0770000002", produit: lowP.json.id })).status === 400);

const pubList = await call("GET", C);
check("les commandes ne sont pas publiques", pubList.status === 200 && pubList.json.items.length === 0, pubList.json);
const gList = await call("GET", C, undefined, grossiste.token);
check("le grossiste ne lit pas la collection des commandes", gList.json?.items?.length === 0, gList.json);

const suivi = await call("GET", `/api/swipizy/suivi?code=${cmd.json.code}&telephone=0661234567`);
check("suivi avec code et téléphone", suivi.status === 200 && suivi.json.statut === "NOUVELLE", suivi.json);
check("suivi refusé avec un autre téléphone", (await call("GET", `/api/swipizy/suivi?code=${cmd.json.code}&telephone=0550000000`)).status === 404);

const gCmd0 = await call("GET", "/api/swipizy/grossiste/commandes", undefined, grossiste.token);
check("commande non confirmée : invisible du grossiste", gCmd0.json?.items?.length === 0, gCmd0.json);

const all = await call("GET", "/api/swipizy/gerant/commandes?statut=NOUVELLE", undefined, gerant.token);
const mineC = all.json?.items?.find((x) => x.code === cmd.json.code);
check("le gérant voit le téléphone et l'adresse", mineC?.telephone === "0661234567" && mineC?.adresse.length > 3, mineC);
const skip = await call("POST", "/api/swipizy/gerant/commande-statut", { id: mineC.id, statut: "LIVREE" }, gerant.token);
check("on ne saute pas d'étape", skip.status === 400, skip.json);
const stockBefore = (await call("GET", `${P}/${pid}`)).json.stock;
await call("POST", "/api/swipizy/gerant/commande-statut", { id: mineC.id, statut: "CONFIRMEE" }, gerant.token);
const stockAfter = (await call("GET", `${P}/${pid}`)).json.stock;
check("confirmation : stock retiré", stockAfter === stockBefore - 2, `${stockBefore} -> ${stockAfter}`);
const early2 = await call("POST", "/api/swipizy/grossiste/colis-remis", { id: mineC.id }, grossiste.token);
check("le grossiste ne remet pas un colis non transmis", early2.status === 400, early2.json);
await call("POST", "/api/swipizy/gerant/commande-statut", { id: mineC.id, statut: "TRANSMISE" }, gerant.token);
const gCmd = await call("GET", "/api/swipizy/grossiste/commandes", undefined, grossiste.token);
const gc = gCmd.json?.items?.find((x) => x.code === cmd.json.code);
check("commande transmise visible du grossiste, avec son prix de gros (1 500 × 2)", gc?.quantite === 2 && gc?.duAuGrossisteDzd === 3000, gCmd.json);
check("le grossiste ne voit ni téléphone ni adresse ni prix de vente", gc && !("telephone" in gc) && !("adresse" in gc) && !("totalDzd" in gc), gc);
const otherRemis = await call("POST", "/api/swipizy/grossiste/colis-remis", { id: mineC.id }, otherL.token);
check("un autre grossiste ne touche pas à la commande", otherRemis.status === 404, otherRemis.status);
const remis = await call("POST", "/api/swipizy/grossiste/colis-remis", { id: mineC.id }, grossiste.token);
check("le grossiste marque le colis remis au livreur", remis.json?.statut === "EXPEDIEE", remis.json);
await call("POST", "/api/swipizy/gerant/commande-statut", { id: mineC.id, statut: "RETOURNEE" }, gerant.token);
check("colis retourné : stock remis", (await call("GET", `${P}/${pid}`)).json.stock === stockBefore);
const suivi2 = await call("GET", `/api/swipizy/suivi?code=${cmd.json.code}&telephone=0661234567`);
check("la cliente voit le nouveau statut", suivi2.json?.statut === "RETOURNEE", suivi2.json);

// --- Réglages et livraison ---
const liv = await call("GET", "/api/swipizy/livraison");
check("prix de livraison publics", liv.json?.domicileDzd === 600 && liv.json?.relaisDzd === 400, liv.json);
check("réglages réservés au gérant", (await call("POST", "/api/swipizy/gerant/reglages", { margeMinDzd: 1 }, grossiste.token)).status === 403);
const reg = await call("POST", "/api/swipizy/gerant/reglages", { livraisonDomicileDzd: 650 }, gerant.token);
check("le gérant change le prix de livraison", reg.json?.livraisonDomicileDzd === 650, reg.json);
check("valeur hors limites refusée", (await call("POST", "/api/swipizy/gerant/reglages", { tauxRefusPct: 95 }, gerant.token)).status === 400);
await call("POST", "/api/swipizy/gerant/reglages", { livraisonDomicileDzd: 600 }, gerant.token);


// --- Fonctions premium ---
const pubOne = await call("GET", `/api/swipizy/produit?id=${pid}`);
check("produit partagé lisible, avec le nom du vendeur", pubOne.status === 200 && pubOne.json.vendeurNom === "Commerce grossiste" && pubOne.json.vendeurVerifie === false, pubOne.json);
check("produit partagé sans prix caché ni compteur", pubOne.json && !("prixGrosDzd" in pubOne.json) && !("nbVues" in pubOne.json), pubOne.json);
const page = await fetch(`${BASE}/p/${pid}`);
const pageHtml = await page.text();
check("page web de partage", page.status === 200 && pageHtml.includes("2 750 DA") && pageHtml.includes("swipizy://produit/" + pid), pageHtml.slice(0, 200));
const pageXss = await fetch(`${BASE}/p/${encodeURIComponent("<script>")}`);
check("page de partage d'un produit inconnu", pageXss.status === 200 && !(await pageXss.text()).includes("<script>"));

const ar = await call("POST", "/api/swipizy/gerant/prixer", { id: pid, prixMarche: [2800, 3100, 2990], sources: "x", titreAr: "ميزان ذكي", motsCles: "mizane balance" }, gerant.token);
check("le gérant ajoute le titre arabe et des mots-clés", ar.json?.produit?.titreAr === "ميزان ذكي" && ar.json?.produit?.motsCles === "mizane balance", ar.json);
const r1 = await call("GET", `/api/swipizy/recherche?q=${encodeURIComponent("mizane")}`);
check("recherche par mot de darija", r1.json?.items?.some((x) => x.id === pid), r1.json);
const r2 = await call("GET", `/api/swipizy/recherche?q=${encodeURIComponent("ميزان")}`);
check("recherche en arabe", r2.json?.items?.some((x) => x.id === pid), r2.json);
const r3 = await call("GET", `/api/swipizy/recherche?q=balance&prixMax=2000`);
check("filtre prix maximum", r3.status === 200 && !r3.json.items.some((x) => x.id === pid), r3.json);
check("recherche sans prix caché", r1.json?.items?.every((x) => !("prixGrosDzd" in x) && !("margeDzd" in x)));

check("statistique : vue comptée", (await call("POST", "/api/swipizy/stat", { produit: pid, type: "vue" })).status === 200);
await call("POST", "/api/swipizy/stat", { produit: pid, type: "partage" });
await call("POST", "/api/swipizy/stat", { produit: pid, type: "favori" });
check("statistique inconnue refusée", (await call("POST", "/api/swipizy/stat", { produit: pid, type: "achat" })).status === 400);

const vit = await call("GET", `/api/swipizy/vitrine?id=${grossiste.id}`);
check("vitrine publique du grossiste, sans téléphone", vit.status === 200 && vit.json.nom === "Commerce grossiste" && !("telephone" in vit.json) && vit.json.produits.some((x) => x.id === pid), vit.json);
check("vitrine d'un compte non grossiste refusée", (await call("GET", `/api/swipizy/vitrine?id=${gerant.id}`)).status === 404);
check("badge réservé au gérant", (await call("POST", "/api/swipizy/gerant/grossiste-verifier", { id: grossiste.id, verifie: true }, grossiste.token)).status === 403);
const verif = await call("POST", "/api/swipizy/gerant/grossiste-verifier", { id: grossiste.id, verifie: true }, gerant.token);
check("le gérant donne le badge vérifié", verif.status === 200, verif.json);
check("badge recopié sur le produit", (await call("GET", `/api/swipizy/produit?id=${pid}`)).json?.vendeurVerifie === true);

// Commande livrée, puis avis et garantie.
const o2 = await call("POST", "/api/swipizy/commander", { ...order, telephone: "0770000010", quantite: 1 });
const lst = await call("GET", "/api/swipizy/gerant/commandes?statut=NOUVELLE", undefined, gerant.token);
const c2 = lst.json.items.find((x) => x.code === o2.json.code);
check("historique du numéro joint à la commande", c2?.historique?.livrees === 0 && c2?.aRisque === false, c2);
const appel = await call("POST", "/api/swipizy/gerant/appel", { id: c2.id }, gerant.token);
check("appel noté (tentatives)", appel.json?.tentativesAppel === 1 && !!appel.json?.dernierAppel, appel.json);
check("noter un appel : réservé au gérant", (await call("POST", "/api/swipizy/gerant/appel", { id: c2.id }, grossiste.token)).status === 403);
const avTot = await call("POST", "/api/swipizy/avis", { code: o2.json.code, telephone: "0770000010", note: 5, texte: "Top" });
check("pas d'avis avant la livraison", avTot.status === 400, avTot.json);
for (const st of ["CONFIRMEE", "TRANSMISE", "EXPEDIEE", "LIVREE"]) await call("POST", "/api/swipizy/gerant/commande-statut", { id: c2.id, statut: st }, gerant.token);
const sv = await call("GET", `/api/swipizy/suivi?code=${o2.json.code}&telephone=0770000010`);
check("suivi : avis et garantie possibles après livraison", sv.json?.peutDonnerAvis === true && sv.json?.peutReclamer === true && !!sv.json?.livreeLe, sv.json);
check("avis refusé avec un autre téléphone", (await call("POST", "/api/swipizy/avis", { code: o2.json.code, telephone: "0550000000", note: 5 })).status === 404);
const photo = new Blob([Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==", "base64")], { type: "image/png" });
const fa = new FormData();
fa.append("code", o2.json.code); fa.append("telephone", "0770000010"); fa.append("note", "4"); fa.append("texte", "Conforme à la vidéo, livré vite");
fa.append("photo", photo, "colis.png");
const av = await call("POST", "/api/swipizy/avis", fa);
check("avis avec photo accepté après livraison", av.status === 200 && av.json.ok === true, av.json);
check("un seul avis par commande", (await call("POST", "/api/swipizy/avis", { code: o2.json.code, telephone: "0770000010", note: 1 })).status === 400);
check("avis pas encore public", (await call("GET", `/api/swipizy/avis?produit=${pid}`)).json?.items?.length === 0);
const enAttente = await call("GET", "/api/swipizy/gerant/avis?statut=EN_ATTENTE", undefined, gerant.token);
const avG = enAttente.json?.items?.find((x) => x.produit === pid);
check("le gérant voit l'avis en attente avec sa photo", !!avG && !!avG.photo && avG.prenom === "Amina", enAttente.json);
await call("POST", "/api/swipizy/gerant/avis-decision", { id: avG.id, publier: true }, gerant.token);
const avPub = await call("GET", `/api/swipizy/avis?produit=${pid}`);
check("avis publié : note 4,0 et prénom seulement", avPub.json?.nbAvis === 1 && avPub.json?.noteX10 === 40 && avPub.json.items[0].prenom === "Amina" && !("telephone" in avPub.json.items[0]), avPub.json);
check("note visible sur le produit", (await call("GET", `/api/swipizy/produit?id=${pid}`)).json?.noteX10 === 40);
const photoAvis = await fetch(`${BASE}/api/files/avis/${avG.id}/${avG.photo}`);
check("photo d'un avis publié lisible", photoAvis.status === 200, photoAvis.status);

const rc0 = await call("POST", "/api/swipizy/reclamation", { code: o2.json.code, telephone: "0770000010", motif: "VOLE", texte: "Cassé" });
check("motif de réclamation inconnu refusé", rc0.status === 400, rc0.json);
const rc = await call("POST", "/api/swipizy/reclamation", { code: o2.json.code, telephone: "0770000010", motif: "ABIME", texte: "La poignée est cassée" });
check("garantie : problème signalé", rc.status === 200, rc.json);
check("une seule réclamation par commande", (await call("POST", "/api/swipizy/reclamation", { code: o2.json.code, telephone: "0770000010", motif: "AUTRE", texte: "Encore" })).status === 400);
check("réclamations réservées au gérant", (await call("GET", "/api/collections/reclamations/records")).json?.items?.length === 0);
const rcs = await call("GET", "/api/swipizy/gerant/reclamations?statut=OUVERTE", undefined, gerant.token);
const rcG = rcs.json?.items?.find((x) => x.commande?.code === o2.json.code);
check("le gérant voit la réclamation avec la commande", rcG?.motif === "ABIME" && rcG?.commande?.telephone === "0770000010", rcs.json);
await call("POST", "/api/swipizy/gerant/reclamation-decision", { id: rcG.id, accepter: true, reponse: "Échange gratuit envoyé" }, gerant.token);
const sv2 = await call("GET", `/api/swipizy/suivi?code=${o2.json.code}&telephone=0770000010`);
check("la cliente voit la réponse", sv2.json?.reclamation?.statut === "ACCEPTEE" && sv2.json?.peutReclamer === false && sv2.json?.peutDonnerAvis === false, sv2.json);

const statsG = await call("GET", "/api/swipizy/grossiste/produits", undefined, grossiste.token);
const st = statsG.json?.items?.find((x) => x.id === pid)?.stats;
check("statistiques du grossiste par produit", st?.vues === 1 && st?.partages === 1 && st?.favoris === 1 && st?.livrees === 1 && st?.nbAvis === 1, st);
const tamper2 = await call("PATCH", `${P}/${pid}`, { vendeurNom: "Faux", vendeurVerifie: false, noteX10: 50 }, grossiste.token);
check("le grossiste ne change ni son nom public, ni son badge, ni sa note", tamper2.json?.vendeurNom === "Commerce grossiste" && tamper2.json?.vendeurVerifie === true && tamper2.json?.noteX10 === 40, tamper2.json);

const retire = await call("PATCH", `${P}/${pid}`, { statut: "RETIRE" }, grossiste.token);
check("le grossiste retire son produit", retire.json?.statut === "RETIRE", retire.json);
check("produit retiré : plus de commande", (await call("POST", "/api/swipizy/commander", { ...order, telephone: "0770000003" })).status === 400);
const sante = await call("GET", "/api/swipizy/sante");
check("page de santé", sante.status === 200 && sante.json.etat === "ok", sante.json);

console.log(`\n${passed} vérifications réussies, ${failed} en échec`);
if (failed > 0) process.exit(1);
