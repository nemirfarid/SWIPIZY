package dz.swipizy.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.Notes

/** Note en étoiles : « ★ 4,6 (12) ». Rien quand il n'y a pas encore d'avis. */
@Composable
fun NoteEtoiles(noteX10: Int, nbAvis: Int, modifier: Modifier = Modifier, couleurTexte: Color = Couleurs.Texte2) {
    if (nbAvis <= 0) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Star, contentDescription = null, tint = Couleurs.Ambre, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(3.dp))
        Text("${Notes.texte(noteX10)} ($nbAvis)", style = MaterialTheme.typography.labelMedium, color = couleurTexte)
    }
}

/** Les 5 étoiles d'un avis. */
@Composable
fun CinqEtoiles(note: Int, taille: Dp = 16.dp, onChoix: ((Int) -> Unit)? = null) {
    Row {
        for (i in 1..5) {
            val m = Modifier.size(taille).let { if (onChoix != null) it.clickable { onChoix(i) } else it }
            Icon(Icons.Rounded.Star, contentDescription = if (onChoix != null) "$i" else null, tint = if (i <= note) Couleurs.Ambre else Couleurs.Ligne, modifier = m)
        }
    }
}

/** Badge « Grossiste vérifié » (le gérant a vu le registre de commerce et le stock). */
@Composable
fun BadgeVerifie(modifier: Modifier = Modifier, court: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Verified, contentDescription = tr("Grossiste vérifié", "تاجر جملة موثق"), tint = Couleurs.Bleu, modifier = Modifier.size(16.dp))
        if (!court) {
            Spacer(Modifier.width(3.dp))
            Text(tr("Vérifié", "موثق"), style = MaterialTheme.typography.labelSmall, color = Couleurs.Bleu)
        }
    }
}

/** Grille de produits (recherche, favoris, vitrine) : toucher ouvre le fil vidéo à ce produit. */
@Composable
fun GrilleProduits(
    produits: List<ProduitPublic>,
    image: (ProduitPublic) -> String,
    onOuvrir: (Int) -> Unit,
    modifier: Modifier = Modifier,
    estFavori: (ProduitPublic) -> Boolean = { false },
    entete: (LazyGridScope.() -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        entete?.invoke(this)
        items(produits.size, key = { produits[it].id }) { i ->
            CarteProduitGrille(produits[i], image(produits[i]), favori = estFavori(produits[i]), onClick = { onOuvrir(i) })
        }
    }
}

@Composable
fun CarteProduitGrille(p: ProduitPublic, image: String, favori: Boolean, onClick: () -> Unit) {
    val arabe = LocalLangue.current == Langue.AR
    Column(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Couleurs.Surface)
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f).background(Brush.verticalGradient(listOf(Couleurs.Surface2, Color.Black)))) {
            if (image.isNotBlank()) {
                AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Box(
                Modifier.align(Alignment.Center).size(40.dp).clip(CircleShape).background(Color(0x66000000)),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White) }
            if (favori) {
                Icon(
                    Icons.Rounded.Favorite, contentDescription = null, tint = Couleurs.Corail,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(20.dp),
                )
            }
            if (p.stock <= 0) {
                Text(
                    tr("Épuisé", "نفد"),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(8.dp))
                        .background(Couleurs.Rouge).padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Column(Modifier.padding(10.dp)) {
            Text(p.titreEn(arabe), style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(Dinars.format(p.prixDetailDzd), style = MaterialTheme.typography.titleMedium, color = Couleurs.Orange)
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoteEtoiles(p.noteX10, p.nbAvis)
                if (p.vendeurVerifie) {
                    if (p.nbAvis > 0) Spacer(Modifier.width(6.dp))
                    BadgeVerifie(court = p.nbAvis > 0)
                }
            }
        }
    }
}
