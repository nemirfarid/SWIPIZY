package dz.swipizy.app.data

import dz.swipizy.core.Categorie
import dz.swipizy.core.StatutCommande
import dz.swipizy.core.StatutGrossiste
import dz.swipizy.core.StatutProduit
import org.json.JSONArray
import org.json.JSONObject

/** Produit tel que les clientes le voient : jamais de prix de gros ni de marge. */
data class ProduitPublic(
    val id: String,
    val titre: String,
    val description: String,
    val categorie: Categorie?,
    val video: String,
    val affiche: String,
    val stock: Int,
    val prixDetailDzd: Int,
)

data class Livraison(val domicileDzd: Int, val relaisDzd: Int)

data class DemandeCommande(
    val produitId: String,
    val quantite: Int,
    val nom: String,
    val telephone: String,
    val wilayaCode: Int,
    val commune: String,
    val adresse: String,
    val modeLivraison: String,
    val note: String,
)

data class CommandeConfirmee(
    val code: String,
    val titreProduit: String,
    val quantite: Int,
    val prixUnitaireDzd: Int,
    val livraisonDzd: Int,
    val totalDzd: Int,
)

data class SuiviCommande(
    val code: String,
    val titreProduit: String,
    val quantite: Int,
    val totalDzd: Int,
    val modeLivraison: String,
    val statut: StatutCommande?,
    val creee: String,
)

/** Commande gardée sur le téléphone de la cliente pour la suivre sans compte. */
data class CommandeLocale(val code: String, val telephone: String, val titre: String, val totalDzd: Int, val creeeLe: Long)

data class Utilisateur(
    val id: String,
    val email: String,
    val nom: String,
    val entreprise: String,
    val role: String,
    val statutGrossiste: StatutGrossiste?,
    val motifRefus: String,
) {
    val estGerant: Boolean get() = role == "GERANT"
    val estGrossisteValide: Boolean get() = role == "GROSSISTE" && statutGrossiste == StatutGrossiste.VALIDE
}

data class Session(val jeton: String, val utilisateur: Utilisateur)

data class ProduitGrossiste(
    val id: String,
    val titre: String,
    val description: String,
    val categorie: Categorie?,
    val video: String,
    val affiche: String,
    val stock: Int,
    val prixGrosDzd: Int,
    val statut: StatutProduit?,
    val motif: String,
)

data class ProduitGerant(
    val base: ProduitGrossiste,
    val prixMarche: List<Int>,
    val sourcesMarche: String,
    val prixDetailDzd: Int,
    val margeDzd: Int,
    val grossisteNom: String,
    val grossisteTelephone: String,
)

data class CalculPrix(val ok: Boolean, val prixDetailDzd: Int, val margeDzd: Int, val reserveDzd: Int, val plusBasDzd: Int, val motif: String)

data class CommandeGrossiste(
    val id: String,
    val code: String,
    val titreProduit: String,
    val quantite: Int,
    val duAuGrossisteDzd: Int,
    val wilayaCode: Int,
    val statut: StatutCommande?,
    val creee: String,
)

data class CommandeGerant(
    val id: String,
    val code: String,
    val titreProduit: String,
    val quantite: Int,
    val prixUnitaireDzd: Int,
    val livraisonDzd: Int,
    val totalDzd: Int,
    val duAuGrossisteDzd: Int,
    val nom: String,
    val telephone: String,
    val wilayaCode: Int,
    val commune: String,
    val adresse: String,
    val modeLivraison: String,
    val note: String,
    val statut: StatutCommande?,
    val creee: String,
)

data class Grossiste(
    val id: String,
    val nom: String,
    val entreprise: String,
    val telephone: String,
    val wilayaCode: Int,
    val email: String,
    val statut: StatutGrossiste?,
    val motifRefus: String,
)

data class Reglages(
    val ecartDzd: Int,
    val arrondiDzd: Int,
    val margeMinDzd: Int,
    val tauxRefusPct: Int,
    val fraisRetourDzd: Int,
    val livraisonDomicileDzd: Int,
    val livraisonRelaisDzd: Int,
)

/** Lecture des réponses du serveur (org.json, sans réflexion : rien à garder pour R8). */
object Json {
    private fun JSONObject.s(k: String) = optString(k, "").let { if (it == "null") "" else it }
    private fun JSONObject.i(k: String) = optInt(k, 0)

    private fun JSONObject.items(): List<JSONObject> {
        val a: JSONArray = optJSONArray("items") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }
    }

    fun produitsPublics(o: JSONObject): List<ProduitPublic> = o.items().map(::produitPublic)

    fun produitPublic(o: JSONObject) = ProduitPublic(
        id = o.s("id"), titre = o.s("titre"), description = o.s("description"),
        categorie = Categorie.de(o.s("categorie")), video = o.s("video"), affiche = o.s("affiche"),
        stock = o.i("stock"), prixDetailDzd = o.i("prixDetailDzd"),
    )

    fun livraison(o: JSONObject) = Livraison(o.i("domicileDzd"), o.i("relaisDzd"))

    fun commandeConfirmee(o: JSONObject) = CommandeConfirmee(
        code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"),
        prixUnitaireDzd = o.i("prixUnitaireDzd"), livraisonDzd = o.i("livraisonDzd"), totalDzd = o.i("totalDzd"),
    )

    fun suivi(o: JSONObject) = SuiviCommande(
        code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"), totalDzd = o.i("totalDzd"),
        modeLivraison = o.s("modeLivraison"), statut = StatutCommande.de(o.s("statut")), creee = o.s("created"),
    )

    fun utilisateur(o: JSONObject) = Utilisateur(
        id = o.s("id"), email = o.s("email"), nom = o.s("name"), entreprise = o.s("entreprise"), role = o.s("role"),
        statutGrossiste = StatutGrossiste.de(o.s("statutGrossiste")), motifRefus = o.s("motifRefus"),
    )

    fun session(o: JSONObject): Session = Session(o.s("token"), utilisateur(o.optJSONObject("record") ?: JSONObject()))

    fun produitGrossiste(o: JSONObject) = ProduitGrossiste(
        id = o.s("id"), titre = o.s("titre"), description = o.s("description"), categorie = Categorie.de(o.s("categorie")),
        video = o.s("video"), affiche = o.s("affiche"), stock = o.i("stock"), prixGrosDzd = o.i("prixGrosDzd"),
        statut = StatutProduit.de(o.s("statut")), motif = o.s("motif"),
    )

    fun produitsGrossiste(o: JSONObject) = o.items().map(::produitGrossiste)

    fun produitGerant(o: JSONObject): ProduitGerant {
        val m = o.optJSONArray("prixMarche")
        val marche = if (m == null) emptyList() else (0 until m.length()).map { m.optInt(it, 0) }
        return ProduitGerant(
            base = produitGrossiste(o), prixMarche = marche, sourcesMarche = o.s("sourcesMarche"),
            prixDetailDzd = o.i("prixDetailDzd"), margeDzd = o.i("margeDzd"),
            grossisteNom = o.s("grossisteNom"), grossisteTelephone = o.s("grossisteTelephone"),
        )
    }

    fun produitsGerant(o: JSONObject) = o.items().map(::produitGerant)

    fun calcul(o: JSONObject) = CalculPrix(
        ok = o.optBoolean("ok", false), prixDetailDzd = o.i("prixDetailDzd"), margeDzd = o.i("margeDzd"),
        reserveDzd = o.i("reserveDzd"), plusBasDzd = o.i("plusBasDzd"), motif = o.s("motif"),
    )

    fun commandeGrossiste(o: JSONObject) = CommandeGrossiste(
        id = o.s("id"), code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"),
        duAuGrossisteDzd = o.i("duAuGrossisteDzd"), wilayaCode = o.i("wilayaCode"),
        statut = StatutCommande.de(o.s("statut")), creee = o.s("created"),
    )

    fun commandesGrossiste(o: JSONObject) = o.items().map(::commandeGrossiste)

    fun commandeGerant(o: JSONObject) = CommandeGerant(
        id = o.s("id"), code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"),
        prixUnitaireDzd = o.i("prixUnitaireDzd"), livraisonDzd = o.i("livraisonDzd"), totalDzd = o.i("totalDzd"),
        duAuGrossisteDzd = o.i("duAuGrossisteDzd"), nom = o.s("nom"), telephone = o.s("telephone"),
        wilayaCode = o.i("wilayaCode"), commune = o.s("commune"), adresse = o.s("adresse"),
        modeLivraison = o.s("modeLivraison"), note = o.s("note"), statut = StatutCommande.de(o.s("statut")),
        creee = o.s("created"),
    )

    fun commandesGerant(o: JSONObject) = o.items().map(::commandeGerant)

    fun grossiste(o: JSONObject) = Grossiste(
        id = o.s("id"), nom = o.s("nom"), entreprise = o.s("entreprise"), telephone = o.s("telephone"),
        wilayaCode = o.i("wilayaCode"), email = o.s("email"), statut = StatutGrossiste.de(o.s("statutGrossiste")),
        motifRefus = o.s("motifRefus"),
    )

    fun grossistes(o: JSONObject) = o.items().map(::grossiste)

    fun reglages(o: JSONObject) = Reglages(
        ecartDzd = o.i("ecartDzd"), arrondiDzd = o.i("arrondiDzd"), margeMinDzd = o.i("margeMinDzd"),
        tauxRefusPct = o.i("tauxRefusPct"), fraisRetourDzd = o.i("fraisRetourDzd"),
        livraisonDomicileDzd = o.i("livraisonDomicileDzd"), livraisonRelaisDzd = o.i("livraisonRelaisDzd"),
    )

    /**
     * Message d'erreur à montrer : celui du serveur (écrit en français par les hooks SWIPIZY),
     * ou un message clair pour les erreurs de PocketBase lui-même.
     */
    fun messageErreur(statut: Int, corps: String): String {
        val o = try { JSONObject(corps) } catch (_: Exception) { null }
        val data = o?.optJSONObject("data")
        if (data != null) {
            val champs = data.keys().asSequence().toList()
            for (champ in champs) {
                val code = data.optJSONObject(champ)?.optString("code", "") ?: ""
                when {
                    champ == "email" && code == "validation_not_unique" -> return "Cet e-mail a déjà un compte. Connectez-vous."
                    champ == "email" -> return "Adresse e-mail non valable."
                    champ == "password" || champ == "passwordConfirm" -> return "Mot de passe : 8 caractères au moins."
                    champ == "video" -> return "Vidéo refusée : MP4 de 60 Mo au plus."
                    champ == "affiche" -> return "Photo refusée : JPG ou PNG de 5 Mo au plus."
                }
            }
        }
        val message = o?.optString("message", "") ?: ""
        return when {
            statut == 400 && message.contains("authenticate", ignoreCase = true) -> "E-mail ou mot de passe incorrect."
            statut == 401 -> "Connectez-vous à nouveau."
            statut == 403 && message.isNotBlank() && !message.contains("allowed", ignoreCase = true) -> message
            statut == 403 -> "Vous n'avez pas accès à cette partie."
            statut == 404 && message.isNotBlank() && !message.startsWith("The requested") -> message
            statut == 404 -> "Introuvable."
            statut == 429 -> "Trop de demandes, réessayez dans une minute."
            statut >= 500 -> "Le serveur a un souci. Réessayez dans un instant."
            message.isNotBlank() && !message.startsWith("Failed") && !message.contains("Something went wrong") -> message
            else -> "La demande n'a pas abouti."
        }
    }
}
