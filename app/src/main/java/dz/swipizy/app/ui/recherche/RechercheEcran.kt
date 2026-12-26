package dz.swipizy.app.ui.recherche

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.GrilleProduits
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.nom
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Categorie
import kotlinx.coroutines.delay

/** Recherche par mots (français, arabe, darija), catégorie et prix maximum. */
@Composable
fun RechercheEcran(vm: SwipizyViewModel, onOuvrir: (List<ProduitPublic>, Int) -> Unit, onFermer: () -> Unit) {
    BackHandler(onBack = onFermer)
    val l = LocalLangue.current
    var q by rememberSaveable { mutableStateOf("") }
    var categorie by remember { mutableStateOf<Categorie?>(null) }
    var prixMax by remember { mutableStateOf<Int?>(null) }
    var moinsCher by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    // Recherche dès qu'on tape (petite pause pour ne pas appeler le serveur à chaque lettre).
    LaunchedEffect(q, categorie, prixMax, moinsCher) {
        delay(350)
        if (q.isNotBlank() || categorie != null || prixMax != null) vm.rechercher(q, categorie, prixMax, if (moinsCher) "prix" else null)
    }

    Column(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFermer) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Retour", "رجوع"), tint = Couleurs.Texte) }
            OutlinedTextField(
                value = q,
                onValueChange = { q = it.take(80) },
                placeholder = { Text(tr("Chercher un produit, un vendeur…", "ابحث عن منتج أو بائع…")) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (q.isNotEmpty()) IconButton(onClick = { q = "" }) { Icon(Icons.Rounded.Close, contentDescription = tr("Effacer", "مسح")) }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.rechercher(q, categorie, prixMax, if (moinsCher) "prix" else null) }),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Couleurs.Corail, unfocusedBorderColor = Couleurs.Ligne,
                    focusedContainerColor = Couleurs.Surface, unfocusedContainerColor = Couleurs.Surface,
                ),
                modifier = Modifier.weight(1f).focusRequester(focus),
            )
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1000, 2500, 5000).forEach { max ->
                item { Puce(tr("≤ $max DA", "≤ $max دج"), prixMax == max, { prixMax = if (prixMax == max) null else max }) }
            }
            item { Puce(tr("Moins cher d'abord", "الأرخص أولا"), moinsCher, { moinsCher = !moinsCher }) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Categorie.entries.toList()) { c -> Puce(c.nom(l), categorie == c, { categorie = if (categorie == c) null else c }) }
        }
        Box(Modifier.fillMaxSize()) {
            when {
                vm.rechercheEnCours && vm.resultats.isEmpty() -> CircularProgressIndicator(color = Couleurs.Corail, modifier = Modifier.align(Alignment.Center))
                !vm.rechercheFaite || (q.isBlank() && categorie == null && prixMax == null) -> EtatVide(
                    Icons.Rounded.Search,
                    tr("Que cherchez-vous ?", "عما تبحث؟"),
                    tr("Écrivez en français, en arabe ou en darija : « mixeur », « خلاط », « blender »…", "اكتب بالعربية أو الفرنسية أو الدارجة: « خلاط »، « mixeur »…"),
                    Modifier.align(Alignment.Center),
                )
                vm.resultats.isEmpty() -> EtatVide(
                    Icons.Rounded.SearchOff,
                    tr("Rien trouvé", "لا توجد نتائج"),
                    tr("Essayez un autre mot ou enlevez un filtre.", "جرب كلمة أخرى أو أزل أحد الفلاتر."),
                    Modifier.align(Alignment.Center),
                )
                else -> GrilleProduits(
                    produits = vm.resultats,
                    image = { p -> vm.api.fichier(p.id, p.affiche, "400x0") },
                    onOuvrir = { i -> onOuvrir(vm.resultats, i) },
                    estFavori = { vm.estFavori(it.id) },
                )
            }
        }
    }
}
