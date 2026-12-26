package dz.swipizy.app.ui.decouvrir

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import dz.swipizy.app.SwipizyViewModel
import dz.swipizy.app.data.ProduitPublic
import dz.swipizy.app.ui.components.BadgeVerifie
import dz.swipizy.app.ui.components.BoutonDegrade
import dz.swipizy.app.ui.components.EtatVide
import dz.swipizy.app.ui.components.NoteEtoiles
import dz.swipizy.app.ui.components.Puce
import dz.swipizy.app.ui.i18n.Langue
import dz.swipizy.app.ui.i18n.LocalLangue
import dz.swipizy.app.ui.i18n.Traduction
import dz.swipizy.app.ui.i18n.nom
import dz.swipizy.app.ui.i18n.tr
import dz.swipizy.app.ui.theme.Couleurs
import dz.swipizy.core.Categorie
import dz.swipizy.core.Dinars
import kotlinx.coroutines.delay

/** Actions communes à tous les fils vidéo (accueil, recherche, favoris, vitrine). */
class ActionsFil(
    val onAcheter: (ProduitPublic) -> Unit,
    val onVendeur: (String) -> Unit,
    val onPartager: (ProduitPublic) -> Unit,
    val onFavori: (ProduitPublic) -> Unit,
)

/** Le fil : une vidéo plein écran par produit, on fait défiler vers le haut, bouton Acheter. */
@Composable
fun DecouvrirEcran(vm: SwipizyViewModel, actions: ActionsFil, onChoisirServeur: () -> Unit, onRecherche: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val produits = vm.produits
        val l = LocalLangue.current
        when {
            vm.adresseServeur.isBlank() -> EtatVide(
                icone = Icons.Rounded.Storefront,
                titre = tr("Bienvenue sur SWIPIZY", "مرحبا بك في SWIPIZY"),
                texte = tr(
                    "Les produits des grossistes algériens en vidéo, au prix le plus bas, payés à la livraison.\n\nPour essayer, reliez l'appli à votre serveur SWIPIZY.",
                    "منتجات تجار الجملة الجزائريين بالفيديو، بأقل سعر، والدفع عند الاستلام.\n\nللتجربة، اربط التطبيق بخادم SWIPIZY.",
                ),
                modifier = Modifier.align(Alignment.Center),
                action = tr("Choisir le serveur", "اختيار الخادم"),
                onAction = onChoisirServeur,
            )
            !vm.filCharge && produits.isEmpty() -> CircularProgressIndicator(color = Couleurs.Corail, modifier = Modifier.align(Alignment.Center))
            vm.filErreur != null && produits.isEmpty() -> EtatVide(
                icone = Icons.Rounded.CloudOff,
                titre = tr("Pas de connexion", "لا يوجد اتصال"),
                texte = Traduction.message(vm.filErreur, l),
                modifier = Modifier.align(Alignment.Center),
                action = tr("Réessayer", "أعد المحاولة"),
                onAction = { vm.chargerFil() },
            )
            produits.isEmpty() -> EtatVide(
                icone = Icons.Rounded.ShoppingBag,
                titre = tr("Bientôt ici", "قريبا هنا"),
                texte = if (vm.categorie == null) tr("Les premiers produits arrivent. Revenez très vite !", "المنتجات الأولى في الطريق. عد قريبا!")
                else tr("Aucun produit dans « ${vm.categorie?.libelle} » pour l'instant.", "لا توجد منتجات في « ${vm.categorie?.libelleAr} » حاليا."),
                modifier = Modifier.align(Alignment.Center),
                action = if (vm.categorie == null) tr("Actualiser", "تحديث") else tr("Voir tous les produits", "كل المنتجات"),
                onAction = { if (vm.categorie == null) vm.chargerFil() else vm.choisirCategorie(null) },
            )
            else -> FilVideos(vm, produits, actions)
        }
        BarreHaut(vm, onRecherche, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun BarreHaut(vm: SwipizyViewModel, onRecherche: () -> Unit, modifier: Modifier) {
    val l = LocalLangue.current
    var menu by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().background(Couleurs.VoileHaut).statusBarsPadding().padding(top = 6.dp, bottom = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "SWIPIZY",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp),
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (vm.adresseServeur.isNotBlank()) {
                if (vm.filEnCours) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.padding(horizontal = 12.dp).size(20.dp))
                }
                IconButton(onClick = onRecherche) { Icon(Icons.Rounded.Search, contentDescription = tr("Rechercher", "بحث"), tint = Color.White) }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, contentDescription = tr("Options", "خيارات"), tint = Color.White) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (l == Langue.AR) "Français" else "العربية") },
                        onClick = { menu = false; vm.choisirLangue(if (l == Langue.AR) Langue.FR else Langue.AR) },
                    )
                    HorizontalDivider()
                    Text(
                        tr("Économie de données", "توفير البيانات"),
                        style = MaterialTheme.typography.labelMedium,
                        color = Couleurs.Texte2,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                    listOf(
                        "AUTO" to tr("Automatique (données mobiles)", "تلقائي (بيانات الهاتف)"),
                        "OUI" to tr("Toujours (vidéo au toucher)", "دائما (الفيديو عند اللمس)"),
                        "NON" to tr("Jamais", "أبدا"),
                    ).forEach { (code, libelle) ->
                        DropdownMenuItem(
                            text = { Text((if (vm.economieDonnees == code) "● " else "   ") + libelle) },
                            onClick = { menu = false; vm.changerEconomie(code) },
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(text = { Text(tr("Actualiser", "تحديث")) }, onClick = { menu = false; vm.chargerFil() })
                }
            }
        }
        if (vm.adresseServeur.isNotBlank()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { Puce(tr("Pour toi", "لك"), vm.categorie == null, { vm.choisirCategorie(null) }) }
                items(Categorie.entries.toList()) { c -> Puce(c.nom(l), vm.categorie == c, { vm.choisirCategorie(c) }) }
            }
        }
    }
}

/** Plusieurs produits (recherche, favoris, vitrine) dans un fil plein écran, avec un bouton Retour. */
@Composable
fun LecteurPlein(vm: SwipizyViewModel, produits: List<ProduitPublic>, depart: Int, actions: ActionsFil, onFermer: () -> Unit) {
    BackHandler(onBack = onFermer)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        FilVideos(vm, produits, actions, pageDepart = depart)
        IconButton(
            onClick = onFermer,
            modifier = Modifier.statusBarsPadding().padding(8.dp).clip(CircleShape).background(Color(0x66000000)),
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("Retour", "رجوع"), tint = Color.White) }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FilVideos(vm: SwipizyViewModel, produits: List<ProduitPublic>, actions: ActionsFil, pageDepart: Int = 0) {
    val contexte = LocalContext.current
    // Économie de données : pas de lecture automatique, petite mémoire tampon.
    val economie = remember { vm.pasDeLectureAuto() }
    val lecteur = remember {
        val tampon = if (economie) DefaultLoadControl.Builder().setBufferDurationsMs(2_500, 6_000, 1_000, 1_500).build()
        else DefaultLoadControl.Builder().build()
        ExoPlayer.Builder(contexte).setLoadControl(tampon).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }
    var enLecture by remember { mutableStateOf(true) }
    var sonCoupe by remember { mutableStateOf(false) }
    var chargementVideo by remember { mutableStateOf(true) }
    var joue by remember { mutableStateOf(false) }
    // Produit dont la vidéo est chargée (en économie de données, seulement après un toucher).
    var pret by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lecteur) {
        val ecoute = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                chargementVideo = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                joue = isPlaying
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
                Lifecycle.Event.ON_START -> if (enLecture && pret != null) lecteur.play()
                else -> {}
            }
        }
        cycle.lifecycle.addObserver(obs)
        onDispose { cycle.lifecycle.removeObserver(obs) }
    }

    val dernier = (produits.size - 1).coerceAtLeast(0)
    val pages = rememberPagerState(initialPage = pageDepart.coerceIn(0, dernier), pageCount = { produits.size })
    val courant = pages.settledPage.coerceIn(0, dernier)
    val produitCourant = produits.getOrNull(courant)

    val charger: (ProduitPublic) -> Unit = { p ->
        val url = vm.api.fichier(p.id, p.video)
        if (url.isNotBlank()) {
            lecteur.setMediaItem(MediaItem.fromUri(url))
            lecteur.prepare()
            enLecture = true
            lecteur.play()
            pret = p.id
        }
    }

    LaunchedEffect(produitCourant?.id, vm.adresseServeur) {
        val p = produitCourant ?: return@LaunchedEffect
        if (economie) {
            lecteur.stop()
            lecteur.clearMediaItems()
            pret = null
            chargementVideo = false
        } else {
            charger(p)
        }
    }
    LaunchedEffect(sonCoupe) { lecteur.volume = if (sonCoupe) 0f else 1f }
    // Une vue comptée après 2 secondes de lecture (statistiques anonymes du grossiste).
    LaunchedEffect(produitCourant?.id, joue) {
        val p = produitCourant ?: return@LaunchedEffect
        if (!joue) return@LaunchedEffect
        delay(2_000)
        if (lecteur.isPlaying) vm.vue(p.id)
    }

    VerticalPager(state = pages, key = { produits[it].id }, modifier = Modifier.fillMaxSize()) { page ->
        val p = produits[page]
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                    if (pret != p.id) {
                        charger(p)
                    } else {
                        enLecture = !enLecture
                        if (enLecture) lecteur.play() else lecteur.pause()
                    }
                },
        ) {
            val affiche = vm.api.fichier(p.id, p.affiche, miniature = "400x0")
            if (affiche.isNotBlank()) {
                AsyncImage(model = affiche, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Couleurs.Surface2, Color.Black))))
            }
            if (page == courant && pret == p.id) {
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
            }
            val enPause = pret != p.id || !enLecture
            AnimatedVisibility(visible = page == courant && enPause, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(78.dp).clip(CircleShape).background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = tr("Lecture", "تشغيل"), tint = Color.White, modifier = Modifier.size(46.dp))
                    }
                    if (pret != p.id) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.DataSaverOn, contentDescription = null, tint = Couleurs.Menthe, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Économie de données", "توفير البيانات"), style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
            }
            InfosProduit(
                p = p,
                favori = vm.estFavori(p.id),
                sonCoupe = sonCoupe,
                onSon = { sonCoupe = !sonCoupe },
                actions = actions,
                livraisonDzd = vm.livraison?.relaisDzd,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun InfosProduit(
    p: ProduitPublic,
    favori: Boolean,
    sonCoupe: Boolean,
    onSon: () -> Unit,
    actions: ActionsFil,
    livraisonDzd: Int?,
    modifier: Modifier,
) {
    val l = LocalLangue.current
    val arabe = l == Langue.AR
    var description by remember(p.id) { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxWidth()
            .background(Couleurs.VoileBas)
            .padding(start = 18.dp, end = 12.dp, top = 60.dp, bottom = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                p.categorie?.let {
                    Text(it.nom(l).uppercase(), style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp), color = Couleurs.Orange)
                    Spacer(Modifier.height(4.dp))
                }
                Text(p.titreEn(arabe), style = MaterialTheme.typography.titleLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (p.vendeurNom.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(10.dp)).clickable { actions.onVendeur(p.grossiste) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Storefront, contentDescription = null, tint = Color(0xCCFFFFFF), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(p.vendeurNom, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (p.vendeurVerifie) {
                            Spacer(Modifier.width(4.dp))
                            BadgeVerifie(court = true)
                        }
                    }
                }
                NoteEtoiles(p.noteX10, p.nbAvis, Modifier.padding(top = 4.dp), couleurTexte = Color(0xDDFFFFFF))
                val texte = p.descriptionEn(arabe)
                if (texte.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        texte,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xDDFFFFFF),
                        maxLines = if (description) 8 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { description = !description },
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BoutonRail(
                    if (favori) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    tr("Favori", "مفضل"),
                    if (favori) Couleurs.Corail else Color.White,
                ) { actions.onFavori(p) }
                BoutonRail(Icons.Rounded.Share, tr("Partager", "مشاركة"), Color.White) { actions.onPartager(p) }
                BoutonRail(
                    if (sonCoupe) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    if (sonCoupe) tr("Son", "الصوت") else tr("Muet", "كتم"),
                    Color.White,
                    onSon,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(Dinars.format(p.prixDetailDzd), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Spacer(Modifier.width(10.dp))
            if (p.stock in 1..5) {
                Text(tr("Plus que ${p.stock} !", "بقي ${p.stock} فقط!"), style = MaterialTheme.typography.labelMedium, color = Couleurs.Ambre)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.LocalShipping, contentDescription = null, tint = Couleurs.Menthe, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                tr("Paiement à la livraison · 58 wilayas", "الدفع عند الاستلام · 58 ولاية") +
                    (livraisonDzd?.let { tr(" · livraison dès ", " · التوصيل من ") + Dinars.format(it) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xCCFFFFFF),
            )
        }
        Spacer(Modifier.height(14.dp))
        BoutonDegrade(tr("Acheter", "اشتر الآن"), { actions.onAcheter(p) }, modifier = Modifier.fillMaxWidth(), icone = Icons.Rounded.ShoppingBag)
    }
}

@Composable
private fun BoutonRail(icone: ImageVector, libelle: String, teinte: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).padding(4.dp)) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0x55000000)), contentAlignment = Alignment.Center) {
            Icon(icone, contentDescription = libelle, tint = teinte)
        }
        Text(libelle, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center)
    }
}
