package dz.swipizy.app.ui.decouvrir

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Categorie
import dz.swipizy.core.Dinars

/** Le fil : une vidéo plein écran par produit, on fait défiler vers le haut, bouton Acheter. */
@Composable
fun DecouvrirEcran(vm: SwipizyViewModel, onAcheter: (ProduitPublic) -> Unit, onChoisirServeur: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val produits = vm.produits
        when {
            vm.adresseServeur.isBlank() -> EtatVide(
                icone = Icons.Rounded.Storefront,
                titre = "Bienvenue sur SWIPIZY",
                texte = "Les produits des grossistes algériens en vidéo, au prix le plus bas, payés à la livraison.\n\nPour essayer, reliez l'appli à votre serveur SWIPIZY.",
                modifier = Modifier.align(Alignment.Center),
                action = "Choisir le serveur",
                onAction = onChoisirServeur,
            )
            !vm.filCharge && produits.isEmpty() -> CircularProgressIndicator(color = Couleurs.Corail, modifier = Modifier.align(Alignment.Center))
            vm.filErreur != null && produits.isEmpty() -> EtatVide(
                icone = Icons.Rounded.CloudOff,
                titre = "Pas de connexion",
                texte = vm.filErreur ?: "",
                modifier = Modifier.align(Alignment.Center),
                action = "Réessayer",
                onAction = { vm.chargerFil() },
            )
            produits.isEmpty() -> EtatVide(
                icone = Icons.Rounded.ShoppingBag,
                titre = "Bientôt ici",
                texte = if (vm.categorie == null) "Les premiers produits arrivent. Revenez très vite !" else "Aucun produit dans « ${vm.categorie?.libelle} » pour l'instant.",
                modifier = Modifier.align(Alignment.Center),
                action = if (vm.categorie == null) "Actualiser" else "Voir tous les produits",
                onAction = { if (vm.categorie == null) vm.chargerFil() else vm.choisirCategorie(null) },
            )
            else -> FilVideos(vm, produits, onAcheter)
        }
        BarreHaut(vm, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun BarreHaut(vm: SwipizyViewModel, modifier: Modifier) {
    Column(modifier.fillMaxWidth().background(Couleurs.VoileHaut).statusBarsPadding().padding(top = 6.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "SWIPIZY",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp),
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (vm.adresseServeur.isNotBlank()) {
                if (vm.filEnCours) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    IconButton(onClick = { vm.chargerFil() }) { Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser", tint = Color.White) }
                }
            }
        }
        if (vm.adresseServeur.isNotBlank()) {
            LazyRow(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Puce("Pour toi", vm.categorie == null, { vm.choisirCategorie(null) }) }
                items(Categorie.entries.toList()) { c -> Puce(c.libelle, vm.categorie == c, { vm.choisirCategorie(c) }) }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun FilVideos(vm: SwipizyViewModel, produits: List<ProduitPublic>, onAcheter: (ProduitPublic) -> Unit) {
    val contexte = LocalContext.current
    val lecteur = remember {
        ExoPlayer.Builder(contexte).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    var enLecture by remember { mutableStateOf(true) }
    var sonCoupe by remember { mutableStateOf(false) }
    var chargementVideo by remember { mutableStateOf(true) }

    DisposableEffect(lecteur) {
        val ecoute = object : Player.Listener {
            override fun onPlaybackStateChanged(etat: Int) {
                chargementVideo = etat == Player.STATE_BUFFERING || etat == Player.STATE_IDLE
            }
        }
        lecteur.addListener(ecoute)
        onDispose {
            lecteur.removeListener(ecoute)
            lecteur.release()
        }
    }

    // Pause quand l'appli passe en arrière-plan, reprise au retour.
    val cycle = LocalLifecycleOwner.current
    DisposableEffect(cycle, lecteur) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_STOP -> lecteur.pause()
                Lifecycle.Event.ON_START -> if (enLecture) lecteur.play()
                else -> {}
            }
        }
        cycle.lifecycle.addObserver(obs)
        onDispose { cycle.lifecycle.removeObserver(obs) }
    }

    val pages = rememberPagerState(pageCount = { produits.size })
    val courant = pages.settledPage.coerceIn(0, (produits.size - 1).coerceAtLeast(0))
    val produitCourant = produits.getOrNull(courant)

    LaunchedEffect(produitCourant?.id, vm.adresseServeur) {
        val p = produitCourant ?: return@LaunchedEffect
        val url = vm.api.fichier(p.id, p.video)
        if (url.isBlank()) return@LaunchedEffect
        lecteur.setMediaItem(MediaItem.fromUri(url))
        lecteur.prepare()
        enLecture = true
        lecteur.play()
    }
    LaunchedEffect(sonCoupe) { lecteur.volume = if (sonCoupe) 0f else 1f }

    VerticalPager(state = pages, key = { produits[it].id }, modifier = Modifier.fillMaxSize()) { page ->
        val p = produits[page]
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    enLecture = !enLecture
                    if (enLecture) lecteur.play() else lecteur.pause()
                },
        ) {
            val affiche = vm.api.fichier(p.id, p.affiche, miniature = "400x0")
            if (affiche.isNotBlank()) {
                AsyncImage(model = affiche, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Couleurs.Surface2, Color.Black))))
            }
            if (page == courant) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                            setKeepContentOnPlayerReset(false)
                            player = lecteur
                        }
                    },
                    onRelease = { it.player = null },
                    modifier = Modifier.fillMaxSize(),
                )
                if (chargementVideo) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.align(Alignment.Center).size(36.dp))
                }
                AnimatedVisibility(visible = !enLecture, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
                    Box(Modifier.size(78.dp).clip(CircleShape).background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Lecture", tint = Color.White, modifier = Modifier.size(46.dp))
                    }
                }
            }
            InfosProduit(
                p = p,
                sonCoupe = sonCoupe,
                onSon = { sonCoupe = !sonCoupe },
                onAcheter = { onAcheter(p) },
                livraisonDzd = vm.livraison?.relaisDzd,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun InfosProduit(
    p: ProduitPublic,
    sonCoupe: Boolean,
    onSon: () -> Unit,
    onAcheter: () -> Unit,
    livraisonDzd: Int?,
    modifier: Modifier,
) {
    var description by remember(p.id) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .background(Couleurs.VoileBas)
            .padding(start = 18.dp, end = 18.dp, top = 60.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                p.categorie?.let {
                    Text(it.libelle.uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = Couleurs.Orange)
                    Spacer(Modifier.height(4.dp))
                }
                Text(p.titre, style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        p.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xDDFFFFFF),
                        maxLines = if (description) 8 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { description = !description },
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(Color(0x55000000)).clickable(onClick = onSon),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (sonCoupe) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = if (sonCoupe) "Remettre le son" else "Couper le son",
                    tint = Color.White,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dinars.format(p.prixDetailDzd), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.width(10.dp))
            if (p.stock in 1..5) {
                Text("Plus que ${p.stock} !", style = MaterialTheme.typography.labelMedium, color = Couleurs.Ambre)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = Couleurs.Menthe, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                "Paiement à la livraison · 58 wilayas" + (livraisonDzd?.let { " · livraison dès " + Dinars.format(it) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xCCFFFFFF),
            )
        }
        Spacer(Modifier.height(14.dp))
        BoutonDegrade("Acheter", onAcheter, modifier = Modifier.fillMaxWidth(), icone = Icons.Rounded.ShoppingBag)
    }
}
