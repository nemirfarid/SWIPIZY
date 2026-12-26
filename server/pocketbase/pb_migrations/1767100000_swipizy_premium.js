/// <reference path="../pb_data/types.d.ts" />
// SWIPIZY — fonctions « premium » (étude des concurrents du 26 déc. 2026) :
// - arabe : titre et description en arabe, mots-clés de recherche (darija comprise) ;
// - confiance : nom du vendeur et badge « grossiste vérifié » sur chaque produit, avis vérifiés
//   avec photo (seulement après une commande livrée), réclamations « Garantie SWIPIZY » ;
// - anti-refus : nombre d'appels et date du dernier appel sur chaque commande ;
// - statistiques des grossistes : vues, partages et favoris par vidéo (comptes anonymes).
// Toutes les données restent sur ce serveur, hébergé en Algérie.
migrate((app) => {
  const gerant = '@request.auth.role = "GERANT"';
  const dates = () => [
    { name: "created", type: "autodate", onCreate: true, onUpdate: false },
    { name: "updated", type: "autodate", onCreate: true, onUpdate: true },
  ];
  const compteur = (name, hidden) => new NumberField({ name, min: 0, max: 1000000000, onlyInt: true, hidden: !!hidden });

  const users = app.findCollectionByNameOrId("users");
  users.fields.add(new DateField({ name: "verifieLe" }));
  app.save(users);

  const produits = app.findCollectionByNameOrId("produits");
  produits.fields.add(new TextField({ name: "titreAr", max: 90 }));
  produits.fields.add(new TextField({ name: "descriptionAr", max: 1200 }));
  produits.fields.add(new TextField({ name: "motsCles", max: 300 }));
  produits.fields.add(new TextField({ name: "vendeurNom", max: 100 }));
  produits.fields.add(new BoolField({ name: "vendeurVerifie" }));
  // Note moyenne × 10 (46 = 4,6 étoiles) et nombre d'avis publiés.
  produits.fields.add(new NumberField({ name: "noteX10", min: 0, max: 50, onlyInt: true }));
  produits.fields.add(compteur("nbAvis", false));
  produits.fields.add(compteur("nbVues", true));
  produits.fields.add(compteur("nbPartages", true));
  produits.fields.add(compteur("nbFavoris", true));
  app.save(produits);

  const commandes = app.findCollectionByNameOrId("commandes");
  commandes.fields.add(new NumberField({ name: "tentativesAppel", min: 0, max: 1000, onlyInt: true }));
  commandes.fields.add(new DateField({ name: "dernierAppel" }));
  commandes.fields.add(new DateField({ name: "livreeLe" }));
  commandes.fields.add(new BoolField({ name: "avisDonne" }));
  app.save(commandes);

  const reglages = app.findCollectionByNameOrId("reglages");
  reglages.fields.add(new NumberField({ name: "delaiReclamationJours", min: 1, max: 30, onlyInt: true }));
  app.save(reglages);
  try {
    const r = app.findFirstRecordByFilter("reglages", "cle = 'principal'");
    if (!(r.getInt("delaiReclamationJours") > 0)) {
      r.set("delaiReclamationJours", 3);
      app.save(r);
    }
  } catch (_) {}

  // Avis : créés seulement par la route /api/swipizy/avis, avec le code et le téléphone d'une
  // commande livrée. Visibles de tous une fois publiés par le gérant.
  const avis = new Collection({
    type: "base",
    name: "avis",
    listRule: 'statut = "PUBLIE" || ' + gerant,
    viewRule: 'statut = "PUBLIE" || ' + gerant,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "commande", type: "relation", collectionId: commandes.id, maxSelect: 1, required: true, cascadeDelete: true, hidden: true },
      { name: "produit", type: "relation", collectionId: produits.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "grossiste", type: "relation", collectionId: users.id, maxSelect: 1, required: true, cascadeDelete: false },
      // Prénom seulement, jamais le nom complet ni le téléphone.
      { name: "prenom", type: "text", max: 40 },
      { name: "note", type: "number", min: 1, max: 5, onlyInt: true, required: true },
      { name: "texte", type: "text", max: 300 },
      {
        name: "photo", type: "file", maxSelect: 1, maxSize: 5 * 1024 * 1024,
        mimeTypes: ["image/jpeg", "image/png", "image/webp"], thumbs: ["400x0"],
      },
      { name: "statut", type: "select", values: ["EN_ATTENTE", "PUBLIE", "REFUSE"], maxSelect: 1, required: true },
      ...dates(),
    ],
    indexes: [
      "CREATE UNIQUE INDEX idx_avis_commande ON avis (commande)",
      "CREATE INDEX idx_avis_produit ON avis (produit, statut)",
      "CREATE INDEX idx_avis_grossiste ON avis (grossiste, statut)",
    ],
  });
  app.save(avis);

  // Réclamations « Garantie SWIPIZY » : lues seulement par le gérant. Photo protégée.
  const reclamations = new Collection({
    type: "base",
    name: "reclamations",
    listRule: gerant,
    viewRule: gerant,
    createRule: null,
    updateRule: null,
    deleteRule: null,
    fields: [
      { name: "commande", type: "relation", collectionId: commandes.id, maxSelect: 1, required: true, cascadeDelete: true },
      { name: "motif", type: "select", values: ["ABIME", "DIFFERENT", "INCOMPLET", "AUTRE"], maxSelect: 1, required: true },
      { name: "texte", type: "text", max: 600 },
      {
        name: "photo", type: "file", maxSelect: 1, maxSize: 5 * 1024 * 1024, protected: true,
        mimeTypes: ["image/jpeg", "image/png", "image/webp"],
      },
      { name: "statut", type: "select", values: ["OUVERTE", "ACCEPTEE", "REFUSEE"], maxSelect: 1, required: true },
      { name: "reponse", type: "text", max: 600 },
      ...dates(),
    ],
    indexes: ["CREATE UNIQUE INDEX idx_reclamations_commande ON reclamations (commande)"],
  });
  app.save(reclamations);

  // Produits déjà en base : nom du vendeur recopié.
  const liste = app.findRecordsByFilter("produits", "", "", 0, 0);
  for (const p of liste) {
    try {
      const g = app.findRecordById("users", p.getString("grossiste"));
      p.set("vendeurNom", g.getString("entreprise") || g.getString("name"));
      p.set("vendeurVerifie", !!g.getString("verifieLe"));
      app.saveNoValidate(p);
    } catch (_) {}
  }
}, (app) => {
  for (const name of ["reclamations", "avis"]) {
    try { app.delete(app.findCollectionByNameOrId(name)); } catch (_) {}
  }
  const retirer = (nom, champs) => {
    const c = app.findCollectionByNameOrId(nom);
    for (const f of champs) c.fields.removeByName(f);
    app.save(c);
  };
  retirer("reglages", ["delaiReclamationJours"]);
  retirer("commandes", ["tentativesAppel", "dernierAppel", "livreeLe", "avisDonne"]);
  retirer("produits", ["titreAr", "descriptionAr", "motsCles", "vendeurNom", "vendeurVerifie", "noteX10", "nbAvis", "nbVues", "nbPartages", "nbFavoris"]);
  retirer("users", ["verifieLe"]);
});
