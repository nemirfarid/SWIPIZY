package dz.swipizy.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.commandes.MesCommandesEcran
import dz.swipizy.app.ui.decouvrir.AchatFeuille
import dz.swipizy.app.ui.decouvrir.DecouvrirEcran
import dz.swipizy.app.ui.pro.ProEcran
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.app.ui.theme.SwipizyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            SwipizyTheme { SwipizyApp() }
        }
    }
}

private enum class Onglet(val titre: String) { DECOUVRIR("Découvrir"), COMMANDES("Commandes"), PRO("Pro") }

@Composable
fun SwipizyApp(vm: SwipizyViewModel = viewModel()) {
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    var achat by remember { mutableStateOf<ProduitPublic?>(null) }
    var serveurDemande by remember { mutableStateOf(false) }
    val messages = remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        val m = vm.message ?: return@LaunchedEffect
        messages.showSnackbar(m)
        vm.messageVu()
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
                                    Onglet.COMMANDES -> Icons.Rounded.ReceiptLong
                                    Onglet.PRO -> Icons.Rounded.Storefront
                                },
                                contentDescription = null,
                            )
                        },
                        label = { Text(o.titre) },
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
                    vm,
                    onAcheter = { achat = it },
                    onChoisirServeur = { serveurDemande = true; onglet = Onglet.PRO.ordinal },
                )
                Onglet.COMMANDES -> MesCommandesEcran(vm, onDecouvrir = { onglet = Onglet.DECOUVRIR.ordinal })
                Onglet.PRO -> ProEcran(vm, serveurDemande, onServeurVu = { serveurDemande = false })
            }
        }
    }

    achat?.let { p ->
        AchatFeuille(
            vm, p,
            onFermer = { achat = null },
            onVoirCommandes = { achat = null; onglet = Onglet.COMMANDES.ordinal },
        )
    }
}
