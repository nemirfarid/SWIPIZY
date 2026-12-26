package dz.swipizy.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dz.swipizy.app.data.CommandeConfirmee
import dz.swipizy.app.data.CommandeGerant
import dz.swipizy.app.data.CommandeGrossiste
import dz.swipizy.app.data.CommandeLocale
import dz.swipizy.app.data.DemandeCommande
import dz.swipizy.app.data.ErreurSwipizy
import dz.swipizy.app.data.FichierLocal
import dz.swipizy.app.data.Grossiste
import dz.swipizy.app.data.Livraison
import dz.swipizy.app.data.ProduitGerant
import dz.swipizy.app.data.ProduitGrossiste
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.data.Reglages
import dz.swipizy.app.data.Stockage
import dz.swipizy.app.data.SuiviCommande
import dz.swipizy.app.data.SwipizyApi
import dz.swipizy.app.data.Utilisateur
import dz.swipizy.core.Categorie
import dz.swipizy.core.ServeurAdresse
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** État de l'appli et appels au serveur. Toutes les erreurs deviennent un message en français. */
class SwipizyViewModel(application: Application) : AndroidViewModel(application) {
    private val stockage = Stockage(application)
    val api = SwipizyApi({ adresseServeur }, { stockage.jeton })

    var adresseServeur by mutableStateOf(stockage.adresseServeur)
        private set
    var utilisateur by mutableStateOf(stockage.utilisateur)
        private set

    /** Message court à montrer en bas de l'écran (erreur ou confirmation). */
    var message by mutableStateOf<String?>(null)
    fun messageVu() { message = null }

    // ---------- Fil des vidéos ----------
    var produits by mutableStateOf<List<ProduitPublic>>(emptyList())
        private set
    var filCharge by mutableStateOf(false)
        private set
    var filEnCours by mutableStateOf(false)
        private set
    var filErreur by mutableStateOf<String?>(null)
        private set
    var categorie by mutableStateOf<Categorie?>(null)
        private set
    var livraison by mutableStateOf<Livraison?>(null)
        private set
    private var chargementFil: Job? = null

    fun choisirCategorie(c: Categorie?) {
        if (c == categorie && filCharge) return
        categorie = c
        chargerFil()
    }

    fun chargerFil() {
        chargementFil?.cancel()
        if (adresseServeur.isBlank()) {
            produits = emptyList(); filCharge = true; filErreur = null
            return
        }
        filEnCours = true
        chargementFil = viewModelScope.launch {
            try {
                produits = api.fil(categorie?.name)
                filErreur = null
                if (livraison == null) livraison = runCatching { api.livraison() }.getOrNull()
            } catch (e: ErreurSwipizy) {
                filErreur = e.message
            } finally {
                filCharge = true
                filEnCours = false
            }
        }
    }

    // ---------- Commande et suivi (cliente, sans compte) ----------
    var commandesLocales by mutableStateOf(stockage.commandes)
        private set
    val suivis = mutableStateMapOf<String, SuiviCommande>()
    var envoiCommande by mutableStateOf(false)
        private set

    val dernierContact: Map<String, String> get() = stockage.dernierContact

    fun commander(d: DemandeCommande, ok: (CommandeConfirmee) -> Unit) {
        if (envoiCommande) return
        envoiCommande = true
        viewModelScope.launch {
            try {
                val c = api.commander(d)
                stockage.dernierContact = mapOf(
                    "nom" to d.nom, "telephone" to d.telephone, "wilaya" to d.wilayaCode.toString(),
                    "commune" to d.commune, "adresse" to d.adresse,
                )
                commandesLocales = listOf(CommandeLocale(c.code, d.telephone, c.titreProduit, c.totalDzd, System.currentTimeMillis())) + commandesLocales
                stockage.commandes = commandesLocales
                ok(c)
            } catch (e: ErreurSwipizy) {
                message = e.message
            } finally {
                envoiCommande = false
            }
        }
    }

    fun actualiserSuivis() {
        if (adresseServeur.isBlank()) return
        viewModelScope.launch {
            for (c in commandesLocales.take(20)) {
                try { suivis[c.code] = api.suivi(c.code, c.telephone) } catch (_: ErreurSwipizy) {}
            }
        }
    }

    fun oublierCommande(code: String) {
        commandesLocales = commandesLocales.filterNot { it.code == code }
        stockage.commandes = commandesLocales
        suivis.remove(code)
    }

    // ---------- Serveur et compte ----------

    /** Renvoie un message d'erreur, ou null quand l'adresse est enregistrée. */
    fun enregistrerServeur(brut: String, fini: (String?) -> Unit) {
        val adresse = ServeurAdresse.normaliser(brut)
        if (adresse == null) {
            fini("Adresse non valable. Exemple : 192.168.1.15:8095")
            return
        }
        val ancienne = adresseServeur
        adresseServeur = adresse
        viewModelScope.launch {
            try {
                api.sante()
                stockage.adresseServeur = adresse
                if (adresse != ancienne) deconnecter()
                chargerFil()
                fini(null)
            } catch (e: ErreurSwipizy) {
                adresseServeur = ancienne
                fini(e.message)
            }
        }
    }

    var compteEnCours by mutableStateOf(false)
        private set

    fun connexion(email: String, motDePasse: String) = compte {
        val s = api.connexion(email, motDePasse)
        stockage.jeton = s.jeton
        majUtilisateur(s.utilisateur)
    }

    fun inscription(email: String, motDePasse: String, nom: String, entreprise: String, telephone: String, wilaya: Int) = compte {
        api.inscription(email, motDePasse, nom, entreprise, telephone, wilaya)
        val s = api.connexion(email, motDePasse)
        stockage.jeton = s.jeton
        majUtilisateur(s.utilisateur)
        message = "Compte créé. Le gérant de SWIPIZY va le valider."
    }

    /** Relit le compte sur le serveur : le gérant a peut-être validé le grossiste entre-temps. */
    fun rafraichirCompte() {
        if (stockage.jeton == null) return
        viewModelScope.launch {
            try {
                val s = api.rafraichir()
                stockage.jeton = s.jeton
                majUtilisateur(s.utilisateur)
            } catch (e: ErreurSwipizy) {
                if (e.statut == 401) deconnecter()
            }
        }
    }

    fun deconnecter() {
        stockage.deconnecter()
        utilisateur = null
        mesProduits = emptyList(); mesCommandes = emptyList()
        produitsGerant = emptyList(); commandesGerant = emptyList(); grossistes = emptyList(); reglages = null
    }

    private fun majUtilisateur(u: Utilisateur) {
        stockage.utilisateur = u
        utilisateur = u
    }

    private fun compte(bloc: suspend () -> Unit) {
        if (compteEnCours) return
        compteEnCours = true
        viewModelScope.launch {
            try { bloc() } catch (e: ErreurSwipizy) { message = e.message } finally { compteEnCours = false }
        }
    }

    // ---------- Grossiste ----------
    var mesProduits by mutableStateOf<List<ProduitGrossiste>>(emptyList())
        private set
    var mesCommandes by mutableStateOf<List<CommandeGrossiste>>(emptyList())
        private set
    var chargementPro by mutableStateOf(false)
        private set
    var envoiProduit by mutableStateOf(false)
        private set

    fun chargerGrossiste() = pro {
        mesProduits = api.mesProduits()
        mesCommandes = api.mesCommandesGrossiste()
    }

    fun deposerProduit(
        titre: String, description: String, categorie: Categorie, prixGros: Int, stock: Int,
        video: FichierLocal, affiche: FichierLocal?, ok: () -> Unit,
    ) {
        val u = utilisateur ?: return
        if (envoiProduit) return
        envoiProduit = true
        viewModelScope.launch {
            try {
                api.deposerProduit(u.id, titre, description, categorie.name, prixGros, stock, video, affiche)
                message = "Produit envoyé. Il sera en vente après vérification des prix."
                mesProduits = api.mesProduits()
                ok()
            } catch (e: ErreurSwipizy) {
                message = e.message
            } finally {
                envoiProduit = false
            }
        }
    }

    fun modifierProduit(id: String, stock: Int? = null, prixGros: Int? = null, statut: String? = null) = pro {
        api.modifierProduit(id, stock, prixGros, statut)
        mesProduits = api.mesProduits()
        message = "Produit mis à jour."
    }

    fun colisRemis(id: String) = pro {
        api.colisRemis(id)
        mesCommandes = api.mesCommandesGrossiste()
        message = "Colis noté comme remis au livreur."
    }

    // ---------- Gérant ----------
    var produitsGerant by mutableStateOf<List<ProduitGerant>>(emptyList())
        private set
    var commandesGerant by mutableStateOf<List<CommandeGerant>>(emptyList())
        private set
    var grossistes by mutableStateOf<List<Grossiste>>(emptyList())
        private set
    var reglages by mutableStateOf<Reglages?>(null)
        private set
    var filtreProduitsGerant by mutableStateOf<String?>("A_PRIXER")
        private set
    var filtreCommandesGerant by mutableStateOf<String?>(null)
        private set

    fun chargerProduitsGerant(statut: String? = filtreProduitsGerant) = pro {
        filtreProduitsGerant = statut
        produitsGerant = api.produitsGerant(statut)
    }

    fun prixer(id: String, prix: List<Int>, sources: String, fini: () -> Unit) = pro {
        val (calcul, _) = api.prixer(id, prix, sources)
        message = if (calcul.ok) "Publié à ${dz.swipizy.core.Dinars.format(calcul.prixDetailDzd)} (marge ${dz.swipizy.core.Dinars.format(calcul.margeDzd)})."
        else "Pas publié : ${calcul.motif}"
        produitsGerant = api.produitsGerant(filtreProduitsGerant)
        fini()
    }

    fun refuser(id: String, motif: String, fini: () -> Unit) = pro {
        api.refuserProduit(id, motif)
        produitsGerant = api.produitsGerant(filtreProduitsGerant)
        message = "Produit refusé, le grossiste voit le motif."
        fini()
    }

    fun chargerCommandesGerant(statut: String? = filtreCommandesGerant) = pro {
        filtreCommandesGerant = statut
        commandesGerant = api.commandesGerant(statut)
    }

    fun changerStatut(id: String, statut: String) = pro {
        api.changerStatut(id, statut)
        commandesGerant = api.commandesGerant(filtreCommandesGerant)
    }

    fun chargerGrossistes() = pro { grossistes = api.grossistes() }

    fun decision(id: String, accepter: Boolean, motif: String = "") = pro {
        api.decisionGrossiste(id, accepter, motif)
        grossistes = api.grossistes()
        message = if (accepter) "Grossiste validé." else "Demande refusée."
    }

    fun chargerReglages() = pro { reglages = api.reglages() }

    fun sauverReglages(r: Reglages) = pro {
        reglages = api.sauverReglages(r)
        livraison = Livraison(r.livraisonDomicileDzd, r.livraisonRelaisDzd)
        message = "Réglages enregistrés."
    }

    private fun pro(bloc: suspend () -> Unit) {
        chargementPro = true
        viewModelScope.launch {
            try { bloc() } catch (e: ErreurSwipizy) {
                message = e.message
                if (e.statut == 401) deconnecter()
            } finally { chargementPro = false }
        }
    }

    init {
        chargerFil()
        rafraichirCompte()
    }
}
