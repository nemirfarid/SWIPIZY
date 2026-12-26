/// <reference path="../pb_data/types.d.ts" />
// SWIPIZY — base de données de la plateforme (PocketBase 0.40.6, hébergée en Algérie).
//
// Trois sortes de personnes :
// - les clientes : pas de compte. Elles font défiler les vidéos et commandent avec leur nom et
//   leur téléphone, paiement à la livraison. Elles suivent leur commande avec un code.
// - les grossistes : un compte (collection users), validé par le gérant. Ils déposent leurs
//   produits, leur prix de gros et leur vidéo, et voient les commandes à préparer.
// - le gérant (le propriétaire de SWIPIZY) : role GERANT, donné seulement depuis le tableau de
//   bord PocketBase. Il relève 3 prix en boutique, publie, confirme et suit les commandes.
//
// Le prix de gros, les prix relevés et la marge sont des champs cachés (hidden) : l'API ne les
// renvoie jamais. Seules les routes /api/swipizy/... les montrent, à qui en a le droit
// (pb_hooks/swipizy.pb.js). Les clientes ne voient que le prix de détail.
migrate((app) => {
  const users = app.findCollectionByNameOrId("users");
  users.fields.add(new SelectField({ name: "role", values: ["GROSSISTE", "GERANT"], maxSelect: 1 }));
  users.fields.add(new SelectField({ name: "statutGrossiste", values: ["EN_ATTENTE", "VALIDE", "REFUSE"], maxSelect: 1 }));
  users.fields.add(new TextField({ name: "entreprise", max: 100 }));
  users.fields.add(new TextField({ name: "telephone", max: 20 }));
  users.fields.add(new NumberField({ name: "wilayaCode", min: 0, max: 69, onlyInt: true }));
  users.fields.add(new TextField({ name: "motifRefus", max: 300 }));
  app.save(users);

  const gerant = '@request.auth.role = "GERANT"';
  const grossiste = '@request.auth.role = "GROSSISTE" && @request.auth.statutGrossiste = "VALIDE"';
  const dates = () => [
    { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
  ];
  const money = (name, hidden = false) => ({ name, type: "number", min: 0, max: 100000000, onlyInt: true, hidden });

  // Réglages du calcul du prix et de la livraison : un seul enregistrement, changé par le gérant.
  const reglages = new Collection({
    type: "base",
    name: "reglages",
    listRule: gerant,
    viewRule: gerant,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "cle", type: "text", max: 20, required: true },
      // Prix affiché = plus bas des 3 boutiques − écart, arrondi à l'unité inférieure.
      { name: "ecartDzd", type: "number", min: 0, max: 100000, onlyInt: true },
      { name: "arrondiDzd", type: "number", min: 1, max: 1000, onlyInt: true },
      { name: "margeMinDzd", type: "number", min: 0, max: 1000000, onlyInt: true },
      // Réserve pour les colis refusés : taux / (1 − taux) × frais de retour.
      { name: "tauxRefusPct", type: "number", min: 0, max: 90, onlyInt: true },
      { name: "fraisRetourDzd", type: "number", min: 0, max: 100000, onlyInt: true },
      { name: "livraisonDomicileDzd", type: "number", min: 0, max: 100000, onlyInt: true },
      { name: "livraisonRelaisDzd", type: "number", min: 0, max: 100000, onlyInt: true },
      ...dates(),
    ],
    indexes: ["CREATE UNIQUE INDEX idx_reglages_cle ON reglages (cle)"],
  });
  app.save(reglages);
  const r = new Record(reglages);
  r.set("cle", "principal");
  r.set("ecartDzd", 50);
  r.set("arrondiDzd", 50);
  r.set("margeMinDzd", 500);
  // Exemples à remplacer par les chiffres du livreur choisi.
  r.set("tauxRefusPct", 20);
  r.set("fraisRetourDzd", 400);
  r.set("livraisonDomicileDzd", 600);
  r.set("livraisonRelaisDzd", 400);
  app.save(r);

  const categories = ["MAISON", "CUISINE", "BEAUTE", "MODE", "ENFANTS", "ELECTRONIQUE", "SPORT", "AUTO", "AUTRE"];
  const produits = new Collection({
    type: "base",
    name: "produits",
    // Les clientes voient seulement les produits publiés ; le grossiste voit les siens ; le gérant voit tout.
    listRule: 'statut = "PUBLIE" || grossiste = @request.auth.id || ' + gerant,
    viewRule: 'statut = "PUBLIE" || grossiste = @request.auth.id || ' + gerant,
    createRule: grossiste + " && @request.body.grossiste = @request.auth.id",
    updateRule: grossiste + " && grossiste = @request.auth.id",
    deleteRule: null,
    fields: [
      { name: "grossiste", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: false },
      { name: "titre", type: "text", min: 3, max: 90, required: true },
      { name: "description", type: "text", max: 1200 },
      { name: "categorie", type: "select", values: categories, maxSelect: 1, required: true },
      {
        name: "video", type: "file", maxSelect: 1, maxSize: 60 * 1024 * 1024, required: true,
        mimeTypes: ["video/mp4", "video/quicktime", "video/webm", "video/3gpp"],
      },
      {
        name: "affiche", type: "file", maxSelect: 1, maxSize: 5 * 1024 * 1024,
        mimeTypes: ["image/jpeg", "image/png", "image/webp"], thumbs: ["400x0"],
      },
      { name: "stock", type: "number", min: 0, max: 1000000, onlyInt: true },
      money("prixGrosDzd", true),
      money("prixMarche1Dzd", true),
      money("prixMarche2Dzd", true),
      money("prixMarche3Dzd", true),
      { name: "sourcesMarche", type: "text", max: 600, hidden: true },
      money("margeDzd", true),
      // Le seul prix que voient les clientes, calculé par le serveur.
      money("prixDetailDzd"),
      {
        name: "statut", type: "select", maxSelect: 1,
        values: ["A_PRIXER", "PUBLIE", "MARGE_TROP_FAIBLE", "REFUSE", "RETIRE"],
      },
      { name: "motif", type: "text", max: 300 },
      { name: "publieLe", type: "date" },
      ...dates(),
    ],
    indexes: [
      "CREATE INDEX idx_produits_statut ON produits (statut, publieLe)",
      "CREATE INDEX idx_produits_grossiste ON produits (grossiste)",
    ],
  });
  app.save(produits);

  const commandes = new Collection({
    type: "base",
    name: "commandes",
    // Créées seulement par la route /api/swipizy/commander ; lues et changées par le gérant.
    listRule: gerant,
    viewRule: gerant,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "code", type: "text", min: 8, max: 8, required: true, pattern: "^[A-Z0-9]{8}$" },
      { name: "produit", type: "relation", collectionId: produits.id, maxSelect: 1, required: true, cascadeDelete: false },
      { name: "grossiste", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: false },
      { name: "titreProduit", type: "text", max: 90 },
      { name: "quantite", type: "number", min: 1, max: 5, onlyInt: true, required: true },
      money("prixUnitaireDzd"),
      money("livraisonDzd"),
      money("totalDzd"),
      money("duAuGrossisteDzd", true),
      { name: "nom", type: "text", min: 2, max: 80, required: true },
      { name: "telephone", type: "text", max: 10, required: true, pattern: "^0[567][0-9]{8}$" },
      { name: "wilayaCode", type: "number", min: 1, max: 69, onlyInt: true, required: true },
      { name: "commune", type: "text", min: 2, max: 80, required: true },
      { name: "adresse", type: "text", max: 240 },
      { name: "modeLivraison", type: "select", values: ["DOMICILE", "RELAIS"], maxSelect: 1, required: true },
      { name: "note", type: "text", max: 300 },
      {
        name: "statut", type: "select", maxSelect: 1, required: true,
        values: ["NOUVELLE", "CONFIRMEE", "TRANSMISE", "EXPEDIEE", "LIVREE", "RETOURNEE", "ANNULEE"],
      },
      // Vrai quand le stock du produit a été retiré pour cette commande (à la confirmation).
      { name: "stockRetire", type: "bool" },
      ...dates(),
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_commandes_code ON commandes (code)",
      "CREATE INDEX idx_commandes_statut ON commandes (statut, created)",
      "CREATE INDEX idx_commandes_grossiste ON commandes (grossiste)",
      "CREATE INDEX idx_commandes_telephone ON commandes (telephone)",
    ],
  });
  app.save(commandes);
}, (app) => {
  for (const name of ["commandes", "produits", "reglages"]) {
    try { app.delete(app.findCollectionByNameOrId(name)); } catch (_) {}
  }
  const users = app.findCollectionByNameOrId("users");
  for (const f of ["role", "statutGrossiste", "entreprise", "telephone", "wilayaCode", "motifRefus"]) {
    users.fields.removeByName(f);
  }
  app.save(users);
});
