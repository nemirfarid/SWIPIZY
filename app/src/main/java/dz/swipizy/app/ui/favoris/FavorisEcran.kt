package dz.swipizy.app.ui.favoris

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.GrilleProduits
import dz.swipizy.app.ui.components.Titre
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs

/** Favoris gardés sur le téléphone, sans compte. Une alerte prévient d'une baisse de prix. */
@Composable
fun FavorisEcran(vm: SwipizyViewModel, onOuvrir: (List<ProduitPublic>, Int) -> Unit, onDecouvrir: () -> Unit) {
    LaunchedEffect(Unit) { vm.rafraichirFavoris() }
    Column(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        Titre(
            tr("Mes favoris", "مفضلاتي"),
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 12.dp),
            sousTitre = tr("Nous vous prévenons si le prix baisse.", "سننبهك إذا انخفض السعر."),
        )
        if (vm.favoris.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EtatVide(
                    Icons.Rounded.FavoriteBorder,
                    tr("Aucun favori", "لا توجد مفضلات"),
                    tr("Touchez le cœur sur une vidéo pour la retrouver ici.", "المس القلب في الفيديو لتجده هنا."),
                    action = tr("Découvrir les produits", "اكتشف المنتجات"),
                    onAction = onDecouvrir,
                )
            }
        } else {
            GrilleProduits(
                produits = vm.favoris,
                image = { p -> vm.api.fichier(p.id, p.affiche, "400x0") },
                onOuvrir = { i -> onOuvrir(vm.favoris, i) },
                estFavori = { true },
            )
        }
    }
}
