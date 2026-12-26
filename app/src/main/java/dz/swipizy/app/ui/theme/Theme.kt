package dz.swipizy.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dz.swipizy.app.R

/** Identité SWIPIZY : nuit profonde, dégradé corail vers orange, texte très lisible. */
object Couleurs {
    val Nuit = Color(0xFF09090E)
    val Surface = Color(0xFF14141C)
    val Surface2 = Color(0xFF1E1E29)
    val Ligne = Color(0xFF2C2C3A)
    val Texte = Color(0xFFF6F6F8)
    val Texte2 = Color(0xFFA6A6B8)
    val Corail = Color(0xFFFF3D6E)
    val Orange = Color(0xFFFF8A3D)
    val Menthe = Color(0xFF2EE6A6)
    val Ambre = Color(0xFFFFC145)
    val Rouge = Color(0xFFFF5A5F)
    val Bleu = Color(0xFF5AA9FF)

    val Degrade: Brush get() = Brush.horizontalGradient(listOf(Corail, Orange))
    val VoileBas: Brush get() = Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000), Color(0xF2000000)))
    val VoileHaut: Brush get() = Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent))
}

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
)

private fun style(size: Int, weight: FontWeight, line: Int = size + 6) =
    TextStyle(fontFamily = Poppins, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp)

private val Typo = Typography(
    displaySmall = style(32, FontWeight.ExtraBold, 38),
    headlineMedium = style(26, FontWeight.Bold, 32),
    headlineSmall = style(22, FontWeight.Bold, 28),
    titleLarge = style(20, FontWeight.SemiBold, 26),
    titleMedium = style(16, FontWeight.SemiBold, 22),
    titleSmall = style(14, FontWeight.SemiBold, 20),
    bodyLarge = style(16, FontWeight.Normal, 23),
    bodyMedium = style(14, FontWeight.Normal, 20),
    bodySmall = style(12, FontWeight.Normal, 17),
    labelLarge = style(15, FontWeight.SemiBold, 20),
    labelMedium = style(12, FontWeight.Medium, 16),
    labelSmall = style(11, FontWeight.Medium, 14),
)

private val Schema = darkColorScheme(
    primary = Couleurs.Corail,
    onPrimary = Color.White,
    secondary = Couleurs.Orange,
    onSecondary = Color.White,
    background = Couleurs.Nuit,
    onBackground = Couleurs.Texte,
    surface = Couleurs.Surface,
    onSurface = Couleurs.Texte,
    surfaceVariant = Couleurs.Surface2,
    onSurfaceVariant = Couleurs.Texte2,
    surfaceContainer = Couleurs.Surface,
    surfaceContainerHigh = Couleurs.Surface2,
    surfaceContainerHighest = Couleurs.Surface2,
    surfaceContainerLow = Couleurs.Surface,
    outline = Couleurs.Ligne,
    outlineVariant = Couleurs.Ligne,
    error = Couleurs.Rouge,
    onError = Color.White,
)

@Composable
fun SwipizyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Schema, typography = Typo, content = content)
}
