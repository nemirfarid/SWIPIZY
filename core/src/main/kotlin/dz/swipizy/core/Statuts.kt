package dz.swipizy.core

/** Étapes d'une commande, du clic Acheter à la livraison (mêmes codes que le serveur). */
enum class StatutCommande(val libelle: String, val explication: String, val terminee: Boolean = false) {
    NOUVELLE("Reçue", "Nous vous appelons pour confirmer votre commande."),
    CONFIRMEE("Confirmée", "Votre commande est confirmée, elle est en préparation."),
    TRANSMISE("En préparation", "Le colis est en préparation chez le fournisseur."),
    EXPEDIEE("En route", "Le colis est chez le livreur. Vous payez à la réception."),
    LIVREE("Livrée", "Commande livrée. Merci pour votre confiance !", terminee = true),
    RETOURNEE("Retournée", "Le colis n'a pas été remis.", terminee = true),
    ANNULEE("Annulée", "Cette commande a été annulée.", terminee = true);

    /** Ordre d'affichage sur la frise de suivi (0 à 3), ou -1 quand la commande s'est arrêtée. */
    val etape: Int get() = when (this) {
        NOUVELLE -> 0
        CONFIRMEE, TRANSMISE -> 1
        EXPEDIEE -> 2
        LIVREE -> 3
        RETOURNEE, ANNULEE -> -1
    }

    /** Ce que le gérant peut faire ensuite (même tableau que prix.js, TRANSITIONS). */
    val suivantesGerant: List<StatutCommande> get() = when (this) {
        NOUVELLE -> listOf(CONFIRMEE, ANNULEE)
        CONFIRMEE -> listOf(TRANSMISE, ANNULEE)
        TRANSMISE -> listOf(EXPEDIEE, ANNULEE)
        EXPEDIEE -> listOf(LIVREE, RETOURNEE)
        LIVREE, RETOURNEE, ANNULEE -> emptyList()
    }

    /** Texte du bouton du gérant pour passer à ce statut. */
    val action: String get() = when (this) {
        NOUVELLE -> "Remettre en attente"
        CONFIRMEE -> "Confirmer (cliente appelée)"
        TRANSMISE -> "Transmettre au grossiste"
        EXPEDIEE -> "Colis chez le livreur"
        LIVREE -> "Livrée et payée"
        RETOURNEE -> "Retournée"
        ANNULEE -> "Annuler"
    }

    companion object {
        fun de(code: String): StatutCommande? = entries.firstOrNull { it.name == code }
    }
}

enum class StatutProduit(val libelle: String) {
    A_PRIXER("En vérification"),
    PUBLIE("En vente"),
    MARGE_TROP_FAIBLE("Prix à revoir"),
    REFUSE("Refusé"),
    RETIRE("Retiré de la vente");

    companion object {
        fun de(code: String): StatutProduit? = entries.firstOrNull { it.name == code }
    }
}

enum class StatutGrossiste(val libelle: String) {
    EN_ATTENTE("En attente de validation"),
    VALIDE("Validé"),
    REFUSE("Refusé");

    companion object {
        fun de(code: String): StatutGrossiste? = entries.firstOrNull { it.name == code }
    }
}

enum class Categorie(val libelle: String) {
    MAISON("Maison"),
    CUISINE("Cuisine"),
    BEAUTE("Beauté"),
    MODE("Mode"),
    ENFANTS("Enfants"),
    ELECTRONIQUE("High-tech"),
    SPORT("Sport"),
    AUTO("Auto"),
    AUTRE("Autres");

    companion object {
        fun de(code: String): Categorie? = entries.firstOrNull { it.name == code }
    }
}
