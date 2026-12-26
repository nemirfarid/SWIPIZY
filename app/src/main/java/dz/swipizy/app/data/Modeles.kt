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
    val titreAr: String = "",
    val descriptionAr: String = "",
    val grossiste: String = "",
    val vendeurNom: String = "",
    val vendeurVerifie: Boolean = false,
    val noteX10: Int = 0,
    val nbAvis: Int = 0,
) {
    /** Titre et description en arabe quand le gérant les a écrits, sinon en français. */
    fun titreEn(arabe: Boolean): String = if (arabe && titreAr.isNotBlank()) titreAr else titre
    fun descriptionEn(arabe: Boolean): String = if (arabe && descriptionAr.isNotBlank()) descriptionAr else description
}

/** Avis publié d'une cliente (prénom seulement). */
data class Avis(val id: String, val prenom: String, val note: Int, val texte: String, val photo: String, val creee: String)

data class AvisProduit(val noteX10: Int, val nbAvis: Int, val items: List<Avis>)

/** Vitrine publique d'un grossiste : jamais de téléphone ni d'adresse. */
data class Vitrine(
    val id: String,
    val nom: String,
    val verifie: Boolean,
    val wilayaCode: Int,
    val depuis: String,
    val noteX10: Int,
    val nbAvis: Int,
    val ventes: Int,
    val produits: List<ProduitPublic>,
)

data class StatsProduit(
    val vues: Int, val partages: Int, val favoris: Int, val commandes: Int, val livrees: Int, val retournees: Int,
    val noteX10: Int, val nbAvis: Int,
)

data class Historique(val livrees: Int, val retournees: Int, val annulees: Int)

data class AvisGerant(val avis: Avis, val statut: String, val produitId: String, val titreProduit: String)

data class ReclamationGerant(
    val id: String, val motif: String, val texte: String, val photo: String, val statut: String, val reponse: String,
    val creee: String, val commande: CommandeGerant?,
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
    val peutDonnerAvis: Boolean = false,
    val peutReclamer: Boolean = false,
    val delaiReclamationJours: Int = 3,
    val reclamationStatut: String = "",
    val reclamationReponse: String = "",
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
    val titreAr: String = "",
    val descriptionAr: String = "",
    val stats: StatsProduit? = null,
)

data class ProduitGerant(
    val base: ProduitGrossiste,
    val prixMarche: List<Int>,
    val sourcesMarche: String,
    val prixDetailDzd: Int,
    val margeDzd: Int,
    val grossisteNom: String,
    val grossisteTelephone: String,
    val motsCles: String = "",
    val vendeurVerifie: Boolean = false,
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
    val tentativesAppel: Int = 0,
    val dernierAppel: String = "",
    val historique: Historique = Historique(0, 0, 0),
    val aRisque: Boolean = false,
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
    val verifie: Boolean = false,
)

data class Reglages(
    val ecartDzd: Int,
    val arrondiDzd: Int,
    val margeMinDzd: Int,
    val tauxRefusPct: Int,
    val fraisRetourDzd: Int,
    val livraisonDomicileDzd: Int,
    val livraisonRelaisDzd: Int,
    val delaiReclamationJours: Int = 3,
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
        titreAr = o.s("titreAr"), descriptionAr = o.s("descriptionAr"), grossiste = o.s("grossiste"),
        vendeurNom = o.s("vendeurNom"), vendeurVerifie = o.optBoolean("vendeurVerifie", false),
        noteX10 = o.i("noteX10"), nbAvis = o.i("nbAvis"),
    )

    /** Produit gardé sur le téléphone (favoris) : mêmes clés que le serveur. */
    fun versJson(p: ProduitPublic): JSONObject = JSONObject()
        .put("id", p.id).put("titre", p.titre).put("description", p.description).put("categorie", p.categorie?.name ?: "")
        .put("video", p.video).put("affiche", p.affiche).put("stock", p.stock).put("prixDetailDzd", p.prixDetailDzd)
        .put("titreAr", p.titreAr).put("descriptionAr", p.descriptionAr).put("grossiste", p.grossiste)
        .put("vendeurNom", p.vendeurNom).put("vendeurVerifie", p.vendeurVerifie).put("noteX10", p.noteX10).put("nbAvis", p.nbAvis)

    fun avis(o: JSONObject) = Avis(
        id = o.s("id"), prenom = o.s("prenom"), note = o.i("note"), texte = o.s("texte"), photo = o.s("photo"), creee = o.s("created"),
    )

    fun avisProduit(o: JSONObject) = AvisProduit(o.i("noteX10"), o.i("nbAvis"), o.items().map(::avis))

    fun vitrine(o: JSONObject): Vitrine {
        val a = o.optJSONArray("produits")
        val produits = if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map(::produitPublic)
        return Vitrine(
            id = o.s("id"), nom = o.s("nom"), verifie = o.optBoolean("verifie", false), wilayaCode = o.i("wilayaCode"),
            depuis = o.s("depuis"), noteX10 = o.i("noteX10"), nbAvis = o.i("nbAvis"), ventes = o.i("ventes"), produits = produits,
        )
    }

    fun stats(o: JSONObject?): StatsProduit? = o?.let {
        StatsProduit(it.i("vues"), it.i("partages"), it.i("favoris"), it.i("commandes"), it.i("livrees"), it.i("retournees"), it.i("noteX10"), it.i("nbAvis"))
    }

    fun avisGerant(o: JSONObject) = AvisGerant(avis(o), o.s("statut"), o.s("produit"), o.s("titreProduit"))
    fun avisGerants(o: JSONObject) = o.items().map(::avisGerant)

    fun reclamation(o: JSONObject) = ReclamationGerant(
        id = o.s("id"), motif = o.s("motif"), texte = o.s("texte"), photo = o.s("photo"), statut = o.s("statut"),
        reponse = o.s("reponse"), creee = o.s("created"), commande = o.optJSONObject("commande")?.let(::commandeGerant),
    )
    fun reclamations(o: JSONObject) = o.items().map(::reclamation)

    fun livraison(o: JSONObject) = Livraison(o.i("domicileDzd"), o.i("relaisDzd"))

    fun commandeConfirmee(o: JSONObject) = CommandeConfirmee(
        code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"),
        prixUnitaireDzd = o.i("prixUnitaireDzd"), livraisonDzd = o.i("livraisonDzd"), totalDzd = o.i("totalDzd"),
    )

    fun suivi(o: JSONObject): SuiviCommande {
        val r = o.optJSONObject("reclamation")
        return SuiviCommande(
            code = o.s("code"), titreProduit = o.s("titreProduit"), quantite = o.i("quantite"), totalDzd = o.i("totalDzd"),
            modeLivraison = o.s("modeLivraison"), statut = StatutCommande.de(o.s("statut")), creee = o.s("created"),
            peutDonnerAvis = o.optBoolean("peutDonnerAvis", false), peutReclamer = o.optBoolean("peutReclamer", false),
            delaiReclamationJours = o.optInt("delaiReclamationJours", 3),
            reclamationStatut = r?.s("statut") ?: "", reclamationReponse = r?.s("reponse") ?: "",
        )
    }

    fun utilisateur(o: JSONObject) = Utilisateur(
        id = o.s("id"), email = o.s("email"), nom = o.s("name"), entreprise = o.s("entreprise"), role = o.s("role"),
        statutGrossiste = StatutGrossiste.de(o.s("statutGrossiste")), motifRefus = o.s("motifRefus"),
    )

    fun session(o: JSONObject): Session = Session(o.s("token"), utilisateur(o.optJSONObject("record") ?: JSONObject()))

    fun produitGrossiste(o: JSONObject) = ProduitGrossiste(
        id = o.s("id"), titre = o.s("titre"), description = o.s("description"), categorie = Categorie.de(o.s("categorie")),
        video = o.s("video"), affiche = o.s("affiche"), stock = o.i("stock"), prixGrosDzd = o.i("prixGrosDzd"),
        statut = StatutProduit.de(o.s("statut")), motif = o.s("motif"),
        titreAr = o.s("titreAr"), descriptionAr = o.s("descriptionAr"), stats = stats(o.optJSONObject("stats")),
    )

    fun produitsGrossiste(o: JSONObject) = o.items().map(::produitGrossiste)

    fun produitGerant(o: JSONObject): ProduitGerant {
        val m = o.optJSONArray("prixMarche")
        val marche = if (m == null) emptyList() else (0 until m.length()).map { m.optInt(it, 0) }
        return ProduitGerant(
            base = produitGrossiste(o), prixMarche = marche, sourcesMarche = o.s("sourcesMarche"),
            prixDetailDzd = o.i("prixDetailDzd"), margeDzd = o.i("margeDzd"),
            grossisteNom = o.s("grossisteNom"), grossisteTelephone = o.s("grossisteTelephone"),
            motsCles = o.s("motsCles"), vendeurVerifie = o.optBoolean("vendeurVerifie", false),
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
        creee = o.s("created"), tentativesAppel = o.i("tentativesAppel"), dernierAppel = o.s("dernierAppel"),
        historique = o.optJSONObject("historique").let { h ->
            if (h == null) Historique(0, 0, 0) else Historique(h.optInt("livrees"), h.optInt("retournees"), h.optInt("annulees"))
        },
        aRisque = o.optBoolean("aRisque", false),
    )

    fun commandesGerant(o: JSONObject) = o.items().map(::commandeGerant)

    fun grossiste(o: JSONObject) = Grossiste(
        id = o.s("id"), nom = o.s("nom"), entreprise = o.s("entreprise"), telephone = o.s("telephone"),
        wilayaCode = o.i("wilayaCode"), email = o.s("email"), statut = StatutGrossiste.de(o.s("statutGrossiste")),
        motifRefus = o.s("motifRefus"), verifie = o.optBoolean("verifie", false),
    )

    fun grossistes(o: JSONObject) = o.items().map(::grossiste)

    fun reglages(o: JSONObject) = Reglages(
        ecartDzd = o.i("ecartDzd"), arrondiDzd = o.i("arrondiDzd"), margeMinDzd = o.i("margeMinDzd"),
        tauxRefusPct = o.i("tauxRefusPct"), fraisRetourDzd = o.i("fraisRetourDzd"),
        livraisonDomicileDzd = o.i("livraisonDomicileDzd"), livraisonRelaisDzd = o.i("livraisonRelaisDzd"),
        delaiReclamationJours = o.optInt("delaiReclamationJours", 3),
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
