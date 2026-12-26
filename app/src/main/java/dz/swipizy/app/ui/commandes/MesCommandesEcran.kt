package dz.swipizy.app.ui.commandes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeLocale
import dz.swipizy.app.data.SuiviCommande
import dz.swipizy.app.ui.components.Carte
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Etiquette
import dz.swipizy.app.ui.components.Titre
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.StatutCommande
import java.text.DateFormat
import java.util.Date

/** Les commandes passées depuis ce téléphone, suivies avec leur code (pas besoin de compte). */
@Composable
fun MesCommandesEcran(vm: SwipizyViewModel, onDecouvrir: () -> Unit) {
    LaunchedEffect(Unit) { vm.actualiserSuivis() }
    Column(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Titre("Mes commandes", Modifier.weight(1f), sousTitre = "Payées à la livraison")
            IconButton(onClick = { vm.actualiserSuivis() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", tint = Couleurs.Texte) }
        }
        if (vm.commandesLocales.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EtatVide(
                    icone = Icons.Rounded.Inventory2,
                    titre = "Aucune commande",
                    texte = "Vos commandes apparaîtront ici, avec leur suivi jusqu'à la livraison.",
                    action = "Découvrir les produits",
                    onAction = onDecouvrir,
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(vm.commandesLocales, key = { it.code }) { c ->
                    CarteCommande(c, vm.suivis[c.code], onOublier = { vm.oublierCommande(c.code) })
                }
            }
        }
    }
}

@Composable
private fun CarteCommande(c: CommandeLocale, suivi: SuiviCommande?, onOublier: () -> Unit) {
    val statut = suivi?.statut
    Carte {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.titre, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(
                        "Code ${c.code} · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(c.creeeLe)),
                        style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                    )
                }
                Text(Dinars.format(suivi?.totalDzd ?: c.totalDzd), style = MaterialTheme.typography.titleMedium, color = Couleurs.Orange)
            }
            Spacer(Modifier.height(12.dp))
            if (statut == null) {
                Text("Suivi indisponible pour le moment.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
            } else {
                Etiquette(statut.libelle, couleurStatut(statut))
                Spacer(Modifier.height(10.dp))
                if (statut.etape >= 0) Frise(statut.etape)
                Spacer(Modifier.height(8.dp))
                Text(statut.explication, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
            }
            if (statut?.terminee == true) {
                TextButton(onClick = onOublier) { Text("Retirer de la liste", color = Couleurs.Texte2) }
            }
        }
    }
}

@Composable
private fun Frise(etape: Int) {
    val noms = listOf("Reçue", "Préparée", "En route", "Livrée")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        noms.forEachIndexed { i, nom ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(14.dp).clip(CircleShape)
                        .background(if (i <= etape) Couleurs.Degrade else androidx.compose.ui.graphics.SolidColor(Couleurs.Ligne)),
                )
                Spacer(Modifier.height(4.dp))
                Text(nom, style = MaterialTheme.typography.labelSmall, color = if (i <= etape) Couleurs.Texte else Couleurs.Texte2)
            }
            if (i < noms.size - 1) {
                Box(
                    Modifier.width(18.dp).height(2.dp).clip(RoundedCornerShape(1.dp))
                        .background(if (i < etape) Couleurs.Corail else Couleurs.Ligne),
                )
            }
        }
    }
}

fun couleurStatut(s: StatutCommande): Color = when (s) {
    StatutCommande.NOUVELLE -> Couleurs.Ambre
    StatutCommande.CONFIRMEE, StatutCommande.TRANSMISE -> Couleurs.Bleu
    StatutCommande.EXPEDIEE -> Couleurs.Orange
    StatutCommande.LIVREE -> Couleurs.Menthe
    StatutCommande.RETOURNEE, StatutCommande.ANNULEE -> Couleurs.Rouge
}
