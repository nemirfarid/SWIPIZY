package dz.swipizy.app.ui.pro

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PriceCheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.CommandeGerant
import dz.swipizy.app.data.Grossiste
import dz.swipizy.app.data.ProduitGerant
import dz.swipizy.app.data.Reglages
import dz.swipizy.app.ui.commandes.couleurStatut
import dz.swipizy.app.ui.components.BoutonContour
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.Carte
import dz.swipizy.app.ui.components.Champ
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Etiquette
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Dinars
import dz.swipizy.core.MotifReclamation
import dz.swipizy.core.Notes
import dz.swipizy.app.data.ReclamationGerant
import dz.swipizy.app.ui.components.CinqEtoiles
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.RateReview
import androidx.compose.material.icons.rounded.VerifiedUser
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import dz.swipizy.core.ModeLivraison
import dz.swipizy.core.Saisie
import dz.swipizy.core.StatutCommande
import dz.swipizy.core.StatutGrossiste
import dz.swipizy.core.StatutProduit
import dz.swipizy.core.Wilayas

/** Espace du gérant : prix à relever, commandes à suivre, grossistes à valider, réglages. */
@Composable
fun GerantEspace(vm: SwipizyViewModel) {
    var onglet by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val noms = listOf("Produits", "Commandes", "Avis", "Garantie", "Grossistes", "Réglages")
            items(noms.size) { i -> Puce(noms[i], onglet == i, { onglet = i }) }
        }
        if (vm.chargementPro) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Couleurs.Corail, strokeWidth = 2.dp, modifier = Modifier.padding(4.dp).height(18.dp).width(18.dp))
            }
        }
        Box(Modifier.weight(1f)) {
            when (onglet) {
                0 -> ProduitsGerant(vm)
                1 -> CommandesGerant(vm)
                2 -> AvisGerantListe(vm)
                3 -> ReclamationsGerant(vm)
                4 -> GrossistesGerant(vm)
                else -> ReglagesGerant(vm)
            }
        }
    }
}

@Composable
private fun ProduitsGerant(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerProduitsGerant() }
    var video by remember { mutableStateOf<String?>(null) }
    var aPrixer by remember { mutableStateOf<ProduitGerant?>(null) }
    var aRefuser by remember { mutableStateOf<ProduitGerant?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Puce("À vérifier", vm.filtreProduitsGerant == "A_PRIXER", { vm.chargerProduitsGerant("A_PRIXER") }) }
                item { Puce("En vente", vm.filtreProduitsGerant == "PUBLIE", { vm.chargerProduitsGerant("PUBLIE") }) }
                item { Puce("Prix à revoir", vm.filtreProduitsGerant == "MARGE_TROP_FAIBLE", { vm.chargerProduitsGerant("MARGE_TROP_FAIBLE") }) }
                item { Puce("Refusés", vm.filtreProduitsGerant == "REFUSE", { vm.chargerProduitsGerant("REFUSE") }) }
                item { Puce("Tous", vm.filtreProduitsGerant == null, { vm.chargerProduitsGerant(null) }) }
            }
        }
        if (vm.produitsGerant.isEmpty()) {
            item { EtatVide(Icons.Rounded.PriceCheck, "Rien ici", "Les produits déposés par les grossistes arrivent dans « À vérifier ».") }
        }
        items(vm.produitsGerant, key = { it.base.id }) { p ->
            Carte {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Miniature(vm.api.fichier(p.base.id, p.base.affiche, "400x0"), onClick = { video = vm.api.fichier(p.base.id, p.base.video) })
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.base.titre, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                            Text("${p.grossisteNom} · ${p.grossisteTelephone}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                            Text("Gros ${Dinars.format(p.base.prixGrosDzd)} · stock ${p.base.stock}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                            Spacer(Modifier.height(4.dp))
                            p.base.statut?.let { Etiquette(it.libelle, couleurProduit(it)) }
                        }
                    }
                    if (p.prixDetailDzd > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Vendu ${Dinars.format(p.prixDetailDzd)} · marge ${Dinars.format(p.margeDzd)} · relevés ${p.prixMarche.joinToString(" / ") { Dinars.format(it) }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (p.base.statut == StatutProduit.PUBLIE) Couleurs.Menthe else Couleurs.Ambre,
                        )
                    }
                    if (p.base.motif.isNotBlank()) Text(p.base.motif, style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre)
                    if (p.base.statut != StatutProduit.RETIRE) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BoutonDegrade("Relever les prix", { aPrixer = p }, Modifier.weight(1f), hauteur = 46.dp)
                            BoutonContour("Refuser", { aRefuser = p }, Modifier.weight(1f), couleur = Couleurs.Rouge)
                        }
                    }
                }
            }
        }
    }
    video?.let { DialogueVideo(it, onFermer = { video = null }) }
    aPrixer?.let { p -> DialoguePrix(vm, p, onFermer = { aPrixer = null }) }
    aRefuser?.let { p -> DialogueRefus(p.base.titre, onFermer = { aRefuser = null }) { motif -> vm.refuser(p.base.id, motif) { aRefuser = null } } }
}

@Composable
private fun DialoguePrix(vm: SwipizyViewModel, p: ProduitGerant, onFermer: () -> Unit) {
    val existants = p.prixMarche.map { if (it > 0) it.toString() else "" } + listOf("", "", "")
    var p1 by remember { mutableStateOf(existants[0]) }
    var p2 by remember { mutableStateOf(existants[1]) }
    var p3 by remember { mutableStateOf(existants[2]) }
    var sources by remember { mutableStateOf(p.sourcesMarche) }
    var titreAr by remember { mutableStateOf(p.base.titreAr) }
    var descriptionAr by remember { mutableStateOf(p.base.descriptionAr) }
    var motsCles by remember { mutableStateOf(p.motsCles) }
    val valeurs = listOf(p1, p2, p3).map { Saisie.montant(it) }
    val valide = valeurs.all { it != null && it > 0 }
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Couleurs.Surface,
        title = { Text("Prix en boutique") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).imePadding()) {
                Text(
                    "Relevez le prix de détail du même modèle dans 3 boutiques. Le serveur affiche le plus bas moins l'écart, et publie s'il reste la marge minimum.",
                    style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                )
                Spacer(Modifier.height(10.dp))
                Champ(p1, { p1 = it }, "Boutique 1 (DA)", clavier = KeyboardType.Number)
                Champ(p2, { p2 = it }, "Boutique 2 (DA)", clavier = KeyboardType.Number)
                Champ(p3, { p3 = it }, "Boutique 3 (DA)", clavier = KeyboardType.Number)
                Champ(sources, { sources = it.take(600) }, "Où (Ouedkniss, boutique…)", lignes = 2)
                Spacer(Modifier.height(8.dp))
                Text("Pour les clientes arabophones et la recherche (facultatif) :", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                Champ(titreAr, { titreAr = it.take(90) }, "Titre en arabe")
                Champ(descriptionAr, { descriptionAr = it.take(1200) }, "Description en arabe", lignes = 2)
                Champ(motsCles, { motsCles = it.take(300) }, "Mots-clés (darija, autres noms)", aide = "Exemple : khallat, blender, ماكينة")
            }
        },
        confirmButton = {
            TextButton(enabled = valide && !vm.chargementPro, onClick = {
                vm.prixer(p.base.id, valeurs.map { it ?: 0 }, sources, titreAr, descriptionAr, motsCles, onFermer)
            }) { Text("Calculer et publier", color = Couleurs.Corail) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler", color = Couleurs.Texte2) } },
    )
}

@Composable
private fun DialogueRefus(titre: String, onFermer: () -> Unit, onRefuser: (String) -> Unit) {
    var motif by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onFermer,
        containerColor = Couleurs.Surface,
        title = { Text("Refuser « $titre »") },
        text = { Champ(motif, { motif = it.take(300) }, "Motif (le grossiste le verra)", lignes = 2) },
        confirmButton = {
            TextButton(enabled = motif.trim().length >= 3, onClick = { onRefuser(motif) }) { Text("Refuser", color = Couleurs.Rouge) }
        },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler", color = Couleurs.Texte2) } },
    )
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CommandesGerant(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerCommandesGerant() }
    val contexte = LocalContext.current
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Puce("Toutes", vm.filtreCommandesGerant == null, { vm.chargerCommandesGerant(null) }) }
                items(StatutCommande.entries.toList()) { s ->
                    Puce(s.libelle, vm.filtreCommandesGerant == s.name, { vm.chargerCommandesGerant(s.name) })
                }
            }
        }
        if (vm.commandesGerant.isEmpty()) {
            item { EtatVide(Icons.Rounded.Inventory2, "Aucune commande", "Les commandes des clientes arrivent ici. Appelez chaque cliente avant de confirmer.") }
        }
        items(vm.commandesGerant, key = { it.id }) { c ->
            CarteCommandeGerant(
                c,
                onAppeler = {
                    vm.noterAppel(c.id)
                    contexte.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.telephone)))
                },
                onWhatsApp = {
                    val texte = "Bonjour ${c.nom}, c'est SWIPIZY. Vous avez commandé ${c.quantite} × ${c.titreProduit} " +
                        "(${Dinars.format(c.totalDzd)} à payer à la livraison, code ${c.code}). Pouvez-vous confirmer votre commande ?"
                    Notes.lienWhatsApp(c.telephone, texte)?.let { lien ->
                        vm.noterAppel(c.id)
                        runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(lien))) }
                    }
                },
            ) { s -> vm.changerStatut(c.id, s.name) }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CarteCommandeGerant(c: CommandeGerant, onAppeler: () -> Unit, onWhatsApp: () -> Unit, onStatut: (StatutCommande) -> Unit) {
    Carte {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${c.quantite} × ${c.titreProduit}", style = MaterialTheme.typography.titleMedium)
                    Text("Code ${c.code}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                }
                c.statut?.let { Etiquette(it.libelle, couleurStatut(it)) }
            }
            HorizontalDivider(color = Couleurs.Ligne, modifier = Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.nom, style = MaterialTheme.typography.titleSmall)
                    Text(c.telephone, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
                }
                IconButton(onClick = onWhatsApp) { Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Écrire sur WhatsApp", tint = Couleurs.Menthe) }
                IconButton(onClick = onAppeler) { Icon(Icons.Rounded.Call, contentDescription = "Appeler la cliente", tint = Couleurs.Menthe) }
            }
            // Anti-refus : historique du numéro et nombre d'essais d'appel.
            val h = c.historique
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (c.aRisque) {
                    Etiquette("À risque", Couleurs.Rouge)
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    "Ce numéro : ${h.livrees} livrée(s), ${h.retournees} refusée(s), ${h.annulees} annulée(s)",
                    style = MaterialTheme.typography.bodySmall, color = if (c.aRisque) Couleurs.Rouge else Couleurs.Texte2,
                )
            }
            if (c.tentativesAppel > 0) {
                Text(
                    "${c.tentativesAppel} essai(s) d'appel, dernier le ${c.dernierAppel.take(16).replace('T', ' ')}",
                    style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre,
                )
            }
            val wilaya = Wilayas.parCode(c.wilayaCode)?.libelle ?: "Wilaya ${c.wilayaCode}"
            val mode = if (c.modeLivraison == ModeLivraison.RELAIS.code) ModeLivraison.RELAIS.libelle else ModeLivraison.DOMICILE.libelle
            Text("$wilaya · ${c.commune} · $mode", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
            if (c.adresse.isNotBlank()) Text(c.adresse, style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
            if (c.note.isNotBlank()) Text("« ${c.note} »", style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre)
            Spacer(Modifier.height(8.dp))
            Text(
                "À encaisser ${Dinars.format(c.totalDzd)} (dont livraison ${Dinars.format(c.livraisonDzd)}) · dû au grossiste ${Dinars.format(c.duAuGrossisteDzd)}",
                style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte,
            )
            val suivantes = c.statut?.suivantesGerant ?: emptyList()
            if (suivantes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    suivantes.forEach { s ->
                        if (s == StatutCommande.ANNULEE || s == StatutCommande.RETOURNEE) {
                            BoutonContour(s.action, { onStatut(s) }, couleur = Couleurs.Rouge)
                        } else {
                            BoutonDegrade(s.action, { onStatut(s) }, hauteur = 46.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GrossistesGerant(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerGrossistes() }
    var aRefuser by remember { mutableStateOf<Grossiste?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (vm.grossistes.isEmpty()) {
            item { EtatVide(Icons.Rounded.Groups, "Aucun grossiste", "Les demandes faites dans l'appli (onglet Pro, Devenir grossiste) arrivent ici.") }
        }
        items(vm.grossistes, key = { it.id }) { g ->
            Carte {
                Column {
                    Text(g.entreprise.ifBlank { g.nom }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${g.nom} · ${g.telephone} · ${Wilayas.parCode(g.wilayaCode)?.nomFr ?: ""}",
                        style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2,
                    )
                    Text(g.email, style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                    Spacer(Modifier.height(6.dp))
                    g.statut?.let {
                        Etiquette(it.libelle, when (it) {
                            StatutGrossiste.VALIDE -> Couleurs.Menthe
                            StatutGrossiste.EN_ATTENTE -> Couleurs.Ambre
                            StatutGrossiste.REFUSE -> Couleurs.Rouge
                        })
                    }
                    if (g.statut == StatutGrossiste.VALIDE) {
                        Spacer(Modifier.height(10.dp))
                        if (g.verifie) {
                            Etiquette("Badge vérifié", Couleurs.Bleu)
                            Spacer(Modifier.height(6.dp))
                            BoutonContour("Retirer le badge", { vm.verifierGrossiste(g.id, false) }, couleur = Couleurs.Rouge)
                        } else {
                            Text("Donnez le badge après avoir vu le registre de commerce et une vidéo du stock.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                            Spacer(Modifier.height(6.dp))
                            BoutonDegrade("Donner le badge vérifié", { vm.verifierGrossiste(g.id, true) }, hauteur = 46.dp)
                        }
                    }
                    if (g.statut != StatutGrossiste.VALIDE) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BoutonDegrade("Valider", { vm.decision(g.id, true) }, Modifier.weight(1f), hauteur = 46.dp)
                            if (g.statut == StatutGrossiste.EN_ATTENTE) {
                                BoutonContour("Refuser", { aRefuser = g }, Modifier.weight(1f), couleur = Couleurs.Rouge)
                            }
                        }
                    }
                }
            }
        }
    }
    aRefuser?.let { g -> DialogueRefus(g.entreprise.ifBlank { g.nom }, onFermer = { aRefuser = null }) { motif -> vm.decision(g.id, false, motif); aRefuser = null } }
}

@Composable
private fun ReglagesGerant(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerReglages() }
    val r = vm.reglages ?: return
    var ecart by remember(r) { mutableStateOf(r.ecartDzd.toString()) }
    var arrondi by remember(r) { mutableStateOf(r.arrondiDzd.toString()) }
    var marge by remember(r) { mutableStateOf(r.margeMinDzd.toString()) }
    var taux by remember(r) { mutableStateOf(r.tauxRefusPct.toString()) }
    var retour by remember(r) { mutableStateOf(r.fraisRetourDzd.toString()) }
    var domicile by remember(r) { mutableStateOf(r.livraisonDomicileDzd.toString()) }
    var relais by remember(r) { mutableStateOf(r.livraisonRelaisDzd.toString()) }
    var delai by remember(r) { mutableStateOf(r.delaiReclamationJours.toString()) }
    val valeurs = listOf(ecart, arrondi, marge, taux, retour, domicile, relais, delai).map { Saisie.montant(it) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp)) {
        Carte {
            Column {
                Text("Prix de vente", style = MaterialTheme.typography.titleMedium)
                Text("Prix affiché = plus bas des 3 boutiques − écart, arrondi vers le bas.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                Spacer(Modifier.height(8.dp))
                Champ(ecart, { ecart = it }, "Écart sous le plus bas (DA)", clavier = KeyboardType.Number)
                Champ(arrondi, { arrondi = it }, "Arrondi (DA)", clavier = KeyboardType.Number)
                Champ(marge, { marge = it }, "Marge minimum (DA)", clavier = KeyboardType.Number)
            }
        }
        Spacer(Modifier.height(12.dp))
        Carte {
            Column {
                Text("Colis refusés et livraison", style = MaterialTheme.typography.titleMedium)
                Text("Chiffres d'exemple au départ : mettez ceux de votre livreur.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre)
                Spacer(Modifier.height(8.dp))
                Champ(taux, { taux = it }, "Colis refusés (%)", clavier = KeyboardType.Number)
                Champ(retour, { retour = it }, "Frais d'un retour (DA)", clavier = KeyboardType.Number)
                Champ(domicile, { domicile = it }, "Livraison à domicile (DA)", clavier = KeyboardType.Number)
                Champ(relais, { relais = it }, "Livraison en point relais (DA)", clavier = KeyboardType.Number)
            }
        }
        Spacer(Modifier.height(12.dp))
        Carte {
            Column {
                Text("Garantie SWIPIZY", style = MaterialTheme.typography.titleMedium)
                Text("Nombre de jours après la livraison pour signaler un problème (1 à 30).", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                Champ(delai, { delai = it }, "Délai (jours)", clavier = KeyboardType.Number)
            }
        }
        Spacer(Modifier.height(16.dp))
        BoutonDegrade(
            "Enregistrer",
            onClick = {
                val v = valeurs.map { it ?: 0 }
                vm.sauverReglages(Reglages(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7]))
            },
            actif = valeurs.all { it != null },
            enCours = vm.chargementPro,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** Avis des clientes à publier ou refuser (un avis négatif honnête reste publié). */
@Composable
private fun AvisGerantListe(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerAvisGerant() }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Puce("À vérifier", vm.filtreAvis == "EN_ATTENTE", { vm.chargerAvisGerant("EN_ATTENTE") }) }
                item { Puce("Publiés", vm.filtreAvis == "PUBLIE", { vm.chargerAvisGerant("PUBLIE") }) }
                item { Puce("Refusés", vm.filtreAvis == "REFUSE", { vm.chargerAvisGerant("REFUSE") }) }
            }
        }
        if (vm.avisGerant.isEmpty()) {
            item { EtatVide(Icons.Rounded.RateReview, "Aucun avis", "Les clientes livrées donnent leur avis depuis « Commandes ». Publiez-les ici.") }
        }
        items(vm.avisGerant, key = { it.avis.id }) { a ->
            Carte {
                Column {
                    Text(a.titreProduit, style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(a.avis.prenom, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.width(8.dp))
                        CinqEtoiles(a.avis.note, 16.dp)
                    }
                    if (a.avis.texte.isNotBlank()) Text(a.avis.texte, style = MaterialTheme.typography.bodyMedium, color = Couleurs.Texte2)
                    val photo = vm.api.photoAvis(a.avis.id, a.avis.photo)
                    if (photo.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        AsyncImage(model = photo, contentDescription = "Photo de la cliente", contentScale = ContentScale.Crop, modifier = Modifier.size(120.dp).clip(RoundedCornerShape(12.dp)))
                    }
                    if (a.statut == "EN_ATTENTE") {
                        Spacer(Modifier.height(10.dp))
                        Text("Publiez aussi les avis négatifs honnêtes : refusez seulement insultes, numéros ou publicité.", style = MaterialTheme.typography.bodySmall, color = Couleurs.Ambre)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BoutonDegrade("Publier", { vm.decisionAvis(a.avis.id, true) }, Modifier.weight(1f), hauteur = 46.dp)
                            BoutonContour("Refuser", { vm.decisionAvis(a.avis.id, false) }, Modifier.weight(1f), couleur = Couleurs.Rouge)
                        }
                    }
                }
            }
        }
    }
}

/** Garantie SWIPIZY : problèmes signalés après livraison, avec la commande et la cliente à rappeler. */
@Composable
private fun ReclamationsGerant(vm: SwipizyViewModel) {
    LaunchedEffect(Unit) { vm.chargerReclamations() }
    val contexte = LocalContext.current
    var reponsePour by remember { mutableStateOf<Pair<ReclamationGerant, Boolean>?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Puce("Ouvertes", vm.filtreReclamations == "OUVERTE", { vm.chargerReclamations("OUVERTE") }) }
                item { Puce("Acceptées", vm.filtreReclamations == "ACCEPTEE", { vm.chargerReclamations("ACCEPTEE") }) }
                item { Puce("Refusées", vm.filtreReclamations == "REFUSEE", { vm.chargerReclamations("REFUSEE") }) }
                item { Puce("Toutes", vm.filtreReclamations == null, { vm.chargerReclamations(null) }) }
            }
        }
        if (vm.reclamations.isEmpty()) {
            item { EtatVide(Icons.Rounded.VerifiedUser, "Aucun problème signalé", "Les clientes signalent un colis abîmé, différent ou incomplet depuis « Commandes ».") }
        }
        items(vm.reclamations, key = { it.id }) { r ->
            val motif = runCatching { MotifReclamation.valueOf(r.motif).libelle }.getOrDefault(r.motif)
            Carte {
                Column {
                    Text(motif, style = MaterialTheme.typography.titleMedium, color = Couleurs.Ambre)
                    r.commande?.let { c ->
                        Text("${c.quantite} × ${c.titreProduit} · code ${c.code}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                        Text("${c.nom} · ${c.telephone}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Texte2)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("« ${r.texte} »", style = MaterialTheme.typography.bodyMedium)
                    if (r.photo.isNotBlank()) {
                        TextButton(onClick = {
                            vm.ouvrirPhotoReclamation(r) { url -> runCatching { contexte.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                        }) { Text("Voir la photo", color = Couleurs.Corail) }
                    }
                    if (r.reponse.isNotBlank()) Text("Réponse : ${r.reponse}", style = MaterialTheme.typography.bodySmall, color = Couleurs.Menthe)
                    if (r.statut == "OUVERTE") {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            r.commande?.let { c ->
                                IconButton(onClick = { contexte.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.telephone))) }) {
                                    Icon(Icons.Rounded.Call, contentDescription = "Appeler la cliente", tint = Couleurs.Menthe)
                                }
                            }
                            BoutonDegrade("Accepter", { reponsePour = r to true }, Modifier.weight(1f), hauteur = 46.dp)
                            BoutonContour("Refuser", { reponsePour = r to false }, Modifier.weight(1f), couleur = Couleurs.Rouge)
                        }
                    }
                }
            }
        }
    }
    reponsePour?.let { (r, accepter) ->
        var reponse by remember(r.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reponsePour = null },
            containerColor = Couleurs.Surface,
            title = { Text(if (accepter) "Solution proposée" else "Pourquoi refuser ?") },
            text = {
                Champ(
                    reponse, { reponse = it.take(600) },
                    if (accepter) "Ex. : échange gratuit envoyé demain" else "Ex. : le produit est conforme à la vidéo",
                    lignes = 2, aide = "La cliente voit cette réponse dans son suivi.",
                )
            },
            confirmButton = {
                TextButton(enabled = reponse.trim().length >= 3 && !vm.chargementPro, onClick = {
                    vm.decisionReclamation(r.id, accepter, reponse) { reponsePour = null }
                }) { Text("Enregistrer", color = Couleurs.Corail) }
            },
            dismissButton = { TextButton(onClick = { reponsePour = null }) { Text("Annuler", color = Couleurs.Texte2) } },
        )
    }
}
