package dz.swipizy.app.ui.accueil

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs

/** Premier lancement : la cliente choisit sa langue (العربية ou Français). Changeable ensuite dans le menu ⋮. */
@Composable
fun ChoixLangueEcran(onChoix: (Langue) -> Unit) {
    Box(Modifier.fillMaxSize().background(Couleurs.Nuit).padding(28.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Couleurs.Degrade), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(54.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text("SWIPIZY", style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 3.sp), color = Couleurs.Texte)
            Spacer(Modifier.height(6.dp))
            Text("اختر لغتك · Choisissez votre langue", style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            BoutonDegrade("العربية", { onChoix(Langue.AR) }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            BoutonContour("Français", { onChoix(Langue.FR) }, Modifier.fillMaxWidth())
        }
    }
}

/** Garantie SWIPIZY expliquée en 3 lignes. */
@Composable
fun GarantieDialogue(delaiJours: Int, onFermer: () -> Unit) {
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Couleurs.Surface,
        icon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Couleurs.Menthe) },
        title = { Text(tr("Garantie SWIPIZY", "ضمان SWIPIZY")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Ligne(Icons.Rounded.Payments, tr("Vous ne payez rien avant la livraison, en espèces.", "لا تدفع شيئا قبل الاستلام، والدفع نقدا."))
                Ligne(
                    Icons.Rounded.VerifiedUser,
                    tr(
                        "Produit abîmé, différent de la vidéo ou incomplet ? Signalez-le dans les $delaiJours jours qui suivent la livraison, depuis « Commandes ».",
                        "منتج تالف أو مختلف عن الفيديو أو ناقص؟ أبلغ عنه خلال $delaiJours أيام بعد الاستلام من « طلباتي ».",
                    ),
                )
                Ligne(
                    Icons.Rounded.PlayCircle,
                    tr("Nous vous appelons pour trouver une solution avec le vendeur.", "سنتصل بك لإيجاد حل مع البائع."),
                )
            }
        },
        confirmButton = { TextButton(onClick = onFermer) { Text(tr("Compris", "فهمت"), color = Couleurs.Corail) } },
    )
}

@Composable
private fun Ligne(icone: ImageVector, texte: String) {
    Row(verticalAlignment = Alignment.Top) {
        Icon(icone, contentDescription = null, tint = Couleurs.Orange, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(texte, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte)
    }
}
