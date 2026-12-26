package dz.swipizy.app.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Wilaya
import dz.swipizy.core.Wilayas

/** Bouton principal : dégradé corail → orange, grand et facile à toucher. */
@Composable
fun BoutonDegrade(
    texte: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actif: Boolean = true,
    enCours: Boolean = false,
    icone: ImageVector? = null,
    hauteur: Dp = 54.dp,
) {
    val forme = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .heightIn(min = hauteur)
            .clip(forme)
            .background(if (actif) Couleurs.Degrade else androidx.compose.ui.graphics.SolidColor(Couleurs.Surface2))
            .clickable(enabled = actif && !enCours, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (enCours) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (icone != null) {
                    Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(texte, color = if (actif) Color.White else Couleurs.Texte2, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Bouton secondaire : contour discret. */
@Composable
fun BoutonContour(texte: String, onClick: () -> Unit, modifier: Modifier = Modifier, couleur: Color = Couleurs.Texte, actif: Boolean = true) {
    val forme = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 46.dp)
            .clip(forme)
            .border(1.dp, if (actif) couleur.copy(alpha = 0.5f) else Couleurs.Ligne, forme)
            .clickable(enabled = actif, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texte, color = if (actif) couleur else Couleurs.Texte2, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Puce de filtre (catégories, statuts). */
@Composable
fun Puce(texte: String, choisie: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val forme = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(forme)
            .then(if (choisie) Modifier.background(Couleurs.Degrade) else Modifier.background(Color(0x66000000)).border(1.dp, Color(0x33FFFFFF), forme))
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(texte, color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

/** Petite étiquette de statut colorée. */
@Composable
fun Etiquette(texte: String, couleur: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(couleur.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(couleur))
        Spacer(Modifier.width(6.dp))
        Text(texte, color = couleur, style = MaterialTheme.typography.labelSmall)
    }
}

/** Carte sombre aux coins arrondis. */
@Composable
fun Carte(modifier: Modifier = Modifier, contenu: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Couleurs.Surface)
            .border(1.dp, Couleurs.Ligne, RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) { contenu() }
}

@Composable
fun Champ(
    valeur: String,
    onChange: (String) -> Unit,
    libelle: String,
    modifier: Modifier = Modifier,
    erreur: String? = null,
    clavier: KeyboardType = KeyboardType.Text,
    motDePasse: Boolean = false,
    lignes: Int = 1,
    aide: String? = null,
) {
    val sousTexte = erreur ?: aide
    OutlinedTextField(
        value = valeur,
        onValueChange = onChange,
        label = { Text(libelle) },
        modifier = modifier.fillMaxWidth(),
        isError = erreur != null,
        supportingText = if (sousTexte != null) { { Text(sousTexte) } } else null,
        singleLine = lignes == 1,
        minLines = lignes,
        maxLines = if (lignes == 1) 1 else lignes + 2,
        keyboardOptions = KeyboardOptions(keyboardType = clavier),
        visualTransformation = if (motDePasse) PasswordVisualTransformation() else VisualTransformation.None,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Couleurs.Corail,
            unfocusedBorderColor = Couleurs.Ligne,
            focusedLabelColor = Couleurs.Corail,
            cursorColor = Couleurs.Corail,
            focusedContainerColor = Couleurs.Surface,
            unfocusedContainerColor = Couleurs.Surface,
        ),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoixWilaya(code: Int, onChoix: (Wilaya) -> Unit, modifier: Modifier = Modifier, erreur: String? = null, arabe: Boolean = false) {
    var ouvert by remember { mutableStateOf(false) }
    val choisie = Wilayas.parCode(code)
    val nomAffiche: (Wilaya) -> String = { w -> if (arabe) w.code.toString().padStart(2, '0') + " - " + w.nomAr else w.libelle }
    ExposedDropdownMenuBox(expanded = ouvert, onExpandedChange = { ouvert = it }, modifier = modifier) {
        OutlinedTextField(
            value = choisie?.let(nomAffiche) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(if (arabe) "الولاية" else "Wilaya") },
            isError = erreur != null,
            supportingText = if (erreur != null) { { Text(erreur) } } else null,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = ouvert) },
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Couleurs.Corail,
                unfocusedBorderColor = Couleurs.Ligne,
                focusedContainerColor = Couleurs.Surface,
                unfocusedContainerColor = Couleurs.Surface,
            ),
        )
        ExposedDropdownMenu(expanded = ouvert, onDismissRequest = { ouvert = false }) {
            Wilayas.toutes.forEach { w ->
                DropdownMenuItem(
                    text = { Text(w.libelle + "  ·  " + w.nomAr) },
                    onClick = { onChoix(w); ouvert = false },
                )
            }
        }
    }
}

/** Écran vide ou d'erreur, avec une action. */
@Composable
fun EtatVide(icone: ImageVector, titre: String, texte: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier = modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(84.dp).clip(CircleShape).background(Couleurs.Degrade),
            contentAlignment = Alignment.Center,
        ) { Icon(icone, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp)) }
        Spacer(Modifier.height(20.dp))
        Text(titre, style = MaterialTheme.typography.titleLarge, color = Couleurs.Texte, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(texte, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(22.dp))
            BoutonDegrade(action, onAction, modifier = Modifier.fillMaxWidth(0.8f))
        }
    }
}

@Composable
fun Titre(texte: String, modifier: Modifier = Modifier, sousTitre: String? = null) {
    Column(modifier) {
        Text(texte, style = MaterialTheme.typography.headlineSmall, color = Couleurs.Texte)
        if (sousTitre != null) Text(sousTitre, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
    }
}
