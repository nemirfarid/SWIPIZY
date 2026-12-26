package dz.swipizy.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import dz.swipizy.app.alertes.Alertes
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.accueil.ChoixLangueEcran
import dz.swipizy.app.ui.accueil.GarantieDialogue
import dz.swipizy.app.ui.commandes.MesCommandesEcran
import dz.swipizy.app.ui.decouvrir.AchatFeuille
import dz.swipizy.app.ui.decouvrir.ActionsFil
import dz.swipizy.app.ui.decouvrir.DecouvrirEcran
import dz.swipizy.app.ui.decouvrir.LecteurPlein
import dz.swipizy.app.ui.favoris.FavorisEcran
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.Traduction
import dz.swipizy.app.ui.i18n.t
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.pro.ProEcran
import dz.swipizy.app.ui.recherche.RechercheEcran
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.app.ui.theme.SwipizyTheme
import dz.swipizy.app.ui.vitrine.VitrineEcran
import dz.swipizy.core.Dinars

class MainActivity : ComponentActivity() {
    /** Produit ouvert depuis un lien partagé (swipizy://produit/ID), en attente d'affichage. */
    private var lienProduit by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        lienProduit = produitDuLien(intent)
        Alertes.programmer(this)
        setContent {
            SwipizyTheme { SwipizyApp(lienProduit, onLienVu = { lienProduit = null }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        produitDuLien(intent)?.let { lienProduit = it }
    }

    private fun produitDuLien(i: Intent?): String? {
        val d = i?.data ?: return null
        if (d.scheme != "swipizy" || d.host != "produit") return null
        return d.pathSegments.firstOrNull()?.takeIf { Regex("^[a-z0-9]{15}$").matches(it) }
    }
}

private enum class Onglet { DECOUVRIR, FAVORIS, COMMANDES, PRO }

/** Fil plein écran ouvert depuis la recherche, les favoris ou une vitrine. */
private class FilOuvert(val produits: List<ProduitPublic>, val depart: Int)

@Composable
fun SwipizyApp(lienProduit: String?, onLienVu: () -> Unit, vm: SwipizyViewModel = viewModel()) {
    val langue = vm.langue
    if (langue == null) {
        ChoixLangueEcran { vm.choisirLangue(it) }
        return
    }
    CompositionLocalProvider(
        LocalLangue provides langue,
        LocalLayoutDirection provides if (langue == Langue.AR) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        Contenu(vm, langue, lienProduit, onLienVu)
    }
}

@Composable
private fun Contenu(vm: SwipizyViewModel, langue: Langue, lienProduit: String?, onLienVu: () -> Unit) {
    val contexte = LocalContext.current
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    var achat by remember { mutableStateOf<ProduitPublic?>(null) }
    var serveurDemande by remember { mutableStateOf(false) }
    var recherche by remember { mutableStateOf(false) }
    var filOuvert by remember { mutableStateOf<FilOuvert?>(null) }
    var garantie by remember { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }

    // Autorisation des notifications (Android 13 et plus), demandée une fois, au bon moment.
    val demandeAlertes = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val demanderAlertes = {
        if (Build.VERSION.SDK_INT >= 33 && !Alertes.autorisees(contexte) && vm.premiereDemandeAlertes()) {
            demandeAlertes.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val partager: (ProduitPublic) -> Unit = { p ->
        val lien = vm.api.lienPartage(p.id)
        val texte = langue.t(
            "${p.titre} à ${Dinars.format(p.prixDetailDzd)} sur SWIPIZY, paiement à la livraison : $lien",
            "${p.titreEn(true)} بـ ${Dinars.format(p.prixDetailDzd)} على SWIPIZY، الدفع عند الاستلام: $lien",
        )
        val envoi = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texte)
        contexte.startActivity(Intent.createChooser(envoi, langue.t("Partager", "مشاركة")))
        vm.partage(p.id)
    }
    val actions = ActionsFil(
        onAcheter = { achat = it },
        onVendeur = { vm.ouvrirVitrine(it) },
        onPartager = partager,
        onFavori = { p -> if (vm.basculerFavori(p)) demanderAlertes() },
    )

    LaunchedEffect(vm.message) {
        val m = vm.message ?: return@LaunchedEffect
        messages.showSnackbar(Traduction.message(m, langue))
        vm.messageVu()
    }
    LaunchedEffect(lienProduit) {
        val id = lienProduit ?: return@LaunchedEffect
        vm.ouvrirProduitPartage(id)
        onLienVu()
    }
    LaunchedEffect(vm.produitOuvert) {
        val p = vm.produitOuvert ?: return@LaunchedEffect
        filOuvert = FilOuvert(listOf(p), 0)
        vm.produitOuvert = null
    }
    BackHandler(enabled = onglet != 0) { onglet = 0 }

    Scaffold(
        containerColor = Couleurs.Nuit,
        snackbarHost = { SnackbarHost(messages) },
        bottomBar = {
            NavigationBar(containerColor = Couleurs.Nuit, tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                Onglet.entries.forEachIndexed { i, o ->
                    NavigationBarItem(
                        selected = onglet == i,
                        onClick = { onglet = i },
                        icon = {
                            Icon(
                                when (o) {
                                    Onglet.DECOUVRIR -> Icons.Rounded.PlayCircle
                                    Onglet.FAVORIS -> Icons.Rounded.Favorite
                                    Onglet.COMMANDES -> Icons.Rounded.ReceiptLong
                                    Onglet.PRO -> Icons.Rounded.Storefront
                                },
                                contentDescription = null,
                            )
                        },
                        label = {
                            Text(
                                when (o) {
                                    Onglet.DECOUVRIR -> tr("Découvrir", "اكتشف")
                                    Onglet.FAVORIS -> tr("Favoris", "المفضلة")
                                    Onglet.COMMANDES -> tr("Commandes", "طلباتي")
                                    Onglet.PRO -> tr("Pro", "المحترفون")
                                },
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White,
                            selectedTextColor = Color.White,
                            indicatorColor = Couleurs.Corail,
                            unselectedIconColor = Couleurs.Texte2,
                            unselectedTextColor = Couleurs.Texte2,
                        ),
                    )
                }
            }
        },
    ) { marges ->
        Box(Modifier.fillMaxSize().padding(bottom = marges.calculateBottomPadding())) {
            when (Onglet.entries[onglet]) {
                Onglet.DECOUVRIR -> DecouvrirEcran(
                    vm, actions,
                    onChoisirServeur = { serveurDemande = true; onglet = Onglet.PRO.ordinal },
                    onRecherche = { recherche = true },
                )
                Onglet.FAVORIS -> FavorisEcran(vm, onOuvrir = { l, i -> filOuvert = FilOuvert(l, i) }, onDecouvrir = { onglet = 0 })
                Onglet.COMMANDES -> MesCommandesEcran(vm, onDecouvrir = { onglet = Onglet.DECOUVRIR.ordinal }, onGarantie = { garantie = true })
                // Espaces grossiste et gérant : en français, de gauche à droite.
                Onglet.PRO -> CompositionLocalProvider(LocalLangue provides Langue.FR, LocalLayoutDirection provides LayoutDirection.Ltr) {
                    ProEcran(vm, serveurDemande, onServeurVu = { serveurDemande = false })
                }
            }
            if (recherche) {
                RechercheEcran(vm, onOuvrir = { l, i -> filOuvert = FilOuvert(l, i) }, onFermer = { recherche = false })
            }
            vm.vitrine?.let { v ->
                VitrineEcran(vm, v, onOuvrir = { l, i -> filOuvert = FilOuvert(l, i) }, onFermer = { vm.fermerVitrine() })
            }
            filOuvert?.let { f ->
                LecteurPlein(vm, f.produits, f.depart, actions, onFermer = { filOuvert = null })
            }
        }
    }

    achat?.let { p ->
        AchatFeuille(
            vm, p,
            onFermer = { achat = null },
            onVoirCommandes = { achat = null; filOuvert = null; recherche = false; vm.fermerVitrine(); onglet = Onglet.COMMANDES.ordinal },
            onCommandee = { demanderAlertes() },
            onGarantie = { garantie = true },
        )
    }
    if (garantie) {
        GarantieDialogue(delaiJours = vm.suivis.values.firstOrNull()?.delaiReclamationJours ?: 3, onFermer = { garantie = false })
    }
}
