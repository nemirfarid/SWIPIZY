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
import dz.swipizy.app.data.AvisGerant
import dz.swipizy.app.data.AvisProduit
import dz.swipizy.app.data.ReclamationGerant
import dz.swipizy.app.data.Vitrine
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.alertes.Alertes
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

    // ---------- Langue, économie de données ----------
    /** null tant que la cliente n'a pas choisi sa langue (écran de choix au premier lancement). */
    var langue by mutableStateOf(Langue.de(stockage.langue))
        private set

    fun choisirLangue(l: Langue) {
        stockage.langue = l.code
        langue = l
    }

    var economieDonnees by mutableStateOf(stockage.economieDonnees)
        private set

    fun changerEconomie(v: String) {
        stockage.economieDonnees = v
        economieDonnees = v
    }

    /** Vrai quand la vidéo ne doit pas démarrer toute seule (économie de données active). */
    fun pasDeLectureAuto(): Boolean = when (economieDonnees) {
        "OUI" -> true
        "NON" -> false
        else -> Alertes.reseauFacture(getApplication<Application>())
    }

    // ---------- Favoris et grossistes suivis (sur le téléphone, sans compte) ----------
    var favoris by mutableStateOf(stockage.favoris)
        private set
    var vendeursSuivis by mutableStateOf(stockage.suivis)
        private set

    fun estFavori(id: String) = favoris.any { it.id == id }

    /** Renvoie vrai si le produit vient d'être ajouté (pour demander l'autorisation des alertes). */
    fun basculerFavori(p: ProduitPublic): Boolean {
        val ajoute = !estFavori(p.id)
        favoris = if (ajoute) listOf(p) + favoris else favoris.filterNot { it.id == p.id }
        stockage.favoris = favoris
        statistique(p.id, "favori", retire = !ajoute)
        return ajoute
    }

    fun estSuivi(grossisteId: String) = grossisteId in vendeursSuivis

    fun basculerSuivi(grossisteId: String) {
        if (grossisteId.isBlank()) return
        vendeursSuivis = if (grossisteId in vendeursSuivis) vendeursSuivis - grossisteId else vendeursSuivis + grossisteId
        stockage.suivis = vendeursSuivis
        message = if (grossisteId in vendeursSuivis) "Vous suivez ce vendeur : ses nouveautés passent en premier." else "Vous ne suivez plus ce vendeur."
    }

    /** Rafraîchit prix et stock des favoris (le serveur a pu changer le prix). */
    fun rafraichirFavoris() {
        if (adresseServeur.isBlank() || favoris.isEmpty()) return
        viewModelScope.launch {
            val frais = favoris.map { f -> runCatching { api.produit(f.id) }.getOrElse { f.copy(stock = 0) } }
            favoris = frais
            stockage.favoris = frais
        }
    }

    /** Vrai la première fois seulement : l'autorisation des notifications n'est demandée qu'une fois. */
    fun premiereDemandeAlertes(): Boolean {
        if (stockage.alertesDemandees) return false
        stockage.alertesDemandees = true
        return true
    }

    // ---------- Statistiques anonymes, partage ----------
    private val vuesEnvoyees = mutableSetOf<String>()

    fun vue(produitId: String) {
        if (vuesEnvoyees.add(produitId)) statistique(produitId, "vue")
    }

    fun partage(produitId: String) = statistique(produitId, "partage")

    private fun statistique(produitId: String, type: String, retire: Boolean = false) {
        if (adresseServeur.isBlank()) return
        viewModelScope.launch { runCatching { api.stat(produitId, type, retire) } }
    }

    // ---------- Recherche ----------
    var resultats by mutableStateOf<List<ProduitPublic>>(emptyList())
        private set
    var rechercheEnCours by mutableStateOf(false)
        private set
    var rechercheFaite by mutableStateOf(false)
        private set
    private var rechercheJob: Job? = null

    fun rechercher(q: String, categorie: Categorie?, prixMax: Int?, tri: String?) {
        rechercheJob?.cancel()
        if (adresseServeur.isBlank()) return
        rechercheEnCours = true
        rechercheJob = viewModelScope.launch {
            try {
                resultats = api.recherche(q, categorie?.name, prixMax, tri)
                rechercheFaite = true
            } catch (e: ErreurSwipizy) {
                message = e.message
            } finally {
                rechercheEnCours = false
            }
        }
    }

    // ---------- Vitrine d'un grossiste ----------
    var vitrine by mutableStateOf<Vitrine?>(null)
        private set
    var vitrineEnCours by mutableStateOf(false)
        private set

    fun ouvrirVitrine(grossisteId: String) {
        if (grossisteId.isBlank() || adresseServeur.isBlank()) return
        vitrineEnCours = true
        viewModelScope.launch {
            try { vitrine = api.vitrine(grossisteId) } catch (e: ErreurSwipizy) { message = e.message } finally { vitrineEnCours = false }
        }
    }

    fun fermerVitrine() { vitrine = null }

    // ---------- Avis ----------
    val avisParProduit = mutableStateMapOf<String, AvisProduit>()

    fun chargerAvis(produitId: String) {
        if (adresseServeur.isBlank()) return
        viewModelScope.launch { runCatching { api.avis(produitId) }.onSuccess { avisParProduit[produitId] = it } }
    }

    var envoiAvis by mutableStateOf(false)
        private set

    fun donnerAvis(c: CommandeLocale, note: Int, texte: String, photo: FichierLocal?, ok: () -> Unit) = envoiClient {
        message = api.donnerAvis(c.code, c.telephone, note, texte, photo)
        runCatching { suivis[c.code] = api.suivi(c.code, c.telephone) }
        ok()
    }

    fun reclamer(c: CommandeLocale, motif: String, texte: String, photo: FichierLocal?, ok: () -> Unit) = envoiClient {
        message = api.reclamer(c.code, c.telephone, motif, texte, photo)
        runCatching { suivis[c.code] = api.suivi(c.code, c.telephone) }
        ok()
    }

    private fun envoiClient(bloc: suspend () -> Unit) {
        if (envoiAvis) return
        envoiAvis = true
        viewModelScope.launch {
            try { bloc() } catch (e: ErreurSwipizy) { message = e.message } finally { envoiAvis = false }
        }
    }

    // ---------- Lien partagé (swipizy://produit/ID) ----------
    var produitOuvert by mutableStateOf<ProduitPublic?>(null)

    fun ouvrirProduitPartage(id: String) {
        if (adresseServeur.isBlank()) {
            message = "Choisissez d'abord le serveur SWIPIZY (onglet Pro)."
            return
        }
        viewModelScope.launch {
            try { produitOuvert = api.produit(id) } catch (e: ErreurSwipizy) { message = e.message }
        }
    }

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
                val liste = api.fil(categorie?.name)
                // « Pour toi » : les nouveautés des vendeurs suivis passent en premier.
                produits = if (categorie == null && vendeursSuivis.isNotEmpty()) liste.sortedBy { if (it.grossiste in vendeursSuivis) 0 else 1 } else liste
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
            // Les alertes ne reprévient pas d'un statut déjà vu dans l'appli.
            stockage.derniersStatuts = suivis.toMap().mapValues { it.value.statut?.name ?: "" }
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
        avisGerant = emptyList(); reclamations = emptyList()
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

    fun prixer(
        id: String, prix: List<Int>, sources: String, titreAr: String, descriptionAr: String, motsCles: String, fini: () -> Unit,
    ) = pro {
        val (calcul, _) = api.prixer(id, prix, sources, titreAr, descriptionAr, motsCles)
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

    /** Appel noté (sans réponse ou pour confirmer) : la commande remonte avec le nombre d'essais. */
    fun noterAppel(id: String) = pro {
        val c = api.noterAppel(id)
        commandesGerant = commandesGerant.map { if (it.id == c.id) c else it }
        message = "Appel noté (${c.tentativesAppel})."
    }

    fun verifierGrossiste(id: String, verifie: Boolean) = pro {
        api.verifierGrossiste(id, verifie)
        grossistes = api.grossistes()
        message = if (verifie) "Badge « grossiste vérifié » donné." else "Badge retiré."
    }

    var avisGerant by mutableStateOf<List<AvisGerant>>(emptyList())
        private set
    var filtreAvis by mutableStateOf("EN_ATTENTE")
        private set

    fun chargerAvisGerant(statut: String = filtreAvis) = pro {
        filtreAvis = statut
        avisGerant = api.avisGerant(statut)
    }

    fun decisionAvis(id: String, publier: Boolean) = pro {
        api.decisionAvis(id, publier)
        avisGerant = api.avisGerant(filtreAvis)
        message = if (publier) "Avis publié." else "Avis refusé."
    }

    var reclamations by mutableStateOf<List<ReclamationGerant>>(emptyList())
        private set
    var filtreReclamations by mutableStateOf<String?>("OUVERTE")
        private set

    fun chargerReclamations(statut: String? = filtreReclamations) = pro {
        filtreReclamations = statut
        reclamations = api.reclamationsGerant(statut)
    }

    fun decisionReclamation(id: String, accepter: Boolean, reponse: String, fini: () -> Unit) = pro {
        api.decisionReclamation(id, accepter, reponse)
        reclamations = api.reclamationsGerant(filtreReclamations)
        message = "Réponse enregistrée, la cliente la voit dans son suivi."
        fini()
    }

    fun ouvrirPhotoReclamation(r: ReclamationGerant, ok: (String) -> Unit) = pro {
        val url = api.photoReclamation(r.id, r.photo)
        if (url.isNotBlank()) ok(url)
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
