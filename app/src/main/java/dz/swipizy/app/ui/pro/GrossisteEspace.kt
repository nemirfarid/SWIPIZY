package dz.swipizy.app.ui.pro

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeGrossiste
import dz.swipizy.app.data.FichierLocal
import dz.swipizy.app.data.ProduitGrossiste
import dz.swipizy.app.ui.commandes.couleurStatut
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Carte
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Etiquette
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Categorie
import dz.swipizy.core.Dinars
import dz.swipizy.core.Saisie
import dz.swipizy.core.StatutCommande
import dz.swipizy.core.StatutProduit
import dz.swipizy.core.Wilayas

@Composable
fun GrossisteEspace(vm: SwipizyViewModel) {
    var onglet by remember { mutableIntStateOf(0) }
    var deposer by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.chargerGrossiste() }
    if (deposer) {
        DeposerProduit(vm, onFermer = { deposer = false })
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Puce("Mes produits (${vm.mesProduits.size})", onglet == 0, { onglet = 0 })
            val aPreparer = vm.mesCommandes.count { it.statut == StatutCommande.TRANSMISE }
            Puce("Colis à préparer ($aPreparer)", onglet == 1, { onglet = 1 })
        }
        Box(Modifier.weight(1f)) {
            if (onglet == 0) MesProduits(vm, onDeposer = { deposer = true }) else ColisAPreparer(vm)
        }
    }
}

@Composable
private fun MesProduits(vm: SwipizyViewModel, onDeposer: () -> Unit) {
    var video by remember { mutableStateOf<String?>(null) }
    var aModifier by remember { mutableStateOf<ProduitGrossiste?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BoutonDegrade("Déposer un produit", onDeposer, modifier = Modifier.fillMaxWidth(), icone = Icons.Rounded.Add) }
        if (vm.mesProduits.isEmpty()) {
            item {
                EtatVide(
                    Icons.Rounded.Videocam, "Votre premier produit",
                    "Filmez votre produit en vertical (15 à 60 secondes), donnez votre prix de gros et votre stock. Nous fixons le prix de vente et nous trouvons les clientes.",
                )
            }
        }
        items(vm.mesProduits, key = { it.id }) { p ->
            Carte {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Miniature(vm.api.fichier(p.id, p.affiche, "400x0"), onClick = { video = vm.api.fichier(p.id, p.video) })
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.titre, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text("Prix de gros ${Dinars.format(p.prixGrosDzd)} · stock ${p.stock}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                            Spacer(Modifier.height(6.dp))
                            p.statut?.let { Etiquette(it.libelle, couleurProduit(it)) }
                        }
                    }
                    if (p.motif.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(p.motif, style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre)
                    }
                    // Statistiques de la vidéo : ce qui fait vendre, et les colis refusés.
                    p.stats?.let { st ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${st.vues} vues · ${st.favoris} favoris · ${st.partages} partages · ${st.commandes} commandes",
                            style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte,
                        )
                        Text(
                            "${st.livrees} livrées · ${st.retournees} refusées" +
                                (if (st.nbAvis > 0) " · note ${dz.swipizy.core.Notes.texte(st.noteX10)}/5 (${st.nbAvis} avis)" else ""),
                            style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BoutonContour("Stock et prix", { aModifier = p }, Modifier.weight(1f))
                        if (p.statut == StatutProduit.RETIRE) {
                            BoutonContour("Remettre en vente", { vm.modifierProduit(p.id, statut = "A_PRIXER") }, Modifier.weight(1f), couleur = Couleurs.Menthe)
                        } else {
                            BoutonContour("Retirer", { vm.modifierProduit(p.id, statut = "RETIRE") }, Modifier.weight(1f), couleur = Couleurs.Rouge)
                        }
                    }
                }
            }
        }
    }
    video?.let { DialogueVideo(it, onFermer = { video = null }) }
    aModifier?.let { p -> DialogueStock(p, onFermer = { aModifier = null }) { stock, prix -> vm.modifierProduit(p.id, stock = stock, prixGros = prix); aModifier = null } }
}

@Composable
private fun DialogueStock(p: ProduitGrossiste, onFermer: () -> Unit, onValider: (Int, Int) -> Unit) {
    var stock by remember { mutableStateOf(p.stock.toString()) }
    var prix by remember { mutableStateOf(p.prixGrosDzd.toString()) }
    val eStock = if (Saisie.montant(stock) == null) "Nombre de pièces." else null
    val ePrix = Saisie.erreurPrix(prix)
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Couleurs.Surface,
        title = { Text(p.titre) },
        text = {
            Column {
                Champ(stock, { stock = it }, "Stock (pièces)", erreur = eStock, clavier = KeyboardType.Number)
                Spacer(Modifier.height(8.dp))
                Champ(prix, { prix = it }, "Prix de gros (DA)", erreur = ePrix, clavier = KeyboardType.Number, aide = "Le prix de vente est recalculé.")
            }
        },
        confirmButton = {
            TextButton(enabled = eStock == null && ePrix == null, onClick = { onValider(Saisie.montant(stock) ?: 0, Saisie.montant(prix) ?: 0) }) {
                Text("Enregistrer", color = Couleurs.Corail)
            }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler", color = Couleurs.Texte2) } },
    )
}

@Composable
private fun ColisAPreparer(vm: SwipizyViewModel) {
    if (vm.mesCommandes.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EtatVide(Icons.Rounded.Inventory2, "Pas encore de colis", "Les commandes confirmées par téléphone apparaissent ici, prêtes à préparer.")
        }
        return
    }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(vm.mesCommandes, key = { it.id }) { c -> CarteColis(c) { vm.colisRemis(c.id) } }
    }
}

@Composable
private fun CarteColis(c: CommandeGrossiste, onRemis: () -> Unit) {
    Carte {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${c.quantite} × ${c.titreProduit}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Colis ${c.code} · ${Wilayas.parCode(c.wilayaCode)?.nomFr ?: "wilaya ${c.wilayaCode}"}",
                        style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                    )
                }
                Text(Dinars.format(c.duAuGrossisteDzd), style = MaterialTheme.typography.titleMedium, color = Couleurs.Menthe)
            }
            Spacer(Modifier.height(8.dp))
            c.statut?.let { Etiquette(it.libelle, couleurStatut(it)) }
            if (c.statut == StatutCommande.TRANSMISE) {
                Spacer(Modifier.height(10.dp))
                Text("Écrivez le code ${c.code} sur le colis et remettez-le au livreur de SWIPIZY.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                Spacer(Modifier.height(10.dp))
                BoutonDegrade("Colis remis au livreur", onRemis, modifier = Modifier.fillMaxWidth(), icone = Icons.Rounded.LocalShipping, hauteur = 48.dp)
            }
        }
    }
}

@Composable
private fun DeposerProduit(vm: SwipizyViewModel, onFermer: () -> Unit) {
    val contexte = LocalContext.current
    var titre by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var categorie by remember { mutableStateOf<Categorie?>(null) }
    var prix by remember { mutableStateOf("") }
    var stock by remember { mutableStateOf("") }
    var video by remember { mutableStateOf<Uri?>(null) }
    var affiche by remember { mutableStateOf<Uri?>(null) }
    var verifier by remember { mutableStateOf(false) }

    val choixVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) video = uri }
    val choixAffiche = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) affiche = uri }

    val eTitre = if (titre.trim().length !in 3..90) "Nom du produit (3 à 90 lettres)." else null
    val eCategorie = if (categorie == null) "Choisissez une catégorie." else null
    val ePrix = Saisie.erreurPrix(prix)
    val eStock = if ((Saisie.montant(stock) ?: 0) <= 0) "Nombre de pièces disponibles." else null
    val eVideo = if (video == null) "Ajoutez la vidéo du produit." else null
    val valide = listOf(eTitre, eCategorie, ePrix, eStock, eVideo).all { it == null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onFermer) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Retour", tint = Couleurs.Texte) }
            Text("Déposer un produit", style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(12.dp))
        ZoneFichier(
            icone = Icons.Rounded.Videocam,
            titre = if (video == null) "Choisir la vidéo" else "Vidéo choisie ✓",
            texte = "Verticale, 15 à 60 secondes, 60 Mo au plus. Montrez le produit en vrai.",
            choisi = video != null,
            erreur = if (verifier) eVideo else null,
        ) { choixVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
        Spacer(Modifier.height(10.dp))
        ZoneFichier(
            icone = Icons.Rounded.Image,
            titre = if (affiche == null) "Photo de couverture (facultatif)" else "Photo choisie ✓",
            texte = "S'affiche pendant le chargement de la vidéo.",
            choisi = affiche != null,
            erreur = null,
        ) { choixAffiche.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        Spacer(Modifier.height(14.dp))
        Champ(titre, { titre = it.take(90) }, "Nom du produit", erreur = if (verifier) eTitre else null)
        Spacer(Modifier.height(8.dp))
        Champ(description, { description = it.take(1200) }, "Description (taille, matière, couleurs…)", lignes = 3)
        Spacer(Modifier.height(12.dp))
        Text("Catégorie", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(Categorie.entries.toList()) { c -> Puce(c.libelle, categorie == c, { categorie = c }) }
        }
        if (verifier && eCategorie != null) Text(eCategorie, color = Couleurs.Rouge, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Champ(prix, { prix = it }, "Prix de gros (DA)", Modifier.weight(1f), erreur = if (verifier) ePrix else null, clavier = KeyboardType.Number)
            Champ(stock, { stock = it }, "Stock", Modifier.weight(1f), erreur = if (verifier) eStock else null, clavier = KeyboardType.Number)
        }
        Text(
            "Votre prix de gros reste confidentiel : les clientes ne voient que le prix de vente fixé par SWIPIZY.",
            style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
        )
        Spacer(Modifier.height(18.dp))
        BoutonDegrade(
            if (vm.envoiProduit) "Envoi de la vidéo…" else "Envoyer le produit",
            onClick = {
                verifier = true
                val v = video
                val cat = categorie
                if (valide && v != null && cat != null) {
                    val resolver = contexte.contentResolver
                    vm.deposerProduit(
                        titre = titre, description = description, categorie = cat,
                        prixGros = Saisie.montant(prix) ?: 0, stock = Saisie.montant(stock) ?: 0,
                        video = FichierLocal.depuis(resolver, v, "video.mp4", "video/mp4"),
                        affiche = affiche?.let { FichierLocal.depuis(resolver, it, "affiche.jpg", "image/jpeg") },
                        ok = onFermer,
                    )
                }
            },
            enCours = vm.envoiProduit,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ZoneFichier(
    icone: androidx.compose.ui.graphics.vector.ImageVector, titre: String, texte: String,
    choisi: Boolean, erreur: String?, onClick: () -> Unit,
) {
    val forme = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(forme)
            .background(if (choisi) Couleurs.Menthe.copy(alpha = 0.10f) else Couleurs.Surface)
            .border(1.dp, if (erreur != null) Couleurs.Rouge else if (choisi) Couleurs.Menthe else Couleurs.Ligne, forme)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Couleurs.Degrade), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = null, tint = Color.White)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(titre, style = MaterialTheme.typography.titleSmall)
            Text(erreur ?: texte, style = MaterialTheme.typography.bodySmall, color = if (erreur != null) Couleurs.Rouge else Couleurs.Texte2)
        }
    }
}

@Composable
fun Miniature(url: String, onClick: () -> Unit) {
    Box(
        Modifier.size(width = 64.dp, height = 86.dp).clip(RoundedCornerShape(12.dp)).background(Couleurs.Surface2).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNotBlank()) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Icon(Icons.Rounded.PlayCircle, contentDescription = "Voir la vidéo", tint = Color.White)
    }
}

fun couleurProduit(s: StatutProduit): Color = when (s) {
    StatutProduit.A_PRIXER -> Couleurs.Ambre
    StatutProduit.PUBLIE -> Couleurs.Menthe
    StatutProduit.MARGE_TROP_FAIBLE -> Couleurs.Orange
    StatutProduit.REFUSE -> Couleurs.Rouge
    StatutProduit.RETIRE -> Couleurs.Texte2
}
