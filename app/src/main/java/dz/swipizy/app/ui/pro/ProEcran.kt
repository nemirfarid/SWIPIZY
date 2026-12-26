package dz.swipizy.app.ui.pro

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Carte
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.ChoixWilaya
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.components.Titre
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Saisie
import dz.swipizy.core.StatutGrossiste

/** Onglet Pro : serveur, compte, puis l'espace grossiste ou l'espace gérant selon le rôle. */
@Composable
fun ProEcran(vm: SwipizyViewModel, serveurDemande: Boolean, onServeurVu: () -> Unit) {
    var dialogueServeur by remember { mutableStateOf(serveurDemande || vm.adresseServeur.isBlank()) }
    LaunchedEffect(serveurDemande) { if (serveurDemande) { dialogueServeur = true; onServeurVu() } }
    LaunchedEffect(Unit) { vm.rafraichirCompte() }

    Column(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        val u = vm.utilisateur
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Titre(
                when {
                    u == null -> "Espace pro"
                    u.estGerant -> "Espace gérant"
                    else -> u.entreprise.ifBlank { "Espace grossiste" }
                },
                Modifier.weight(1f),
                sousTitre = if (u == null) "Grossistes et gérant de SWIPIZY" else u.email,
            )
            IconButton(onClick = { dialogueServeur = true }) { Icon(Icons.Rounded.Dns, contentDescription = "Serveur", tint = Couleurs.Texte) }
            if (u != null) IconButton(onClick = { vm.deconnecter() }) { Icon(Icons.Rounded.Logout, contentDescription = "Se déconnecter", tint = Couleurs.Texte) }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                vm.adresseServeur.isBlank() -> EtatVide(
                    Icons.Rounded.Dns, "Choisissez le serveur",
                    "L'adresse s'affiche dans la fenêtre noire du serveur sur l'ordinateur, par exemple 192.168.1.15:8095.",
                    Modifier.align(Alignment.Center), action = "Entrer l'adresse", onAction = { dialogueServeur = true },
                )
                u == null -> Connexion(vm)
                u.estGerant -> GerantEspace(vm)
                u.estGrossisteValide -> GrossisteEspace(vm)
                else -> EnAttente(vm)
            }
        }
    }
    if (dialogueServeur) DialogueServeur(vm, onFermer = { dialogueServeur = false })
}

@Composable
private fun DialogueServeur(vm: SwipizyViewModel, onFermer: () -> Unit) {
    var adresse by remember { mutableStateOf(vm.adresseServeur.removePrefix("http://")) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var enCours by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Couleurs.Surface,
        title = { Text("Serveur SWIPIZY") },
        text = {
            Column {
                Text(
                    "Tapez l'adresse affichée par le serveur. Le téléphone doit être sur le même Wi-Fi que l'ordinateur.",
                    style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2,
                )
                Spacer(Modifier.height(12.dp))
                Champ(adresse, { adresse = it; erreur = null }, "Adresse", erreur = erreur, clavier = KeyboardType.Uri, aide = "Exemple : 192.168.1.15:8095")
            }
        },
        confirmButton = {
            TextButton(enabled = !enCours, onClick = {
                enCours = true
                vm.enregistrerServeur(adresse) { e ->
                    enCours = false
                    if (e == null) onFermer() else erreur = e
                }
            }) { Text(if (enCours) "Vérification…" else "Enregistrer", color = Couleurs.Corail) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Fermer", color = Couleurs.Texte2) } },
    )
}

@Composable
private fun Connexion(vm: SwipizyViewModel) {
    var creer by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var motDePasse by remember { mutableStateOf("") }
    var nom by remember { mutableStateOf("") }
    var entreprise by remember { mutableStateOf("") }
    var telephone by remember { mutableStateOf("") }
    var wilaya by remember { mutableIntStateOf(0) }
    var verifier by remember { mutableStateOf(false) }

    val eEmail = Saisie.erreurEmail(email)
    val eMdp = Saisie.erreurMotDePasse(motDePasse)
    val eNom = if (creer) Saisie.erreurNom(nom) else null
    val eEntreprise = if (creer && entreprise.trim().length < 2) "Nom de votre commerce." else null
    val eTel = if (creer) Saisie.erreurTelephone(telephone) else null
    val eWilaya = if (creer && wilaya == 0) "Choisissez votre wilaya." else null
    val valide = listOf(eEmail, eMdp, eNom, eEntreprise, eTel, eWilaya).all { it == null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Puce("Se connecter", !creer, { creer = false; verifier = false })
            Puce("Devenir grossiste", creer, { creer = true; verifier = false })
        }
        Spacer(Modifier.height(16.dp))
        Carte {
            Column {
                if (creer) {
                    Text(
                        "Déposez vos produits en vidéo. SWIPIZY fixe un prix de vente parmi les plus bas du marché, s'occupe des clientes et de la livraison, et vous paie votre prix de gros.",
                        style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2,
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Champ(email, { email = it }, "E-mail", erreur = if (verifier) eEmail else null, clavier = KeyboardType.Email)
                Spacer(Modifier.height(8.dp))
                Champ(motDePasse, { motDePasse = it }, "Mot de passe", erreur = if (verifier) eMdp else null, clavier = KeyboardType.Password, motDePasse = true)
                if (creer) {
                    Spacer(Modifier.height(8.dp))
                    Champ(nom, { nom = it }, "Votre nom", erreur = if (verifier) eNom else null)
                    Spacer(Modifier.height(8.dp))
                    Champ(entreprise, { entreprise = it }, "Nom du commerce", erreur = if (verifier) eEntreprise else null)
                    Spacer(Modifier.height(8.dp))
                    Champ(telephone, { telephone = it }, "Téléphone mobile", erreur = if (verifier) eTel else null, clavier = KeyboardType.Phone)
                    Spacer(Modifier.height(8.dp))
                    ChoixWilaya(wilaya, { wilaya = it.code }, erreur = if (verifier) eWilaya else null)
                }
                Spacer(Modifier.height(16.dp))
                BoutonDegrade(
                    if (creer) "Envoyer ma demande" else "Se connecter",
                    onClick = {
                        verifier = true
                        if (valide) {
                            if (creer) vm.inscription(email, motDePasse, nom, entreprise, Saisie.telephoneMobile(telephone) ?: telephone, wilaya)
                            else vm.connexion(email, motDePasse)
                        }
                    },
                    enCours = vm.compteEnCours,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun EnAttente(vm: SwipizyViewModel) {
    val u = vm.utilisateur ?: return
    val refuse = u.statutGrossiste == StatutGrossiste.REFUSE
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        EtatVide(
            Icons.Rounded.HourglassTop,
            if (refuse) "Demande refusée" else "Demande envoyée",
            if (refuse) (u.motifRefus.ifBlank { "Le gérant n'a pas validé votre compte." })
            else "Le gérant de SWIPIZY vérifie votre commerce. Vous pourrez déposer vos produits dès que votre compte sera validé.",
        )
        BoutonContour("Vérifier maintenant", { vm.rafraichirCompte() }, modifier = Modifier.fillMaxWidth(0.8f))
        Spacer(Modifier.height(8.dp))
        Text("Si c'est votre compte gérant : reconnectez-vous après avoir reçu le rôle.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2, textAlign = TextAlign.Center)
    }
}
