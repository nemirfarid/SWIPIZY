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
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeConfirmee
import dz.swipizy.app.data.DemandeCommande
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.BadgeVerifie
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.ChoixWilaya
import dz.swipizy.app.ui.components.CinqEtoiles
import dz.swipizy.app.ui.components.NoteEtoiles
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.Traduction
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.ModeLivraison
import dz.swipizy.core.Notes
import dz.swipizy.core.Saisie
import dz.swipizy.core.Total

/** Feuille « Acheter » : produit, avis vérifiés, quantité, coordonnées, livraison, total. Paiement à la livraison. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchatFeuille(
    vm: SwipizyViewModel,
    produit: ProduitPublic,
    onFermer: () -> Unit,
    onVoirCommandes: () -> Unit,
    onCommandee: () -> Unit = {},
    onGarantie: () -> Unit = {},
) {
    val etat = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmee by remember { mutableStateOf<CommandeConfirmee?>(null) }
    LaunchedEffect(produit.id) { if (produit.nbAvis > 0) vm.chargerAvis(produit.id) }
    ModalBottomSheet(
        onDismissRequest = onFermer,
        sheetState = etat,
        containerColor = Couleurs.Nuit,
        contentColor = Couleurs.Texte,
    ) {
        val c = confirmee
        if (c == null) {
            Formulaire(vm, produit, onGarantie) { confirmee = it; onCommandee() }
        } else {
            Confirmation(c, onFermer = onFermer, onVoirCommandes = onVoirCommandes)
        }
    }
}

@Composable
private fun EnteteProduit(vm: SwipizyViewModel, produit: ProduitPublic) {
    val arabe = LocalLangue.current == Langue.AR
    Row(verticalAlignment = Alignment.CenterVertically) {
        val image = vm.api.fichier(produit.id, produit.affiche, "400x0")
        Box(Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(Couleurs.Surface2)) {
            if (image.isNotBlank()) AsyncImage(model = image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(produit.titreEn(arabe), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(Dinars.format(produit.prixDetailDzd), style = MaterialTheme.typography.titleLarge, color = Couleurs.Orange)
            Row(verticalAlignment = Alignment.CenterVertically) {
                NoteEtoiles(produit.noteX10, produit.nbAvis)
                if (produit.vendeurNom.isNotBlank()) {
                    if (produit.nbAvis > 0) Spacer(Modifier.width(8.dp))
                    Text(produit.vendeurNom, style = MaterialTheme.typography.labelMedium, color = Couleurs.Texte2, maxLines = 1)
                    if (produit.vendeurVerifie) {
                        Spacer(Modifier.width(4.dp))
                        BadgeVerifie(court = true)
                    }
                }
            }
        }
    }
}

/** Les avis publiés : prénom, étoiles, phrase et photo de la cliente (commande livrée seulement). */
@Composable
private fun AvisClientes(vm: SwipizyViewModel, produit: ProduitPublic) {
    val avis = vm.avisParProduit[produit.id] ?: return
    if (avis.items.isEmpty()) return
    var tout by remember { mutableStateOf(false) }
    Spacer(Modifier.height(16.dp))
    Text(
        tr("Avis vérifiés · ", "تقييمات موثقة · ") + Notes.texte(avis.noteX10) + " ★ (" + avis.nbAvis + ")",
        style = MaterialTheme.typography.titleMedium,
    )
    Text(tr("Seules les clientes livrées peuvent donner leur avis.", "فقط الزبونات اللواتي استلمن الطلب يمكنهن التقييم."), style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
    Spacer(Modifier.height(8.dp))
    val liste = if (tout) avis.items else avis.items.take(3)
    liste.forEach { a ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(a.prenom.ifBlank { tr("Cliente", "زبونة") }, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.width(8.dp))
                    CinqEtoiles(a.note, 14.dp)
                }
                if (a.texte.isNotBlank()) Text(a.texte, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
            }
            val photo = vm.api.photoAvis(a.id, a.photo)
            if (photo.isNotBlank()) {
                Spacer(Modifier.width(10.dp))
                AsyncImage(model = photo, contentDescription = tr("Photo de la cliente", "صورة الزبونة"), contentScale = ContentScale.Crop, modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)))
            }
        }
    }
    if (avis.items.size > 3 && !tout) {
        TextButton(onClick = { tout = true }) { Text(tr("Voir les ${avis.items.size} avis", "عرض كل التقييمات (${avis.items.size})"), color = Couleurs.Corail) }
    }
}

@Composable
private fun Formulaire(vm: SwipizyViewModel, produit: ProduitPublic, onGarantie: () -> Unit, onConfirmee: (CommandeConfirmee) -> Unit) {
    val l = LocalLangue.current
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
    fun err(m: String?): String? = if (verifier && m != null) Traduction.message(m, l) else null

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        EnteteProduit(vm, produit)
        AvisClientes(vm, produit)
        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Couleurs.Ligne)
        Spacer(Modifier.height(12.dp))
        Text(tr("Commander", "اطلب الآن"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Quantité", "الكمية"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            BoutonRond(Icons.Rounded.Remove, tr("Moins", "أقل"), actif = quantite > 1) { quantite-- }
            Text("$quantite", style = MaterialTheme.typography.titleLarge, modifier = Modifier.width(48.dp), textAlign = TextAlign.Center)
            BoutonRond(Icons.Rounded.Add, tr("Plus", "أكثر"), actif = quantite < minOf(Saisie.QUANTITE_MAX, produit.stock)) { quantite++ }
        }
        if (eQuantite != null) Text(Traduction.message(eQuantite, l), color = Couleurs.Rouge, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))

        Champ(nom, { nom = it }, tr("Nom et prénom", "الاسم واللقب"), erreur = err(eNom))
        Spacer(Modifier.height(8.dp))
        Champ(
            telephone, { telephone = it }, tr("Téléphone mobile", "رقم الهاتف"), erreur = err(eTel), clavier = KeyboardType.Phone,
            aide = tr("Nous vous appelons pour confirmer.", "سنتصل بك للتأكيد."),
        )
        Spacer(Modifier.height(8.dp))
        ChoixWilaya(wilaya, { wilaya = it.code }, erreur = err(eWilaya), arabe = l == Langue.AR)
        Spacer(Modifier.height(8.dp))
        Champ(commune, { commune = it }, tr("Commune", "البلدية"), erreur = err(eCommune))
        Spacer(Modifier.height(14.dp))

        Text(tr("Livraison", "التوصيل"), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ModeLivraison.entries.forEach { m ->
                val prix = if (m == ModeLivraison.RELAIS) livraison?.relaisDzd else livraison?.domicileDzd
                ChoixMode(
                    titre = if (m == ModeLivraison.RELAIS) tr(m.libelle, "نقطة استلام") else tr(m.libelle, "إلى المنزل"),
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
            if (mode == ModeLivraison.DOMICILE) tr("Adresse (quartier, rue, n°)", "العنوان (الحي، الشارع، الرقم)") else tr("Adresse (facultatif)", "العنوان (اختياري)"),
            erreur = err(eAdresse), lignes = 2,
        )
        Spacer(Modifier.height(8.dp))
        Champ(note, { note = it.take(300) }, tr("Remarque pour le livreur (facultatif)", "ملاحظة لعامل التوصيل (اختياري)"))
        Spacer(Modifier.height(14.dp))

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Couleurs.Surface).padding(16.dp),
        ) {
            LigneTotal(tr("Produit × $quantite", "المنتج × $quantite"), Dinars.format(total.produitsDzd))
            LigneTotal(tr("Livraison", "التوصيل"), if (livraison == null) "—" else Dinars.format(total.livraisonDzd))
            HorizontalDivider(color = Couleurs.Ligne, modifier = Modifier.padding(vertical = 8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tr("À payer à la livraison", "المبلغ عند الاستلام"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(Dinars.format(total.totalDzd), style = MaterialTheme.typography.titleLarge, color = Couleurs.Orange)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onGarantie).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Couleurs.Menthe, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                tr("Garantie SWIPIZY : un problème à la livraison ? Nous trouvons une solution.", "ضمان SWIPIZY: مشكل عند الاستلام؟ نجد لك حلا."),
                style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte,
            )
        }
        Spacer(Modifier.height(10.dp))
        BoutonDegrade(
            tr("Confirmer la commande", "تأكيد الطلب"),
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
            tr("Vous ne payez rien maintenant. Vous payez en espèces à la livraison.", "لا تدفع شيئا الآن. تدفع نقدا عند الاستلام."),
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
        Text(tr("Commande reçue !", "تم استلام طلبك!"), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(6.dp))
        Text(
            tr(
                "Nous vous appelons pour confirmer. Vous payez ${Dinars.format(c.totalDzd)} à la livraison.",
                "سنتصل بك للتأكيد. تدفع ${Dinars.format(c.totalDzd)} عند الاستلام.",
            ),
            style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Couleurs.Surface).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(tr("Code de suivi", "رمز التتبع"), style = MaterialTheme.typography.labelMedium, color = Couleurs.Texte2)
            Text(c.code, style = MaterialTheme.typography.headlineMedium, color = Couleurs.Orange)
        }
        Spacer(Modifier.height(20.dp))
        BoutonDegrade(tr("Suivre ma commande", "تتبع طلبي"), onVoirCommandes, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        BoutonContour(tr("Continuer mes achats", "مواصلة التسوق"), onFermer, modifier = Modifier.fillMaxWidth())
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
