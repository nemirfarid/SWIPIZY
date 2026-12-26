# SWIPIZY

Plateforme algérienne de vidéos produits. Les grossistes déposent leurs produits en vidéo avec
leur prix de gros ; les clientes font défiler les vidéos et commandent avec le bouton **Acheter**,
paiement à la livraison. Le prix de vente est calculé par le serveur pour être parmi les plus bas
du marché.

Toutes les données de l'appli restent sur un serveur hébergé en Algérie (PocketBase). Aucun
service cloud étranger (pas de Firebase, pas de sauvegarde Google).

## Les trois parcours

| Qui | Compte | Ce qu'il fait |
|---|---|---|
| Cliente | aucun | Fait défiler les vidéos, commande (nom, mobile, wilaya, commune, adresse), suit sa commande avec un code. |
| Grossiste | oui, validé par le gérant | Dépose ses produits (vidéo, prix de gros, stock), prépare les colis confirmés. Ne voit ni le téléphone ni l'adresse des clientes. |
| Gérant | rôle GERANT donné dans le tableau de bord | Relève 3 prix en boutique, publie, confirme les commandes par téléphone, valide les grossistes, règle les prix. |

## Fonctions premium (étude des concurrents, 26 déc. 2026)

Reconstruites à notre façon à partir de ce que l'on voit chez TikTok Shop, Meesho, Pinduoduo,
Whatnot, Alibaba.com et les modules Shopify de vidéos (aucun code, texte ou visuel repris) :

- **Arabe** : choix de la langue au premier lancement, écrans clientes de droite à gauche, titre
  et description en arabe écrits par le gérant, mots-clés de recherche (darija comprise).
- **Confiance** : badge « grossiste vérifié » donné par le gérant, vitrine de chaque grossiste
  (note, ventes livrées, produits, bouton Suivre), avis vérifiés avec photo publiés seulement après
  une commande livrée, Garantie SWIPIZY (problème signalé dans les jours qui suivent la livraison).
- **Anti-refus** : historique du numéro (livrées, refusées), signal « à risque », bouton WhatsApp
  avec message prêt, essais d'appel notés.
- **Retour des clientes** : favoris et vendeurs suivis sur le téléphone, partage WhatsApp avec une
  page web légère `/p/ID`, alertes (commande qui avance, favori moins cher, retour en stock) sans
  Firebase : le téléphone interroge lui-même le serveur.
- **Recherche** par mots, catégorie et prix maximum ; **économie de données** (vidéo au toucher sur
  les données mobiles) ; **statistiques** anonymes par vidéo pour les grossistes.

## Calcul du prix (`server/pocketbase/pb_hooks/prix.js`)

Prix affiché = (plus bas des 3 prix relevés − 50 DA), arrondi vers le bas à 50 DA.
Publié seulement si la marge reste d'au moins 500 DA après la réserve pour les colis refusés
(taux de refus / (1 − taux) × frais de retour ; 20 % et 400 DA donnent 100 DA). Tous ces chiffres
se changent dans l'espace gérant. Le prix de gros, les prix relevés et la marge ne sortent jamais
par l'API publique.

## Organisation

- `app/` : appli Android (Kotlin, Jetpack Compose, Media3 pour les vidéos).
- `core/` : logique pure (vérifications, montants, statuts), testée sans téléphone.
- `server/pocketbase/` : migrations, hooks, tests du serveur, dossier de test pour Windows.
- `.github/workflows/ci.yml` : tests, APK de test et dossier serveur Windows à chaque envoi.

## Essayer

1. Dans GitHub, onglet Actions, dernier passage vert : télécharger `SWIPIZY-APK-test` et
   `serveur-test-swipizy-windows`.
2. Sur l'ordinateur : lire `LISEZ-MOI.txt` du dossier serveur (port 8095).
3. Sur le téléphone : installer l'APK, onglet **Pro**, bouton **Serveur**, taper l'adresse.
