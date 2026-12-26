package dz.swipizy.app.ui.vitrine

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.data.Vitrine
import dz.swipizy.app.ui.components.BadgeVerifie
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.GrilleProduits
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Notes
import dz.swipizy.core.Wilayas

/** Vitrine d'un grossiste : nom commercial, badge, note, ventes, tous ses produits, bouton Suivre. */
@Composable
fun VitrineEcran(vm: SwipizyViewModel, v: Vitrine, onOuvrir: (List<ProduitPublic>, Int) -> Unit, onFermer: () -> Unit) {
    BackHandler(onBack = onFermer)
    val arabe = LocalLangue.current == Langue.AR
    Box(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        GrilleProduits(
            produits = v.produits,
            image = { p -> vm.api.fichier(p.id, p.affiche, "400x0") },
            onOuvrir = { i -> onOuvrir(v.produits, i) },
            estFavori = { vm.estFavori(it.id) },
            entete = {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().padding(top = 44.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(84.dp).clip(CircleShape).background(Couleurs.Degrade), contentAlignment = Alignment.Center) {
                            Text(v.nom.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold), color = Color.White)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(v.nom, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                            if (v.verifie) {
                                Spacer(Modifier.width(6.dp))
                                BadgeVerifie()
                            }
                        }
                        val wilaya = Wilayas.parCode(v.wilayaCode)?.let { if (arabe) it.nomAr else it.nomFr } ?: ""
                        if (wilaya.isNotBlank()) Text(wilaya, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                            Chiffre(if (v.nbAvis > 0) Notes.texte(v.noteX10) + " ★" else "—", tr("${v.nbAvis} avis", "${v.nbAvis} تقييم"))
                            Chiffre(v.ventes.toString(), tr("ventes livrées", "مبيعات موصلة"))
                            Chiffre(v.produits.size.toString(), tr("produits", "منتجات"))
                        }
                        Spacer(Modifier.height(14.dp))
                        if (vm.estSuivi(v.id)) {
                            BoutonContour(tr("Suivi ✓", "متابع ✓"), { vm.basculerSuivi(v.id) }, Modifier.fillMaxWidth(0.6f))
                        } else {
                            BoutonDegrade(tr("Suivre", "متابعة"), { vm.basculerSuivi(v.id) }, Modifier.fillMaxWidth(0.6f), hauteur = 46.dp)
                        }
                        if (v.verifie) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr("Vérifié par SWIPIZY : registre de commerce et stock contrôlés.", "موثق من SWIPIZY: تم التحقق من السجل التجاري والمخزون."),
                                style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            },
        )
        IconButton(
            onClick = onFermer,
            modifier = Modifier.padding(8.dp).clip(CircleShape).background(Couleurs.Surface),
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Retour", "رجوع"), tint = Couleurs.Texte) }
        if (vm.vitrineEnCours) CircularProgressIndicator(color = Couleurs.Corail, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
private fun Chiffre(valeur: String, libelle: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valeur, style = MaterialTheme.typography.titleLarge, color = Couleurs.Texte)
        Text(libelle, style = MaterialTheme.typography.labelMedium, color = Couleurs.Texte2)
    }
}
