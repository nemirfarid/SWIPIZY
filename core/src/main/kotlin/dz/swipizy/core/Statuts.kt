package dz.swipizy.core

/** Étapes d'une commande, du clic Acheter à la livraison (mêmes codes que le serveur). */
enum class StatutCommande(
    val libelle: String,
    val explication: String,
    val libelleAr: String,
    val explicationAr: String,
    val terminee: Boolean = false,
) {
    NOUVELLE("Reçue", "Nous vous appelons pour confirmer votre commande.", "مستلمة", "سنتصل بك لتأكيد طلبك."),
    CONFIRMEE("Confirmée", "Votre commande est confirmée, elle est en préparation.", "مؤكدة", "تم تأكيد طلبك وهو قيد التحضير."),
    TRANSMISE("En préparation", "Le colis est en préparation chez le fournisseur.", "قيد التحضير", "الطرد قيد التحضير عند المورد."),
    EXPEDIEE("En route", "Le colis est chez le livreur. Vous payez à la réception.", "في الطريق", "الطرد عند عامل التوصيل. تدفع عند الاستلام."),
    LIVREE("Livrée", "Commande livrée. Merci pour votre confiance !", "تم التوصيل", "تم توصيل الطلب. شكرا على ثقتك!", terminee = true),
    RETOURNEE("Retournée", "Le colis n'a pas été remis.", "مرتجع", "لم يتم تسليم الطرد.", terminee = true),
    ANNULEE("Annulée", "Cette commande a été annulée.", "ملغاة", "تم إلغاء هذا الطلب.", terminee = true);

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

enum class Categorie(val libelle: String, val libelleAr: String) {
    MAISON("Maison", "المنزل"),
    CUISINE("Cuisine", "المطبخ"),
    BEAUTE("Beauté", "الجمال"),
    MODE("Mode", "الموضة"),
    ENFANTS("Enfants", "الأطفال"),
    ELECTRONIQUE("High-tech", "إلكترونيات"),
    SPORT("Sport", "رياضة"),
    AUTO("Auto", "سيارات"),
    AUTRE("Autres", "أخرى");

    companion object {
        fun de(code: String): Categorie? = entries.firstOrNull { it.name == code }
    }
}

/** Problème signalé avec la Garantie SWIPIZY (mêmes codes que le serveur, premium.js). */
enum class MotifReclamation(val libelle: String, val libelleAr: String) {
    ABIME("Produit abîmé ou cassé", "المنتج تالف أو مكسور"),
    DIFFERENT("Différent de la vidéo", "مختلف عن الفيديو"),
    INCOMPLET("Il manque une pièce", "ينقصه جزء"),
    AUTRE("Autre problème", "مشكل آخر");
}

/** Une note × 10 (46) en texte court : « 4,6 ». */
object Notes {
    fun texte(noteX10: Int): String {
        val n = noteX10.coerceIn(0, 50)
        return "${n / 10},${n % 10}"
    }

    /** Lien WhatsApp vers un mobile algérien : 0555123456 → https://wa.me/213555123456 */
    fun lienWhatsApp(telephone: String, message: String): String? {
        val t = Saisie.telephoneMobile(telephone) ?: return null
        return "https://wa.me/213" + t.drop(1) + "?text=" + java.net.URLEncoder.encode(message, "UTF-8").replace("+", "%20")
    }
}
