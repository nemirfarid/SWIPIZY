package dz.swipizy.app.ui.decouvrir

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeConfirmee
import dz.swipizy.app.data.DemandeCommande
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.ChoixWilaya
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.ModeLivraison
import dz.swipizy.core.Saisie
import dz.swipizy.core.Total

/** Feuille « Acheter » : quantité, coordonnées, livraison, total. Paiement à la livraison. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchatFeuille(vm: SwipizyViewModel, produit: ProduitPublic, onFermer: () -> Unit, onVoirCommandes: () -> Unit) {
    val etat = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmee by remember { mutableStateOf<CommandeConfirmee?>(null) }
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etat,
        containerColor = Couleurs.Nuit,
        contentColor = Couleurs.Texte,
    ) {
        val c = confirmee
        if (c == null) {
            Formulaire(vm, produit) { confirmee = it }
        } else {
            Confirmation(c, onFermer = onFermer, onVoirCommandes = onVoirCommandes)
        }
    }
}

@Composable
private fun Formulaire(vm: SwipizyViewModel, produit: ProduitPublic, onConfirmee: (CommandeConfirmee) -> Unit) {
    val contact = remember { vm.dernierContact }
    var quantite by remember { mutableIntStateOf(1) }
    var nom by remember { mutableStateOf(contact["nom"] ?: "") }
    var telephone by remember { mutableStateOf(contact["telephone"] ?: "") }
    var wilaya by remember { mutableIntStateOf(contact["wilaya"]?.toIntOrNull() ?: 0) }
    var commune by remember { mutableStateOf(contact["commune"] ?: "") }
    var adresse by remember { mutableStateOf(contact["adresse"] ?: "") }
    var note by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(ModeLivraison.DOMICILE) }
    var verifier by remember { mutableStateOf(false) }

    val livraison = vm.livraison
    val total = Total.de(produit.prixDetailDzd, quantite, mode, livraison?.domicileDzd ?: 0, livraison?.relaisDzd ?: 0)
    val eNom = Saisie.erreurNom(nom)
    val eTel = Saisie.erreurTelephone(telephone)
    val eWilaya = if (wilaya == 0) "Choisissez votre wilaya." else null
    val eCommune = Saisie.erreurCommune(commune)
    val eAdresse = Saisie.erreurAdresse(adresse, mode)
    val eQuantite = Saisie.erreurQuantite(quantite, produit.stock)
    val valide = listOf(eNom, eTel, eWilaya, eCommune, eAdresse, eQuantite).all { it == null }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Text("Commander", style = MaterialTheme.typography.headlineSmall)
        Text(produit.titre, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
        Spacer(Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Quantité", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            BoutonRond(Icons.Rounded.Remove, "Moins", actif = quantite > 1) { quantite-- }
            Text("$quantite", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
            BoutonRond(Icons.Rounded.Add, "Plus", actif = quantite < minOf(Saisie.QUANTITE_MAX, produit.stock)) { quantite++ }
        }
        if (eQuantite != null) Text(eQuantite, color = Couleurs.Rouge, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))

        Champ(nom, { nom = it }, "Nom et prénom", erreur = if (verifier) eNom else null)
        Spacer(Modifier.height(8.dp))
        Champ(telephone, { telephone = it }, "Téléphone mobile", erreur = if (verifier) eTel else null, clavier = KeyboardType.Phone, aide = "Nous vous appelons pour confirmer.")
        Spacer(Modifier.height(8.dp))
        ChoixWilaya(wilaya, { wilaya = it.code }, erreur = if (verifier) eWilaya else null)
        Spacer(Modifier.height(8.dp))
        Champ(commune, { commune = it }, "Commune", erreur = if (verifier) eCommune else null)
        Spacer(Modifier.height(14.dp))

        Text("Livraison", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeLivraison.entries.forEach { m ->
                val prix = if (m == ModeLivraison.RELAIS) livraison?.relaisDzd else livraison?.domicileDzd
                ChoixMode(
                    titre = m.libelle,
                    prix = prix?.let { Dinars.format(it) } ?: "",
                    choisi = mode == m,
                    onClick = { mode = m },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Champ(
            adresse, { adresse = it },
            if (mode == ModeLivraison.DOMICILE) "Adresse (quartier, rue, n°)" else "Adresse (facultatif)",
            erreur = if (verifier) eAdresse else null, lignes = 2,
        )
        Spacer(Modifier.height(8.dp))
        Champ(note, { note = it.take(300) }, "Remarque pour le livreur (facultatif)")
        Spacer(Modifier.height(14.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Couleurs.Surface).padding(16.dp),
        ) {
            LigneTotal("Produit × $quantite", Dinars.format(total.produitsDzd))
            LigneTotal("Livraison", if (livraison == null) "—" else Dinars.format(total.livraisonDzd))
            HorizontalDivider(color = Couleurs.Ligne, modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("À payer à la livraison", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(Dinars.format(total.totalDzd), style = MaterialTheme.typography.titleLarge, color = Couleurs.Orange)
            }
        }
        Spacer(Modifier.height(16.dp))
        BoutonDegrade(
            "Confirmer la commande",
            onClick = {
                verifier = true
                if (valide) {
                    vm.commander(
                        DemandeCommande(
                            produitId = produit.id, quantite = quantite, nom = nom.trim(),
                            telephone = Saisie.telephoneMobile(telephone) ?: telephone, wilayaCode = wilaya,
                            commune = commune.trim(), adresse = adresse.trim(), modeLivraison = mode.code, note = note.trim(),
                        ),
                        onConfirmee,
                    )
                }
            },
            enCours = vm.envoiCommande,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Vous ne payez rien maintenant. Vous vérifiez le colis à la livraison.",
            style = MaterialTheme.typography.bodySmall,
            color = Couleurs.Texte2,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Confirmation(c: CommandeConfirmee, onFermer: () -> Unit, onVoirCommandes: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(Couleurs.Degrade), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(46.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Commande reçue !", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            "Nous vous appelons pour confirmer. Vous payez ${Dinars.format(c.totalDzd)} à la livraison.",
            style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Couleurs.Surface).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Code de suivi", style = MaterialTheme.typography.labelMedium, color = Couleurs.Texte2)
            Text(c.code, style = MaterialTheme.typography.headlineMedium, color = Couleurs.Orange)
        }
        Spacer(Modifier.height(20.dp))
        BoutonDegrade("Suivre ma commande", onVoirCommandes, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        BoutonContour("Continuer mes achats", onFermer, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun LigneTotal(libelle: String, valeur: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(libelle, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2, modifier = Modifier.weight(1f))
        Text(valeur, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ChoixMode(titre: String, prix: String, choisi: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val forme = RoundedCornerShape(16.dp)
    Column(
        modifier
            .clip(forme)
            .background(if (choisi) Couleurs.Corail.copy(alpha = 0.14f) else Couleurs.Surface)
            .border(if (choisi) 2.dp else 1.dp, if (choisi) Couleurs.Corail else Couleurs.Ligne, forme)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Text(titre, style = MaterialTheme.typography.titleSmall)
        if (prix.isNotBlank()) Text(prix, style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
    }
}

@Composable
private fun BoutonRond(icone: androidx.compose.ui.graphics.vector.ImageVector, description: String, actif: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(if (actif) Couleurs.Surface2 else Couleurs.Surface)
            .clickable(enabled = actif, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, contentDescription = description, tint = if (actif) Color.White else Couleurs.Ligne)
    }
}
