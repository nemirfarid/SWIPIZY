package dz.swipizy.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Erreur à montrer telle quelle à la personne (déjà en français). */
class ErreurSwipizy(message: String, val statut: Int = 0) : IOException(message)

/** Fichier choisi sur le téléphone (vidéo ou photo), envoyé sans être chargé en mémoire. */
class FichierLocal(val nom: String, val type: String, val taille: Long, val ouvrir: () -> java.io.InputStream) {
    companion object {
        fun depuis(resolver: ContentResolver, uri: Uri, nomParDefaut: String, typeParDefaut: String): FichierLocal {
            var nom = nomParDefaut
            var taille = -1L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val iNom = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val iTaille = c.getColumnIndex(OpenableColumns.SIZE)
                    if (iNom >= 0 && !c.isNull(iNom)) nom = c.getString(iNom)
                    if (iTaille >= 0 && !c.isNull(iTaille)) taille = c.getLong(iTaille)
                }
            }
            val type = resolver.getType(uri) ?: typeParDefaut
            return FichierLocal(nom, type, taille) {
                resolver.openInputStream(uri) ?: throw ErreurSwipizy("Impossible de lire ce fichier.")
            }
        }
    }
}

/**
 * Appels au serveur SWIPIZY (PocketBase). [adresse] et [jeton] sont relus à chaque appel :
 * changer de serveur ou se connecter prend effet tout de suite.
 */
class SwipizyApi(
    private val adresse: () -> String,
    private val jeton: () -> String?,
    private val client: OkHttpClient = clientParDefaut(),
) {
    companion object {
        private val JSON_TYPE: MediaType = "application/json; charset=utf-8".toMediaType()
        const val FILTRE_FIL = "statut = 'PUBLIE' && stock > 0"
        const val CHAMPS_FIL = "id,titre,description,titreAr,descriptionAr,categorie,video,affiche,stock,prixDetailDzd," +
            "grossiste,vendeurNom,vendeurVerifie,noteX10,nbAvis"

        fun clientParDefaut(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.MINUTES)
            .build()
    }

    private fun base(): HttpUrl {
        val a = adresse()
        if (a.isBlank()) throw ErreurSwipizy("Aucun serveur choisi. Onglet Pro, bouton Serveur.")
        return a.toHttpUrlOrNull() ?: throw ErreurSwipizy("Adresse du serveur non valable.")
    }

    private fun url(chemin: String, parametres: Map<String, String> = emptyMap()): HttpUrl {
        val b = base().newBuilder()
        chemin.trim('/').split('/').forEach { b.addPathSegment(it) }
        parametres.forEach { (k, v) -> b.addQueryParameter(k, v) }
        return b.build()
    }

    /** Adresse d'une vidéo ou d'une photo d'un produit, lue directement par le lecteur. */
    fun fichier(produitId: String, nom: String, miniature: String? = null): String {
        if (nom.isBlank() || adresse().isBlank()) return ""
        val p = if (miniature != null) mapOf("thumb" to miniature) else emptyMap()
        return url("api/files/produits/$produitId/$nom", p).toString()
    }

    private suspend fun appel(requete: Request.Builder, authentifie: Boolean = false): JSONObject = withContext(Dispatchers.IO) {
        if (authentifie) jeton()?.let { requete.header("Authorization", it) }
        val reponse = try {
            client.newCall(requete.build()).execute()
        } catch (e: IOException) {
            throw ErreurSwipizy("Serveur injoignable. Vérifiez le Wi-Fi et l'adresse du serveur.")
        }
        reponse.use { r ->
            val corps = r.body?.string() ?: ""
            if (!r.isSuccessful) throw ErreurSwipizy(Json.messageErreur(r.code, corps), r.code)
            if (corps.isBlank()) JSONObject() else try { JSONObject(corps) } catch (_: Exception) { throw ErreurSwipizy("Réponse du serveur illisible.") }
        }
    }

    private suspend fun get(chemin: String, parametres: Map<String, String> = emptyMap(), authentifie: Boolean = false) =
        appel(Request.Builder().url(url(chemin, parametres)).get(), authentifie)

    private suspend fun post(chemin: String, corps: JSONObject, authentifie: Boolean = false) =
        appel(Request.Builder().url(url(chemin)).post(corps.toString().toRequestBody(JSON_TYPE)), authentifie)

    private suspend fun patch(chemin: String, corps: RequestBody, authentifie: Boolean = true) =
        appel(Request.Builder().url(url(chemin)).patch(corps), authentifie)

    // ---------- Clientes ----------

    suspend fun sante(): Boolean = get("api/swipizy/sante").optString("etat") == "ok"

    suspend fun fil(categorie: String? = null, page: Int = 1): List<ProduitPublic> {
        val filtre = if (categorie == null) FILTRE_FIL else "$FILTRE_FIL && categorie = '$categorie'"
        val o = get(
            "api/collections/produits/records",
            mapOf(
                "filter" to filtre,
                "sort" to "-publieLe",
                "perPage" to "40",
                "page" to page.toString(),
                "skipTotal" to "1",
                "fields" to CHAMPS_FIL,
            ),
        )
        return Json.produitsPublics(o)
    }

    suspend fun livraison(): Livraison = Json.livraison(get("api/swipizy/livraison"))

    /** Un produit publié (lien partagé, favori à rafraîchir). */
    suspend fun produit(id: String): ProduitPublic = Json.produitPublic(get("api/swipizy/produit", mapOf("id" to id)))

    suspend fun recherche(q: String, categorie: String?, prixMax: Int?, tri: String? = null): List<ProduitPublic> {
        val p = mutableMapOf("q" to q.trim())
        categorie?.let { p["categorie"] = it }
        prixMax?.let { p["prixMax"] = it.toString() }
        tri?.let { p["tri"] = it }
        return Json.produitsPublics(get("api/swipizy/recherche", p))
    }

    suspend fun vitrine(grossisteId: String): Vitrine = Json.vitrine(get("api/swipizy/vitrine", mapOf("id" to grossisteId)))

    suspend fun avis(produitId: String): AvisProduit = Json.avisProduit(get("api/swipizy/avis", mapOf("produit" to produitId)))

    /** Photo d'un avis publié. */
    fun photoAvis(avisId: String, nom: String): String {
        if (nom.isBlank() || adresse().isBlank()) return ""
        return url("api/files/avis/$avisId/$nom", mapOf("thumb" to "400x0")).toString()
    }

    /** Adresse de la page web d'un produit, pour le partager (WhatsApp, Facebook…). */
    fun lienPartage(produitId: String): String = if (adresse().isBlank()) "" else url("p/$produitId").toString()

    /** Avis d'une cliente sur une commande livrée (code et téléphone de la commande). */
    suspend fun donnerAvis(code: String, telephone: String, note: Int, texte: String, photo: FichierLocal?): String {
        val corps = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("code", code).addFormDataPart("telephone", telephone)
            .addFormDataPart("note", note.toString()).addFormDataPart("texte", texte.trim())
        if (photo != null) corps.addFormDataPart("photo", nomPropre(photo.nom, "photo.jpg"), flux(photo))
        return appel(Request.Builder().url(url("api/swipizy/avis")).post(corps.build())).optString("message")
    }

    /** Garantie SWIPIZY : signaler un problème après la livraison. */
    suspend fun reclamer(code: String, telephone: String, motif: String, texte: String, photo: FichierLocal?): String {
        val corps = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("code", code).addFormDataPart("telephone", telephone)
            .addFormDataPart("motif", motif).addFormDataPart("texte", texte.trim())
        if (photo != null) corps.addFormDataPart("photo", nomPropre(photo.nom, "photo.jpg"), flux(photo))
        return appel(Request.Builder().url(url("api/swipizy/reclamation")).post(corps.build())).optString("message")
    }

    /** Compteur anonyme : "vue", "partage" ou "favori" (retire = favori enlevé). */
    suspend fun stat(produitId: String, type: String, retire: Boolean = false) {
        post("api/swipizy/stat", JSONObject().put("produit", produitId).put("type", type).put("retire", retire))
    }

    suspend fun commander(d: DemandeCommande): CommandeConfirmee {
        val corps = JSONObject()
            .put("produit", d.produitId).put("quantite", d.quantite).put("nom", d.nom).put("telephone", d.telephone)
            .put("wilayaCode", d.wilayaCode).put("commune", d.commune).put("adresse", d.adresse)
            .put("modeLivraison", d.modeLivraison).put("note", d.note)
        return Json.commandeConfirmee(post("api/swipizy/commander", corps))
    }

    suspend fun suivi(code: String, telephone: String): SuiviCommande =
        Json.suivi(get("api/swipizy/suivi", mapOf("code" to code, "telephone" to telephone)))

    // ---------- Comptes ----------

    suspend fun connexion(email: String, motDePasse: String): Session = Json.session(
        post("api/collections/users/auth-with-password", JSONObject().put("identity", email.trim()).put("password", motDePasse)),
    )

    suspend fun rafraichir(): Session = Json.session(post("api/collections/users/auth-refresh", JSONObject(), authentifie = true))

    suspend fun inscription(email: String, motDePasse: String, nom: String, entreprise: String, telephone: String, wilayaCode: Int) {
        post(
            "api/collections/users/records",
            JSONObject().put("email", email.trim()).put("password", motDePasse).put("passwordConfirm", motDePasse)
                .put("name", nom.trim()).put("entreprise", entreprise.trim()).put("telephone", telephone)
                .put("wilayaCode", wilayaCode),
        )
    }

    // ---------- Grossiste ----------

    suspend fun mesProduits(): List<ProduitGrossiste> = Json.produitsGrossiste(get("api/swipizy/grossiste/produits", authentifie = true))

    suspend fun mesCommandesGrossiste(): List<CommandeGrossiste> = Json.commandesGrossiste(get("api/swipizy/grossiste/commandes", authentifie = true))

    suspend fun colisRemis(id: String): CommandeGrossiste =
        Json.commandeGrossiste(post("api/swipizy/grossiste/colis-remis", JSONObject().put("id", id), authentifie = true))

    /** Dépôt d'un produit avec sa vidéo. Le prix de gros part sous le nom « prixGros » (voir swipizy.js). */
    suspend fun deposerProduit(
        grossisteId: String, titre: String, description: String, categorie: String,
        prixGrosDzd: Int, stock: Int, video: FichierLocal, affiche: FichierLocal?,
    ): ProduitGrossiste {
        val corps = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("grossiste", grossisteId)
            .addFormDataPart("titre", titre.trim())
            .addFormDataPart("description", description.trim())
            .addFormDataPart("categorie", categorie)
            .addFormDataPart("prixGros", prixGrosDzd.toString())
            .addFormDataPart("stock", stock.toString())
            .addFormDataPart("video", nomPropre(video.nom, "video.mp4"), flux(video))
        if (affiche != null) corps.addFormDataPart("affiche", nomPropre(affiche.nom, "affiche.jpg"), flux(affiche))
        val o = appel(Request.Builder().url(url("api/collections/produits/records")).post(corps.build()), authentifie = true)
        return Json.produitGrossiste(o)
    }

    /** Changement par le grossiste : stock, prix de gros, ou retrait / remise en vente. */
    suspend fun modifierProduit(id: String, stock: Int? = null, prixGrosDzd: Int? = null, statut: String? = null) {
        val o = JSONObject()
        stock?.let { o.put("stock", it) }
        prixGrosDzd?.let { o.put("prixGros", it) }
        statut?.let { o.put("statut", it) }
        patch("api/collections/produits/records/$id", o.toString().toRequestBody(JSON_TYPE))
    }

    // ---------- Gérant ----------

    suspend fun produitsGerant(statut: String?): List<ProduitGerant> = Json.produitsGerant(
        get("api/swipizy/gerant/produits", if (statut != null) mapOf("statut" to statut) else emptyMap(), authentifie = true),
    )

    suspend fun prixer(
        id: String, prixMarche: List<Int>, sources: String,
        titreAr: String = "", descriptionAr: String = "", motsCles: String = "",
    ): Pair<CalculPrix, ProduitGerant> {
        val o = post(
            "api/swipizy/gerant/prixer",
            JSONObject().put("id", id).put("prixMarche", JSONArray(prixMarche)).put("sources", sources.trim())
                .put("titreAr", titreAr.trim()).put("descriptionAr", descriptionAr.trim()).put("motsCles", motsCles.trim()),
            authentifie = true,
        )
        return Json.calcul(o.optJSONObject("calcul") ?: JSONObject()) to Json.produitGerant(o.optJSONObject("produit") ?: JSONObject())
    }

    suspend fun refuserProduit(id: String, motif: String) {
        post("api/swipizy/gerant/refuser", JSONObject().put("id", id).put("motif", motif.trim()), authentifie = true)
    }

    suspend fun commandesGerant(statut: String?): List<CommandeGerant> = Json.commandesGerant(
        get("api/swipizy/gerant/commandes", if (statut != null) mapOf("statut" to statut) else emptyMap(), authentifie = true),
    )

    suspend fun changerStatut(id: String, statut: String): CommandeGerant = Json.commandeGerant(
        post("api/swipizy/gerant/commande-statut", JSONObject().put("id", id).put("statut", statut), authentifie = true),
    )

    suspend fun grossistes(): List<Grossiste> = Json.grossistes(get("api/swipizy/gerant/grossistes", authentifie = true))

    suspend fun decisionGrossiste(id: String, accepter: Boolean, motif: String = "") {
        post("api/swipizy/gerant/grossiste-decision", JSONObject().put("id", id).put("accepter", accepter).put("motif", motif.trim()), authentifie = true)
    }

    suspend fun noterAppel(id: String): CommandeGerant =
        Json.commandeGerant(post("api/swipizy/gerant/appel", JSONObject().put("id", id), authentifie = true))

    suspend fun verifierGrossiste(id: String, verifie: Boolean) {
        post("api/swipizy/gerant/grossiste-verifier", JSONObject().put("id", id).put("verifie", verifie), authentifie = true)
    }

    suspend fun avisGerant(statut: String): List<AvisGerant> =
        Json.avisGerants(get("api/swipizy/gerant/avis", mapOf("statut" to statut), authentifie = true))

    suspend fun decisionAvis(id: String, publier: Boolean) {
        post("api/swipizy/gerant/avis-decision", JSONObject().put("id", id).put("publier", publier), authentifie = true)
    }

    suspend fun reclamationsGerant(statut: String?): List<ReclamationGerant> = Json.reclamations(
        get("api/swipizy/gerant/reclamations", if (statut != null) mapOf("statut" to statut) else emptyMap(), authentifie = true),
    )

    suspend fun decisionReclamation(id: String, accepter: Boolean, reponse: String) {
        post(
            "api/swipizy/gerant/reclamation-decision",
            JSONObject().put("id", id).put("accepter", accepter).put("reponse", reponse.trim()),
            authentifie = true,
        )
    }

    /** Photo protégée d'une réclamation : jeton de fichier valable quelques minutes (gérant). */
    suspend fun photoReclamation(id: String, nom: String): String {
        if (nom.isBlank()) return ""
        val jetonFichier = post("api/files/token", JSONObject(), authentifie = true).optString("token")
        return url("api/files/reclamations/$id/$nom", mapOf("token" to jetonFichier)).toString()
    }

    suspend fun reglages(): Reglages = Json.reglages(get("api/swipizy/gerant/reglages", authentifie = true))

    suspend fun sauverReglages(r: Reglages): Reglages = Json.reglages(
        post(
            "api/swipizy/gerant/reglages",
            JSONObject().put("ecartDzd", r.ecartDzd).put("arrondiDzd", r.arrondiDzd).put("margeMinDzd", r.margeMinDzd)
                .put("tauxRefusPct", r.tauxRefusPct).put("fraisRetourDzd", r.fraisRetourDzd)
                .put("livraisonDomicileDzd", r.livraisonDomicileDzd).put("livraisonRelaisDzd", r.livraisonRelaisDzd)
                .put("delaiReclamationJours", r.delaiReclamationJours),
            authentifie = true,
        ),
    )

    private fun nomPropre(nom: String, defaut: String): String {
        val n = nom.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80)
        return if (n.isBlank() || !n.contains('.')) defaut else n
    }

    private fun flux(f: FichierLocal): RequestBody = object : RequestBody() {
        override fun contentType(): MediaType? = f.type.toMediaTypeOrNull()
        override fun contentLength(): Long = f.taille
        override fun writeTo(sink: BufferedSink) {
            f.ouvrir().source().use { sink.writeAll(it) }
        }
    }
}
