package dz.swipizy.app.ui.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.ReadOnlyComposable
import dz.swipizy.core.Categorie
import dz.swipizy.core.MotifReclamation
import dz.swipizy.core.StatutCommande

/**
 * Langue des écrans des clientes : français ou arabe (de droite à gauche). Les espaces grossiste
 * et gérant restent en français pour l'instant. Les prix restent en chiffres lisibles par tous.
 */
enum class Langue(val code: String) {
    FR("fr"), AR("ar");

    companion object {
        fun de(code: String?): Langue? = entries.firstOrNull { it.code == code }
    }
}

val LocalLangue = compositionLocalOf { Langue.FR }

/** Le texte dans la langue choisie. */
@Composable
@ReadOnlyComposable
fun tr(fr: String, ar: String): String = if (LocalLangue.current == Langue.AR) ar else fr

fun Langue.t(fr: String, ar: String): String = if (this == Langue.AR) ar else fr

fun Categorie.nom(l: Langue): String = if (l == Langue.AR) libelleAr else libelle
fun StatutCommande.nom(l: Langue): String = if (l == Langue.AR) libelleAr else libelle
fun StatutCommande.texte(l: Langue): String = if (l == Langue.AR) explicationAr else explication
fun MotifReclamation.nom(l: Langue): String = if (l == Langue.AR) libelleAr else libelle

/**
 * Messages d'erreur connus (vérifications de l'appli et du serveur), traduits en arabe.
 * Un message inconnu reste en français plutôt que d'être mal traduit.
 */
object Traduction {
    private val AR = mapOf(
        "Indiquez votre nom et prénom." to "أدخل الاسم واللقب.",
        "Numéro de mobile algérien (05, 06 ou 07)." to "رقم هاتف نقال جزائري (05 أو 06 أو 07).",
        "Indiquez votre commune." to "أدخل البلدية.",
        "L'adresse est trop longue." to "العنوان طويل جدا.",
        "Indiquez votre adresse." to "أدخل عنوانك.",
        "Rupture de stock." to "نفدت الكمية.",
        "Choisissez votre wilaya." to "اختر الولاية.",
        "Serveur injoignable. Vérifiez le Wi-Fi et l'adresse du serveur." to "تعذر الاتصال بالخادم. تحقق من الإنترنت.",
        "Le serveur a un souci. Réessayez dans un instant." to "مشكل في الخادم. أعد المحاولة بعد قليل.",
        "Trop de demandes, réessayez dans une minute." to "طلبات كثيرة، أعد المحاولة بعد دقيقة.",
        "Commande introuvable." to "الطلب غير موجود.",
        "Ce produit n'est plus en vente." to "هذا المنتج لم يعد معروضا للبيع.",
        "Ce produit est en rupture de stock." to "نفدت كمية هذا المنتج.",
        "Indiquez un numéro de mobile algérien (05, 06 ou 07)." to "أدخل رقم هاتف نقال جزائري (05 أو 06 أو 07).",
        "Indiquez votre adresse pour la livraison à domicile." to "أدخل عنوانك للتوصيل إلى المنزل.",
        "Vous pourrez donner votre avis une fois la commande livrée." to "يمكنك تقييم الطلب بعد توصيله.",
        "Vous avez déjà donné votre avis sur cette commande. Merci !" to "لقد قيمت هذا الطلب من قبل. شكرا!",
        "Choisissez une note de 1 à 5 étoiles." to "اختر تقييما من 1 إلى 5 نجوم.",
        "Merci ! Votre avis sera visible après vérification." to "شكرا! سيظهر تقييمك بعد المراجعة.",
        "Problème signalé. Nous vous appelons pour trouver une solution." to "تم الإبلاغ عن المشكل. سنتصل بك لإيجاد حل.",
        "Un problème est déjà signalé pour cette commande. Nous vous appelons." to "تم الإبلاغ عن مشكل لهذا الطلب من قبل. سنتصل بك.",
        "Choisissez le problème." to "اختر المشكل.",
        "Décrivez le problème en quelques mots." to "صف المشكل في بضع كلمات.",
        "La garantie commence à la livraison." to "يبدأ الضمان عند التوصيل.",
        "Introuvable." to "غير موجود.",
        "La demande n'a pas abouti." to "لم ينجح الطلب.",
    )

    fun message(fr: String?, l: Langue): String {
        val m = fr ?: return ""
        if (l != Langue.AR) return m
        AR[m]?.let { return it }
        // Messages avec un nombre : « Il ne reste que 2 pièce(s). », « Vous avez déjà 3 commandes en cours… »
        Regex("""^Il ne reste que (\d+) pièce\(s\)\.$""").matchEntire(m)?.let { return "بقيت ${it.groupValues[1]} قطعة فقط." }
        Regex("""^Entre 1 et (\d+) pièces\.$""").matchEntire(m)?.let { return "من 1 إلى ${it.groupValues[1]} قطع." }
        if (m.startsWith("Vous avez déjà") && m.contains("commandes en cours")) return "لديك عدة طلبات قيد التأكيد. سنتصل بك لتأكيدها."
        if (m.startsWith("Le délai de")) return "انتهت مدة الإبلاغ عن المشكل بعد التوصيل."
        return m
    }
}
