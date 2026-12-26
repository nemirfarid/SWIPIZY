package dz.swipizy.core

/**
 * Vérifications de ce que tape la cliente ou le grossiste, avec les mêmes règles que le serveur
 * (server/pocketbase/pb_hooks/prix.js et swipizy.js). Le serveur revérifie tout : ces règles
 * servent seulement à afficher l'erreur tout de suite, sans attendre le réseau.
 */
object Saisie {
    private val MOBILE = Regex("^0[567][0-9]{8}$")

    /** "0555 12 34 56", "+213 555123456" ou "00213555123456" → "0555123456" ; null si ce n'est pas un mobile. */
    fun telephoneMobile(brut: String): String? {
        var t = brut.filterNot { it.isWhitespace() || it == '.' || it == '-' || it == '(' || it == ')' }
        t = when {
            t.startsWith("+213") -> "0" + t.drop(4)
            t.startsWith("00213") -> "0" + t.drop(5)
            t.startsWith("213") && t.length == 12 -> "0" + t.drop(3)
            else -> t
        }
        return if (MOBILE.matches(t)) t else null
    }

    fun erreurNom(nom: String): String? =
        if (nom.trim().length !in 2..80) "Indiquez votre nom et prénom." else null

    fun erreurTelephone(tel: String): String? =
        if (telephoneMobile(tel) == null) "Numéro de mobile algérien (05, 06 ou 07)." else null

    fun erreurCommune(commune: String): String? =
        if (commune.trim().length !in 2..80) "Indiquez votre commune." else null

    fun erreurAdresse(adresse: String, mode: ModeLivraison): String? = when {
        adresse.trim().length > 240 -> "L'adresse est trop longue."
        mode == ModeLivraison.DOMICILE && adresse.trim().length < 4 -> "Indiquez votre adresse."
        else -> null
    }

    fun erreurQuantite(quantite: Int, stock: Int): String? = when {
        quantite !in 1..QUANTITE_MAX -> "Entre 1 et $QUANTITE_MAX pièces."
        quantite > stock -> if (stock > 0) "Il ne reste que $stock pièce(s)." else "Rupture de stock."
        else -> null
    }

    fun erreurEmail(email: String): String? {
        val e = email.trim()
        return if (e.length in 5..200 && e.count { it == '@' } == 1 && e.substringAfter('@').contains('.') && e.none { it.isWhitespace() }) null
        else "Adresse e-mail non valable."
    }

    fun erreurMotDePasse(motDePasse: String): String? =
        if (motDePasse.length < 8) "8 caractères au moins." else null

    fun erreurPrix(texte: String): String? {
        val n = montant(texte)
        return if (n == null || n <= 0) "Entrez un prix en dinars." else null
    }

    /** "2 750", "2750 DA", "2.750" → 2750 ; null si ce n'est pas un nombre entier positif. */
    fun montant(texte: String): Int? {
        val chiffres = texte.trim().removeSuffix("DA").removeSuffix("da").filterNot { it.isWhitespace() || it == '.' || it == '\u202F' || it == '\u00A0' }
        if (chiffres.isEmpty() || chiffres.length > 9 || chiffres.any { !it.isDigit() }) return null
        return chiffres.toInt()
    }

    const val QUANTITE_MAX = 5
}

enum class ModeLivraison(val code: String, val libelle: String) {
    DOMICILE("DOMICILE", "À domicile"),
    RELAIS("RELAIS", "Point relais");
}

/** Montant à payer à la livraison, tel que le serveur le calcule (prix.js, totalCommande). */
data class Total(val produitsDzd: Int, val livraisonDzd: Int) {
    val totalDzd: Int get() = produitsDzd + livraisonDzd

    companion object {
        fun de(prixUnitaireDzd: Int, quantite: Int, mode: ModeLivraison, domicileDzd: Int, relaisDzd: Int): Total =
            Total(prixUnitaireDzd * quantite, if (mode == ModeLivraison.RELAIS) relaisDzd else domicileDzd)
    }
}
