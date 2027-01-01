package mx.mexicogoldtv.app

import android.app.Activity
import android.content.Intent
import android.view.ContextThemeWrapper
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.app.PictureInPictureParams
import android.util.Rational
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.cast.CastPlayer
import androidx.media3.cast.MediaRouteButtonFactory
import androidx.mediarouter.app.MediaRouteButton
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.ui.PlayerView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.work.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mx.mexicogoldtv.app.data.AccountRepository
import mx.mexicogoldtv.app.data.CatalogItemEntity
import mx.mexicogoldtv.app.data.CatalogRepository
import mx.mexicogoldtv.app.sync.CatalogSyncWorker
import java.util.concurrent.TimeUnit

private val Night = Color(0xFF080D18)
private val Panel = Color(0xFF121B2B)
private val Gold = Color(0xFFD8B45A)
private val Muted = Color(0xFF9AA8BB)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScopeLaunch()
        setContent { GoldApp(onExit = { exitApplication() }) }
    }

    private fun lifecycleScopeLaunch() {
        lifecycleScope.launch {
            runCatching { AccountRepository(applicationContext).ensureBundledSuperLatino() }
            val repository = CatalogRepository(applicationContext)
            if (!repository.isReady()) {
                val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
                WorkManager.getInstance(applicationContext).enqueueUniqueWork("gold-initial-catalog", ExistingWorkPolicy.KEEP, request)
            }
            val periodic = PeriodicWorkRequestBuilder<CatalogSyncWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork("gold-smart-refresh", ExistingPeriodicWorkPolicy.KEEP, periodic)
        }
    }

    private fun exitApplication() {
        WorkManager.getInstance(applicationContext).cancelAllWork()
        WorkManager.getInstance(applicationContext).cancelAllWorkByTag("gold-background")
        finishAffinity()
    }
}

@Composable private fun GoldApp(onExit: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { CatalogRepository(context) }
    val workManager = remember(context) { WorkManager.getInstance(context) }
    var section by remember { mutableStateOf("Inicio") }
    var activeItem by remember { mutableStateOf<CatalogItemEntity?>(null) }
    var ready by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var progressMessage by remember { mutableStateOf("Preparando el catálogo") }
    var isLoading by remember { mutableStateOf(true) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val sections = listOf("Inicio", "TV", "Películas", "Series", "Radio", "Cuentas", "Ajustes")
    DisposableEffect(workManager, lifecycleOwner) {
        val live = workManager.getWorkInfosForUniqueWorkLiveData("gold-initial-catalog")
        val observer = Observer<List<WorkInfo>> { infos ->
            val info = infos?.firstOrNull()
            if (info != null) {
                progress = info.progress.getInt("progress", if (info.state == WorkInfo.State.SUCCEEDED) 100 else progress)
                progressMessage = info.progress.getString("message") ?: when (info.state) {
                    WorkInfo.State.SUCCEEDED -> "Catálogo listo"
                    WorkInfo.State.FAILED -> "No se pudo completar la carga"
                    WorkInfo.State.CANCELLED -> "Carga detenida"
                    else -> "Preparando el catálogo"
                }
                isLoading = info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED
            }
        }
        live.observe(lifecycleOwner, observer)
        onDispose { live.removeObserver(observer) }
    }
    LaunchedEffect(repository) {
        while (true) {
            ready = repository.isReady()
            if (ready && !isLoading) break
            delay(1000)
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Gold, background = Night, surface = Panel)) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Night)) {
            val wide = maxWidth >= 700.dp
            if (wide) {
                Row(Modifier.fillMaxSize()) {
                    NavigationMenu(sections, section, onSelect = { section = it }, onExit = onExit, modifier = Modifier.width(220.dp).fillMaxHeight())
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        PersistentPlayer(activeItem, onClose = { activeItem = null }, modifier = Modifier.fillMaxWidth())
                        MainPanel(section, ready, isLoading, progress, progressMessage, repository, onExit, { section = "Cuentas" }, onPlay = { activeItem = it }, modifier = Modifier.weight(1f).fillMaxWidth())
                    }
                }
            } else {
                var moreExpanded by remember { mutableStateOf(false) }
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("MÉXICO GOLD TV", color = Gold, fontWeight = FontWeight.Black, fontSize = 21.sp)
                            Text("Tu entretenimiento, en un solo lugar", color = Muted, fontSize = 11.sp)
                        }
                        Surface(color = Panel, shape = RoundedCornerShape(50)) {
                            IconButton(onClick = onExit) { Icon(Icons.Default.ExitToApp, "Salir", tint = Gold) }
                        }
                    }
                    HorizontalDivider(color = Panel)
                    PersistentPlayer(activeItem, onClose = { activeItem = null }, modifier = Modifier.fillMaxWidth())
                    MainPanel(section, ready, isLoading, progress, progressMessage, repository, onExit, { section = "Cuentas" }, onPlay = { activeItem = it }, modifier = Modifier.weight(1f).fillMaxWidth())
                    NavigationBar(containerColor = Panel, contentColor = Muted, tonalElevation = 0.dp) {
                        val primary = listOf("Inicio", "TV", "Películas", "Series", "Radio")
                        val icons = listOf(Icons.Default.Home, Icons.Default.Tv, Icons.Default.Movie, Icons.Default.VideoLibrary, Icons.Default.Radio)
                        primary.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = section == item,
                                onClick = { section = item },
                                icon = { Icon(icons[index], contentDescription = item) },
                                label = { Text(item, maxLines = 1, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = Gold.copy(alpha = .15f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                            )
                        }
                        NavigationBarItem(
                            selected = section == "Cuentas" || section == "Ajustes",
                            onClick = { moreExpanded = true },
                            icon = { Icon(Icons.Default.Menu, contentDescription = "Más") },
                            label = { Text("Más", fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = Gold.copy(alpha = .15f), unselectedIconColor = Muted, unselectedTextColor = Muted)
                        )
                        DropdownMenu(expanded = moreExpanded, onDismissRequest = { moreExpanded = false }) {
                            DropdownMenuItem(text = { Text("Cuentas") }, leadingIcon = { Icon(Icons.Default.AccountCircle, null) }, onClick = { section = "Cuentas"; moreExpanded = false })
                            DropdownMenuItem(text = { Text("Ajustes") }, leadingIcon = { Icon(Icons.Default.Settings, null) }, onClick = { section = "Ajustes"; moreExpanded = false })
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun NavigationMenu(sections: List<String>, selected: String, onSelect: (String) -> Unit, onExit: () -> Unit, modifier: Modifier = Modifier) {
    val icons = mapOf(
        "Inicio" to Icons.Default.Home,
        "TV" to Icons.Default.Tv,
        "Películas" to Icons.Default.Movie,
        "Series" to Icons.Default.VideoLibrary,
        "Radio" to Icons.Default.Radio,
        "Cuentas" to Icons.Default.AccountCircle,
        "Ajustes" to Icons.Default.Settings
    )
    Column(
        modifier.background(
            Brush.verticalGradient(listOf(Color(0xFF14243A), Color(0xFF080D18)))
        ).padding(horizontal = 12.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 6.dp)) {
            Surface(color = Gold.copy(alpha = .16f), shape = RoundedCornerShape(14.dp), modifier = Modifier.size(44.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Tv, contentDescription = null, tint = Gold, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text("MÉXICO", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Black)
                Text("GOLD TV", color = Gold, fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("MENÚ PRINCIPAL", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, bottom = 8.dp))
        sections.forEach { item ->
            val active = selected == item
            Surface(
                onClick = { onSelect(item) },
                color = if (active) Gold.copy(alpha = .16f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (active) {
                        Box(Modifier.width(3.dp).height(22.dp).background(Gold, RoundedCornerShape(4.dp)))
                        Spacer(Modifier.width(9.dp))
                    }
                    Icon(icons[item] ?: Icons.Default.Circle, contentDescription = null, tint = if (active) Gold else Muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(item, color = if (active) Color.White else Muted, fontSize = 14.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = Color.White.copy(alpha = .08f))
        TextButton(onClick = onExit, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Icon(Icons.Default.ExitToApp, null, tint = Gold)
            Spacer(Modifier.width(8.dp))
            Text("Salir", color = Muted)
        }
    }
}

@Composable private fun MainPanel(section: String, ready: Boolean, loading: Boolean, progress: Int, progressMessage: String, repository: CatalogRepository, onExit: () -> Unit, onAccounts: () -> Unit, onPlay: (CatalogItemEntity) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(section.uppercase(), color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (section != "Ajustes") IconButton(onClick = onExit) { Icon(Icons.Default.ExitToApp, "Salir", tint = Muted) }
        }
        when (section) {
            "Cuentas" -> AccountsScreen()
            "Ajustes" -> SettingsScreen(onExit, onAccounts)
            else -> {
                if (loading || !ready) LoadingPanel(progress, progressMessage)
                else CatalogScreen(section, repository, onPlay)
            }
        }
    }
}

@Composable private fun LoadingPanel(progress: Int, message: String) {
    Column(Modifier.fillMaxWidth().padding(top = 34.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Estamos preparando tu entretenimiento", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(message, color = Muted)
        LinearProgressIndicator(progress = { (progress.coerceIn(0, 100) / 100f) }, modifier = Modifier.fillMaxWidth().height(8.dp), color = Gold, trackColor = Panel)
        Text("$progress%", color = Gold, fontWeight = FontWeight.Bold)
        Text("Puedes consultar tus cuentas mientras termina la carga.", color = Muted, fontSize = 12.sp)
    }
}

@Composable private fun CatalogScreen(section: String, repository: CatalogRepository, onPlay: (CatalogItemEntity) -> Unit) {
    val kind = when (section) { "Películas" -> "movies"; "Series" -> "series"; "Radio" -> "radio"; else -> "tv" }
    var entries by remember(section) { mutableStateOf<List<CatalogItemEntity>>(emptyList()) }
    var search by remember(section) { mutableStateOf("") }
    var loading by remember(section) { mutableStateOf(true) }
    var catalogSource by remember(section) { mutableStateOf("free") }
    var selectedCategory by remember(section) { mutableStateOf("Todas") }
    LaunchedEffect(section, search, catalogSource) {
        loading = true
        selectedCategory = "Todas"
        entries = runCatching { repository.page(kind, search = search, sourceFilter = catalogSource, limit = 500) }.getOrDefault(emptyList())
        if (section == "TV" && catalogSource == "free") {
            val special = repository.page("tv-external", sourceFilter = "free", limit = 20)
            entries = (entries + special).distinctBy { it.sourceId + it.id }
        }
        loading = false
    }
    val categories = listOf("Todas") + entries.map { it.category.ifBlank { "Otros" } }.distinct().sorted()
    val visibleEntries = if (selectedCategory == "Todas") entries else entries.filter { it.category == selectedCategory }
    Column(Modifier.fillMaxSize()) {
        if (section == "Inicio") {
            Text("Tu entretenimiento, en un solo lugar", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Canales, películas, series y estaciones de radio", color = Muted)
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Buscar en $section…", color = Muted) },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            leadingIcon = {
                Surface(color = Gold.copy(alpha = .14f), shape = RoundedCornerShape(50), modifier = Modifier.size(34.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Search, "Buscar", tint = Gold, modifier = Modifier.size(19.dp)) }
                }
            },
            trailingIcon = {
                if (search.isNotEmpty()) IconButton(onClick = { search = "" }) {
                    Icon(Icons.Default.Close, "Limpiar búsqueda", tint = Muted)
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = Panel,
                unfocusedContainerColor = Panel,
                focusedBorderColor = Gold,
                unfocusedBorderColor = Panel,
                cursorColor = Gold
            )
        )
        Spacer(Modifier.height(8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Gratis" to "free", "Súper Latino" to "super-latino-", "Otras cuentas" to "account-").forEachIndexed { index, pair ->
                SegmentedButton(
                    selected = catalogSource == pair.second,
                    onClick = { catalogSource = pair.second },
                    shape = SegmentedButtonDefaults.itemShape(index, 3)
                ) { Text(pair.first, fontSize = 10.sp, maxLines = 1) }
            }
        }
        if (categories.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold.copy(alpha = .2f), selectedLabelColor = Gold)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
        else if (entries.isEmpty()) Text("Todavía no hay elementos disponibles en esta sección. Revisa tu conexión y vuelve a actualizar.", color = Muted, modifier = Modifier.padding(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
            items(visibleEntries, key = { it.sourceId + it.id }) { item ->
                Surface(onClick = { onPlay(item) }, color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Gold.copy(alpha = .12f), shape = RoundedCornerShape(10.dp), modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(if (kind == "radio") Icons.Default.Radio else if (kind == "tv") Icons.Default.Tv else Icons.Default.Movie, null, tint = Gold) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2)
                        Text(item.category, color = Muted, fontSize = 12.sp)
                        if (item.city.isNotBlank() || item.region.isNotBlank()) Text(listOf(item.city, item.region).filter { it.isNotBlank() }.joinToString(", "), color = Muted, fontSize = 11.sp)
                    }
                }
                }
            }
        }
    }
}

@Composable private fun PersistentPlayer(item: CatalogItemEntity?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val accountRepository = remember(context) { AccountRepository(context) }
    var streamUrl by remember(item) { mutableStateOf<String?>(null) }
    var error by remember(item) { mutableStateOf<String?>(null) }
    var fullscreen by remember(item) { mutableStateOf(false) }

    LaunchedEffect(item) {
        streamUrl = null
        error = null
        if (item != null) {
            runCatching { accountRepository.resolvePlaybackUrl(item) }
                .onSuccess { streamUrl = it }
                .onFailure { error = it.message ?: "No se pudo preparar la reproducción." }
        }
    }

    Column(
        modifier = modifier.background(Color(0xFF05080D)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item?.title ?: "MÉXICO GOLD TV", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
            if (item != null) IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Close, "Detener reproducción", tint = Gold)
            }
        }
        when {
            item == null -> Box(
                Modifier.fillMaxWidth().heightIn(min = 86.dp, max = 190.dp).aspectRatio(16f / 7f)
                    .background(Color(0xFF101722), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PlayCircleOutline, null, tint = Gold, modifier = Modifier.size(34.dp))
                    Text("Selecciona un canal o contenido del catálogo", color = Muted, fontSize = 12.sp)
                }
            }
            streamUrl != null && item.kind == "tv-external" -> GoldWebPlayer(streamUrl!!)
            streamUrl != null -> GoldMediaPlayer(
                streamUrl!!, item.kind == "radio", item.title, fullscreen,
                { fullscreen = !fullscreen },
                {
                    val activity = context as? Activity
                    if (activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        runCatching {
                            activity.enterPictureInPictureMode(
                                PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                            )
                        }
                    }
                }
            )
            error != null -> Text(error!!, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
            else -> Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = Gold, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Conectando con la señal…", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable private fun GoldWebPlayer(url: String) {
    AndroidView(
        factory = { viewContext ->
            WebView(viewContext).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
                setBackgroundColor(android.graphics.Color.BLACK)
                loadUrl(url)
            }
        },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
    )
}

@OptIn(UnstableApi::class)
@Composable private fun GoldMediaPlayer(url: String, audioOnly: Boolean, title: String, fullscreen: Boolean, onToggleFullscreen: () -> Unit, onPictureInPicture: () -> Unit) {
    val context = LocalContext.current
    var playbackError by remember(url) { mutableStateOf<String?>(null) }
    var muted by remember(url) { mutableStateOf(false) }
    val playback = remember(url) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("MexicoGoldTV/1.0 (Android)")
            .setAllowCrossProtocolRedirects(true)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val sourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val localPlayer = ExoPlayer.Builder(context).setMediaSourceFactory(sourceFactory).build()
        val castPlayer = runCatching {
            CastPlayer.Builder(context).setLocalPlayer(localPlayer).build()
        }.getOrNull()
        val activePlayer: Player = castPlayer ?: localPlayer
        val lower = url.substringBefore("?").lowercase()
        val mime = when {
            lower.endsWith(".m3u8") -> MimeTypes.APPLICATION_M3U8
            lower.endsWith(".mpd") -> MimeTypes.APPLICATION_MPD
            lower.endsWith(".ism") || lower.endsWith(".isml") -> MimeTypes.APPLICATION_SS
            lower.endsWith(".ts") || lower.endsWith(".m2ts") -> MimeTypes.VIDEO_MP2T
            lower.endsWith(".mp3") -> MimeTypes.AUDIO_MPEG
            else -> null
        }
        val metadata = MediaMetadata.Builder().setTitle(title).build()
        val mediaItem = MediaItem.Builder().setUri(url).setMediaMetadata(metadata).apply {
            if (mime != null) setMimeType(mime)
        }.build()
        activePlayer.setMediaItem(mediaItem)
        activePlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                playbackError = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> "El formato de esta señal no es compatible."
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "No se pudo conectar. Revisa la señal o el proveedor."
                    else -> "No fue posible reproducir este contenido. Puede que la fuente esté fuera de línea o use un códec no compatible."
                }
            }
        })
        activePlayer.playWhenReady = true
        activePlayer.prepare()
        Triple(activePlayer, localPlayer, castPlayer != null)
    }
    val player = playback.first
    DisposableEffect(player) {
        onDispose {
            player.release()
            if (playback.third) playback.second.release()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = true
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS)
                }
            },
            update = { it.player = player },
            modifier = if (fullscreen && !audioOnly) Modifier.fillMaxWidth().weight(1f) else Modifier.fillMaxWidth().then(if (audioOnly) Modifier.height(110.dp) else Modifier.aspectRatio(16f / 9f))
        )
        Row(
            modifier = Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("SALIDA", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onToggleFullscreen) { Icon(if (fullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen, "Pantalla completa", tint = Gold) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !audioOnly) {
                IconButton(onClick = onPictureInPicture) { Icon(Icons.Default.PictureInPictureAlt, "Picture in Picture", tint = Gold) }
            }
            TextButton(onClick = {
                muted = !muted
                playback.second.volume = if (muted) 0f else 1f
            }) {
                Icon(if (muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, null, tint = Gold)
                Spacer(Modifier.width(5.dp))
                Text(if (muted) "Activar sonido" else "Silenciar", color = Gold)
            }
            if (playback.third) {
                AndroidView(
                    factory = { viewContext ->
                        val castContext = ContextThemeWrapper(viewContext, android.R.style.Theme_Material_Light_NoActionBar)
                        MediaRouteButton(castContext).apply {
                            contentDescription = "Enviar a Chromecast"
                            runCatching { MediaRouteButtonFactory.setUpMediaRouteButton(castContext, this) }
                                .onFailure { visibility = android.view.View.GONE }
                        }
                    },
                    modifier = Modifier.size(48.dp)
                )
            }
        }
        if (playbackError != null) Text(playbackError!!, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Chromecast requiere que el canal o archivo use un formato que el dispositivo receptor pueda reproducir.", color = Muted, fontSize = 10.sp)
    }
}

@Composable private fun AccountsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember(context) { AccountRepository(context) }
    var accounts by remember { mutableStateOf(emptyList<mx.mexicogoldtv.app.data.AccountEntity>()) }
    var type by remember { mutableStateOf("Xtream") }
    var name by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var playlist by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    fun refresh() { scope.launch { accounts = repo.accounts() } }
    LaunchedEffect(repo) { accounts = repo.accounts() }
    Column(Modifier.fillMaxSize()) {
        Text("Administra tus servicios de televisión", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text("Súper Latino aparece automáticamente. También puedes agregar tus propias listas.", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Agregar cuenta", color = Gold, fontWeight = FontWeight.Bold)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Xtream", "M3U", "M3U Plus").forEachIndexed { index, item ->
                        SegmentedButton(selected = type == item, onClick = { type = item }, shape = SegmentedButtonDefaults.itemShape(index, 3)) { Text(item, fontSize = 11.sp) }
                    }
                }
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nombre de la cuenta") }, singleLine = true)
                if (type == "M3U") {
                    OutlinedTextField(playlist, { playlist = it }, Modifier.fillMaxWidth(), label = { Text("Dirección de la lista M3U") }, minLines = 2)
                } else {
                    OutlinedTextField(server, { server = it }, Modifier.fillMaxWidth(), label = { Text("Servidor (ej. https://servidor:puerto)") }, singleLine = true)
                    OutlinedTextField(username, { username = it }, Modifier.fillMaxWidth(), label = { Text("Usuario") }, singleLine = true)
                    OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Contraseña") }, singleLine = true)
                }
                Button(onClick = {
                    scope.launch {
                        saving = true
                        status = ""
                        try {
                            if (type == "M3U") repo.addM3u(name, playlist)
                            else repo.addXtream(name, server, username, password, type == "M3U Plus")
                            val req = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
                            WorkManager.getInstance(context).enqueue(req)
                            name = ""; server = ""; username = ""; password = ""; playlist = ""
                            status = "Cuenta guardada. Comenzará la carga de su contenido."
                            accounts = repo.accounts()
                        } catch (e: Exception) { status = e.message ?: "No se pudo guardar la cuenta." }
                        finally { saving = false }
                    }
                }, enabled = !saving && if (type == "M3U") playlist.isNotBlank() else server.isNotBlank() && username.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                    if (saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Guardar cuenta")
                }
                if (status.isNotBlank()) Text(status, color = Gold, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Tus cuentas", color = Color.White, fontWeight = FontWeight.Bold)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(accounts, key = { it.accountId }) { account ->
                Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(12.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AccountCircle, null, tint = Gold)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(account.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(if (account.name == "Súper Latino") "Incluida al instalar" else account.type.uppercase(), color = Muted, fontSize = 11.sp)
                    }
                    if (account.name == "Súper Latino") Text("PRE-CARGADA", color = Gold, fontSize = 9.sp)
                    IconButton(onClick = {
                        scope.launch {
                            repo.removeAccount(account.accountId)
                            accounts = repo.accounts()
                            status = "${account.name}: fuente retirada. El catálogo gratuito permanece intacto."
                        }
                    }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Eliminar ${account.name}", tint = Color(0xFFFF8A80))
                    }
                }
            }
        }
    }
}

@Composable private fun SettingsScreen(onExit: () -> Unit, onAccounts: () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Configuración", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        SettingsAction("Agregar o administrar cuentas", "Xtream, M3U y M3U Plus", onAccounts)
        SettingsAction("Actualizar catálogo", "Buscar cambios en canales y estaciones") {
            val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>().build()
            WorkManager.getInstance(context).enqueue(request)
        }
        SettingsAction("Salir de la aplicación", "Cerrar la app y cancelar tareas en segundo plano", onExit)
    }
}

@Composable private fun SettingsAction(title: String, subtitle: String, action: () -> Unit) {
    Surface(onClick = action, color = Panel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.SemiBold); Text(subtitle, color = Muted, fontSize = 12.sp) }
            Icon(Icons.Default.ChevronRight, null, tint = Gold)
        }
    }
}
