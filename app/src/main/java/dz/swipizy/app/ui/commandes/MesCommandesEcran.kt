package dz.swipizy.app.ui.commandes

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeLocale
import dz.swipizy.app.data.FichierLocal
import dz.swipizy.app.data.SuiviCommande
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Carte
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.CinqEtoiles
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Etiquette
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.components.Titre
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.nom
import dz.swipizy.app.ui.i18n.texte
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.MotifReclamation
import dz.swipizy.core.StatutCommande
import java.text.DateFormat
import java.util.Date

/** Les commandes passées depuis ce téléphone, suivies avec leur code (pas besoin de compte). */
@Composable
fun MesCommandesEcran(vm: SwipizyViewModel, onDecouvrir: () -> Unit, onGarantie: () -> Unit) {
    LaunchedEffect(Unit) { vm.actualiserSuivis() }
    var avisPour by remember { mutableStateOf<CommandeLocale?>(null) }
    var problemePour by remember { mutableStateOf<CommandeLocale?>(null) }
    Column(Modifier.fillMaxSize().background(Couleurs.Nuit).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Titre(tr("Mes commandes", "طلباتي"), Modifier.weight(1f), sousTitre = tr("Payées à la livraison", "الدفع عند الاستلام"))
            IconButton(onClick = { vm.actualiserSuivis() }) { Icon(Icons.Rounded.Refresh, contentDescription = tr("Actualiser", "تحديث"), tint = Couleurs.Texte) }
        }
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                .background(Couleurs.Menthe.copy(alpha = 0.1f)).clickable(onClick = onGarantie).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Couleurs.Menthe)
            Spacer(Modifier.width(10.dp))
            Text(
                tr("Garantie SWIPIZY : un problème à la livraison ? Nous trouvons une solution.", "ضمان SWIPIZY: مشكل عند الاستلام؟ نجد لك حلا."),
                style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte,
            )
        }
        if (vm.commandesLocales.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EtatVide(
                    icone = Icons.Rounded.Inventory2,
                    titre = tr("Aucune commande", "لا توجد طلبات"),
                    texte = tr("Vos commandes apparaîtront ici, avec leur suivi jusqu'à la livraison.", "ستظهر طلباتك هنا مع تتبعها حتى التوصيل."),
                    action = tr("Découvrir les produits", "اكتشف المنتجات"),
                    onAction = onDecouvrir,
                )
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(vm.commandesLocales, key = { it.code }) { c ->
                    CarteCommande(
                        c, vm.suivis[c.code],
                        onOublier = { vm.oublierCommande(c.code) },
                        onAvis = { avisPour = c },
                        onProbleme = { problemePour = c },
                    )
                }
            }
        }
    }
    avisPour?.let { c -> AvisFeuille(vm, c, onFermer = { avisPour = null }) }
    problemePour?.let { c -> ProblemeFeuille(vm, c, onFermer = { problemePour = null }) }
}

@Composable
private fun CarteCommande(c: CommandeLocale, suivi: SuiviCommande?, onOublier: () -> Unit, onAvis: () -> Unit, onProbleme: () -> Unit) {
    val l = LocalLangue.current
    val statut = suivi?.statut
    Carte {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.titre, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(
                        tr("Code", "الرمز") + " ${c.code} · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(c.creeeLe)),
                        style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                    )
                }
                Text(Dinars.format(suivi?.totalDzd ?: c.totalDzd), style = MaterialTheme.typography.titleMedium, color = Couleurs.Orange)
            }
            Spacer(Modifier.height(12.dp))
            if (statut == null) {
                Text(tr("Suivi indisponible pour le moment.", "التتبع غير متاح حاليا."), style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
            } else {
                Etiquette(statut.nom(l), couleurStatut(statut))
                Spacer(Modifier.height(10.dp))
                if (statut.etape >= 0) Frise(statut.etape)
                Spacer(Modifier.height(8.dp))
                Text(statut.texte(l), style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
            }
            if (suivi != null && suivi.reclamationStatut.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                val (libelle, couleur) = when (suivi.reclamationStatut) {
                    "ACCEPTEE" -> tr("Problème pris en charge", "تم التكفل بالمشكل") to Couleurs.Menthe
                    "REFUSEE" -> tr("Réclamation étudiée", "تمت دراسة الشكوى") to Couleurs.Ambre
                    else -> tr("Problème signalé : nous vous appelons", "تم الإبلاغ عن المشكل: سنتصل بك") to Couleurs.Bleu
                }
                Etiquette(libelle, couleur)
                if (suivi.reclamationReponse.isNotBlank()) {
                    Text("« ${suivi.reclamationReponse} »", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte)
                }
            }
            if (suivi?.peutDonnerAvis == true || suivi?.peutReclamer == true) {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (suivi?.peutDonnerAvis == true) BoutonDegrade(tr("Donner mon avis", "قيّم طلبك"), onAvis, Modifier.weight(1f), hauteur = 46.dp)
                    if (suivi?.peutReclamer == true) BoutonContour(tr("Signaler un problème", "الإبلاغ عن مشكل"), onProbleme, Modifier.weight(1f), couleur = Couleurs.Ambre)
                }
            }
            if (statut?.terminee == true) {
                TextButton(onClick = onOublier) { Text(tr("Retirer de la liste", "إزالة من القائمة"), color = Couleurs.Texte2) }
            }
        }
    }
}

/** Avis vérifié : étoiles, une phrase, une photo facultative. Publié après vérification. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AvisFeuille(vm: SwipizyViewModel, c: CommandeLocale, onFermer: () -> Unit) {
    val resolver = LocalContext.current.contentResolver
    var note by remember { mutableIntStateOf(0) }
    var texte by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val choix = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) photo = it }
    ModalBottomSheet(onDismissRequest = onFermer, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Couleurs.Nuit, contentColor = Couleurs.Texte) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text(tr("Votre avis", "تقييمك"), style = MaterialTheme.typography.headlineSmall)
            Text(c.titre, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
            Spacer(Modifier.height(16.dp))
            CinqEtoiles(note, 40.dp) { note = it }
            Spacer(Modifier.height(16.dp))
            Champ(texte, { texte = it.take(300) }, tr("Votre avis en une phrase (facultatif)", "رأيك في جملة (اختياري)"), lignes = 2)
            Spacer(Modifier.height(10.dp))
            ZonePhoto(photo) { choix.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            Spacer(Modifier.height(8.dp))
            Text(
                tr("Seul votre prénom sera affiché. Votre avis est publié après vérification.", "سيظهر اسمك الأول فقط. يُنشر تقييمك بعد المراجعة."),
                style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
            )
            Spacer(Modifier.height(16.dp))
            BoutonDegrade(
                tr("Envoyer mon avis", "إرسال التقييم"),
                onClick = {
                    vm.donnerAvis(c, note, texte, photo?.let { FichierLocal.depuis(resolver, it, "photo.jpg", "image/jpeg") }, onFermer)
                },
                actif = note in 1..5,
                enCours = vm.envoiAvis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Garantie SWIPIZY : motif, quelques mots, photo facultative. Le gérant rappelle la cliente. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ProblemeFeuille(vm: SwipizyViewModel, c: CommandeLocale, onFermer: () -> Unit) {
    val l = LocalLangue.current
    val resolver = LocalContext.current.contentResolver
    var motif by remember { mutableStateOf<MotifReclamation?>(null) }
    var texte by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val choix = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) photo = it }
    ModalBottomSheet(onDismissRequest = onFermer, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Couleurs.Nuit, contentColor = Couleurs.Texte) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
            Text(tr("Signaler un problème", "الإبلاغ عن مشكل"), style = MaterialTheme.typography.headlineSmall)
            Text(c.titre, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
            Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MotifReclamation.entries.forEach { m -> Puce(m.nom(l), motif == m, { motif = m }) }
            }
            Spacer(Modifier.height(12.dp))
            Champ(texte, { texte = it.take(600) }, tr("Expliquez en quelques mots", "اشرح في بضع كلمات"), lignes = 3)
            Spacer(Modifier.height(10.dp))
            ZonePhoto(photo) { choix.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            Spacer(Modifier.height(16.dp))
            BoutonDegrade(
                tr("Envoyer", "إرسال"),
                onClick = {
                    val m = motif ?: return@BoutonDegrade
                    vm.reclamer(c, m.name, texte, photo?.let { FichierLocal.depuis(resolver, it, "photo.jpg", "image/jpeg") }, onFermer)
                },
                actif = motif != null && texte.trim().length >= 5,
                enCours = vm.envoiAvis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun ZonePhoto(photo: Uri?, onChoisir: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, Couleurs.Ligne, RoundedCornerShape(16.dp))
            .clickable(onClick = onChoisir).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (photo != null) {
            AsyncImage(model = photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)))
        } else {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Couleurs.Surface2), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.AddAPhoto, contentDescription = null, tint = Couleurs.Texte2)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            if (photo != null) tr("Photo ajoutée (toucher pour changer)", "تمت إضافة الصورة (المس للتغيير)") else tr("Ajouter une photo (facultatif)", "أضف صورة (اختياري)"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Frise(etape: Int) {
    val noms = listOf(tr("Reçue", "مستلمة"), tr("Préparée", "محضرة"), tr("En route", "في الطريق"), tr("Livrée", "موصلة"))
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
