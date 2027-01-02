package com.jomusic.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.jomusic.app.BuildConfig
import com.jomusic.app.R
import com.jomusic.app.data.LANGUAGES
import com.jomusic.app.data.LyricsResult
import com.jomusic.app.data.PlaylistCard
import com.jomusic.app.data.Track
import com.jomusic.app.player.PlayerViewModel
import com.jomusic.app.player.RepeatMode
import java.util.Calendar

private val BgBase = Color(0xFF07070A)
private val GlassSurface = Color.White.copy(alpha = 0.08f)
private val GlassSurfaceStrong = Color.White.copy(alpha = 0.14f)
private val GlassBorder = Color.White.copy(alpha = 0.16f)
private val GlassDock = Color(0xFF14141B).copy(alpha = 0.86f)
private val TextPrimary = Color(0xFFFAFAFA)
private val TextSecondary = Color(0xFFB4B4BE)
private val AccentWhite = Color(0xFFFFFFFF)

private fun timeGreeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h in 5..11 -> "Good morning"
        h in 12..16 -> "Good afternoon"
        h in 17..20 -> "Good evening"
        else -> "Good night"
    }
}

private fun formatMs(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return "$m:${s.toString().padStart(2, '0')}"
}

private fun highResThumb(url: String): String {
    if (url.isBlank()) return url
    if (url.contains("lh3.googleusercontent.com") || url.contains("yt3.ggpht.com") || url.contains("yt3.googleusercontent.com")) {
        val replaced = url
            .replace(Regex("=w\\d+-h\\d+[^&?]*"), "=w1080-h1080-l90-rj")
            .replace(Regex("=s\\d+[^&?]*"), "=s1080")
        return if (replaced != url) replaced else "$url=w1080-h1080-l90-rj"
    }
    if (url.contains("i.ytimg.com/vi/")) {
        return url.replace(Regex("/(default|mqdefault|hqdefault|sddefault)\\.jpg"), "/maxresdefault.jpg")
    }
    return url
}

/**
 * Adds iPhone-like elastic rubber-band overscroll physics to vertical scrollable lists.
 */
private fun Modifier.elasticOverscroll(allowTopOverscroll: Boolean = true): Modifier = composed {
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }

    val connection = remember(allowTopOverscroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && offsetY.value != 0f) {
                    val unwinding = (offsetY.value < 0f && available.y > 0f) ||
                        (offsetY.value > 0f && available.y < 0f)
                    if (unwinding) {
                        val next = offsetY.value + available.y * 0.5f
                        val clamped = if (offsetY.value < 0f) next.coerceAtMost(0f) else next.coerceAtLeast(0f)
                        val consumedY = (clamped - offsetY.value) / 0.5f
                        scope.launch { offsetY.snapTo(clamped) }
                        return Offset(0f, consumedY)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    if (!allowTopOverscroll && available.y > 0f && offsetY.value >= 0f) {
                        return Offset.Zero
                    }
                    val damped = available.y * 0.35f
                    val minBound = -160f
                    val maxBound = if (allowTopOverscroll) 160f else 0f
                    val next = (offsetY.value + damped).coerceIn(minBound, maxBound)
                    scope.launch { offsetY.snapTo(next) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offsetY.value != 0f) {
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (offsetY.value != 0f) {
                    offsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer { translationY = offsetY.value }
}

@Composable
fun JoMusicRoot(vm: PlayerViewModel) {
    val userName by vm.userName.collectAsState()
    if (userName.isBlank()) {
        WelcomeScreen(onSubmit = { vm.saveUserName(it) })
    } else {
        MainMusicShell(vm = vm, userName = userName)
    }
}

@Composable
fun WelcomeScreen(onSubmit: (String) -> Unit) {
    var name by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBase)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Color(0xFF111115))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "JoMusic",
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "JoMusic",
                color = TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Your name", color = TextSecondary, fontSize = 14.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSubmit(name) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = Color(0xFF18181E),
                    unfocusedContainerColor = Color(0xFF18181E),
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSubmit(name) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AccentWhite,
                    contentColor = BgBase,
                    disabledContainerColor = Color(0xFF18181E),
                    disabledContentColor = TextSecondary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("Continue", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Made by Jo",
                color = TextSecondary.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun MainMusicShell(vm: PlayerViewModel, userName: String) {
    var activeTab by remember { mutableStateOf("home") } // home | search | local | liked
    var fullPlayerOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var showChangeNameDialog by remember { mutableStateOf(false) }
    var pendingDownloadTrack by remember { mutableStateOf<Track?>(null) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            vm.setDownloadTreeUri(uri)
        }
    }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }
    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) vm.loadLocalTracks()
    }

    LaunchedEffect(activeTab, hasAudioPermission) {
        if (activeTab == "local" && hasAudioPermission) {
            vm.loadLocalTracks()
        }
    }

    val selectedLang by vm.selectedLang.collectAsState()
    val homePlaylists by vm.homePlaylists.collectAsState()
    val homeTracks by vm.homeTracks.collectAsState()
    val loadingHome by vm.loadingHome.collectAsState()
    val homeError by vm.homeError.collectAsState()

    val searchQuery by vm.searchQuery.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val searching by vm.searching.collectAsState()

    val openedPlaylistTitle by vm.openedPlaylistTitle.collectAsState()
    val openedPlaylistTracks by vm.openedPlaylistTracks.collectAsState()
    val loadingPlaylist by vm.loadingPlaylist.collectAsState()

    val currentTrack by vm.currentTrack.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val queue by vm.queue.collectAsState()
    val likedIds by vm.likedIds.collectAsState()
    val likedTracks by vm.likedTracks.collectAsState()
    val localTracks by vm.localTracks.collectAsState()
    val loadingLocal by vm.loadingLocal.collectAsState()
    val shuffleEnabled by vm.shuffleEnabled.collectAsState()
    val repeatMode by vm.repeatMode.collectAsState()
    val searchHistory by vm.searchHistory.collectAsState()
    val downloadPathLabel by vm.downloadPathLabel.collectAsState()
    val availableUpdate by vm.availableUpdate.collectAsState()
    val updateCheckStatus by vm.updateCheckStatus.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val loadingLyrics by vm.loadingLyrics.collectAsState()
    val lyricsError by vm.lyricsError.collectAsState()
    val sleepTimerLabel by vm.sleepTimerLabel.collectAsState()
    val statusMessage by vm.statusMessage.collectAsState()

    BackHandler(enabled = fullPlayerOpen) {
        fullPlayerOpen = false
    }

    BackHandler(enabled = !fullPlayerOpen && menuOpen) {
        menuOpen = false
    }

    BackHandler(enabled = !fullPlayerOpen && !menuOpen && openedPlaylistTitle != null) {
        vm.closePlaylist()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatus()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(BgBase)) {
        // Whole-app song-synced color backlight
        currentTrack?.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { thumb ->
            AsyncImage(
                model = thumb,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(75.dp),
                contentScale = ContentScale.Crop,
                alpha = 0.28f
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    AnimatedVisibility(
                        visible = currentTrack != null,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut()
                    ) {
                        currentTrack?.let { track ->
                            MiniPlayerBar(
                                track = track,
                                isPlaying = isPlaying,
                                isBuffering = isBuffering,
                                positionFlow = vm.positionMs,
                                durationFlow = vm.durationMs,
                                onTogglePlay = { vm.togglePlayPause() },
                                onNext = { vm.playNextInQueue() },
                                onOpenFull = { fullPlayerOpen = true }
                            )
                        }
                    }

                    // Minimal solid dark bottom navigation bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .background(Color(0xFF0A0A0D))
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NavTabItem(
                            label = "Home",
                            icon = Icons.Default.Home,
                            selected = activeTab == "home",
                            onClick = { focusManager.clearFocus(); activeTab = "home"; vm.closePlaylist() }
                        )
                        NavTabItem(
                            label = "Search",
                            icon = Icons.Default.Search,
                            selected = activeTab == "search",
                            onClick = { activeTab = "search" }
                        )
                        NavTabItem(
                            label = "Local",
                            icon = Icons.Default.Folder,
                            selected = activeTab == "local",
                            onClick = { focusManager.clearFocus(); activeTab = "local"; vm.closePlaylist() }
                        )
                        NavTabItem(
                            label = "Liked",
                            icon = Icons.Default.Favorite,
                            selected = activeTab == "liked",
                            onClick = { focusManager.clearFocus(); activeTab = "liked"; vm.closePlaylist() }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // Top bar with logo + glass search
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo),
                        contentDescription = "JoMusic",
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { activeTab = "home"; vm.closePlaylist() },
                        contentScale = ContentScale.Crop
                    )
                    Spacer(Modifier.width(10.dp))
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(GlassSurface)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    "Search JoMusic...",
                                    color = TextSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = {
                                    vm.onSearchQueryChanged(it)
                                    vm.closePlaylist()
                                    activeTab = "search"
                                },
                                singleLine = true,
                                textStyle = TextStyle(color = TextPrimary, fontSize = 13.sp),
                                cursorBrush = SolidColor(AccentWhite),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    focusManager.clearFocus()
                                    vm.runSearch()
                                }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { state ->
                                        if (state.isFocused) {
                                            vm.closePlaylist()
                                            activeTab = "search"
                                        }
                                    }
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { vm.onSearchQueryChanged("") },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Clear",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    val gearRotation by animateFloatAsState(
                        targetValue = if (menuOpen) 90f else 0f,
                        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                        label = "gearRotation"
                    )
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            menuOpen = true
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = TextPrimary,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(gearRotation)
                        )
                    }
                }

                // Glass Language bar
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 6.dp)
                ) {
                    items(LANGUAGES) { lang ->
                        val selected = selectedLang.id == lang.id && activeTab == "home"
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) AccentWhite else GlassSurface)
                                .clickable {
                                    focusManager.clearFocus()
                                    vm.closePlaylist()
                                    vm.selectLanguage(lang)
                                    activeTab = "home"
                                }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = lang.label,
                                color = if (selected) BgBase else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Content area (clipped so elastic overscroll never overlaps search/language bar)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds()
                ) {
                    if (openedPlaylistTitle != null) {
                        PlaylistDetailView(
                            title = openedPlaylistTitle ?: "",
                            tracks = openedPlaylistTracks,
                            loading = loadingPlaylist,
                            currentTrack = currentTrack,
                            likedIds = likedIds,
                            onBack = { vm.closePlaylist() },
                            onPlayTrack = { t -> vm.playTrack(t, openedPlaylistTracks) },
                            onLike = { vm.toggleLike(it) },
                            onDownload = { pendingDownloadTrack = it }
                        )
                    } else when (activeTab) {
                        "home" -> HomeView(
                            userName = userName,
                            playlists = homePlaylists,
                            tracks = homeTracks,
                            loading = loadingHome,
                            error = homeError,
                            currentTrack = currentTrack,
                            likedIds = likedIds,
                            onRetry = { vm.loadHomeFeed() },
                            onOpenPlaylist = { vm.openPlaylist(it) },
                            onPlayTrack = { t -> vm.playTrack(t) },
                            onLike = { vm.toggleLike(it) },
                            onDownload = { pendingDownloadTrack = it }
                        )
                        "search" -> SearchView(
                            searchQuery = searchQuery,
                            history = searchHistory,
                            suggestions = suggestions,
                            results = searchResults,
                            searching = searching,
                            currentTrack = currentTrack,
                            likedIds = likedIds,
                            onSelectSuggestion = {
                                focusManager.clearFocus()
                                vm.runSearch(it)
                            },
                            onRemoveHistory = { vm.removeSearchHistoryItem(it) },
                            onClearHistory = { vm.clearSearchHistory() },
                            onPlayTrack = { t ->
                                focusManager.clearFocus()
                                vm.playTrack(t)
                            },
                            onLike = { vm.toggleLike(it) },
                            onDownload = { pendingDownloadTrack = it }
                        )
                        "local" -> LocalFolderView(
                            hasPermission = hasAudioPermission,
                            tracks = localTracks,
                            loading = loadingLocal,
                            currentTrack = currentTrack,
                            likedIds = likedIds,
                            onRequestPermission = { audioPermLauncher.launch(audioPermission) },
                            onRefresh = { vm.loadLocalTracks() },
                            onPlayTrack = { t -> vm.playTrack(t, localTracks) },
                            onLike = { vm.toggleLike(it) }
                        )
                        "liked" -> LikedView(
                            tracks = likedTracks,
                            currentTrack = currentTrack,
                            likedIds = likedIds,
                            onPlayTrack = { t -> vm.playTrack(t, likedTracks) },
                            onLike = { vm.toggleLike(it) },
                            onDownload = { pendingDownloadTrack = it }
                        )
                    }
                }
            }
        }

        // Animated Full-Screen Menu (Settings & About) sliding smoothly from the right
        AnimatedVisibility(
            visible = menuOpen,
            enter = slideInHorizontally(
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
            ) { it } + fadeIn(tween(260, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 0.96f,
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ),
            exit = slideOutHorizontally(
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
            ) { it } + fadeOut(tween(200, easing = FastOutSlowInEasing)) + scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(260, easing = FastOutSlowInEasing)
            )
        ) {
            SettingsMenuOverlay(
                userName = userName,
                downloadPathLabel = downloadPathLabel,
                updateCheckStatus = updateCheckStatus,
                searchHistoryCount = searchHistory.size,
                likedCount = likedTracks.size,
                localCount = localTracks.size,
                currentTrackThumbnail = currentTrack?.thumbnailUrl,
                onClose = { menuOpen = false },
                onChangeName = { showChangeNameDialog = true },
                onChangeDownloadFolder = { folderPickerLauncher.launch(null) },
                onClearSearchHistory = { vm.clearSearchHistory() },
                onCheckUpdates = { vm.checkForUpdates(manual = true) },
                onOpenReleases = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/joelj2/JoMusic/releases"))
                        )
                    }
                }
            )
        }

        // Animated Full-Screen Glass Player with Half-Page Art & Running Backlight
        AnimatedVisibility(
            visible = fullPlayerOpen && currentTrack != null,
            enter = slideInVertically(animationSpec = tween(260)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(animationSpec = tween(240)) { it } + fadeOut(tween(180))
        ) {
            currentTrack?.let { track ->
                FullPlayerOverlay(
                    track = track,
                    queue = queue,
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    positionFlow = vm.positionMs,
                    durationFlow = vm.durationMs,
                    isLiked = likedIds.contains(track.id),
                    likedIds = likedIds,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    lyrics = lyrics,
                    loadingLyrics = loadingLyrics,
                    lyricsError = lyricsError,
                    sleepTimerLabel = sleepTimerLabel,
                    onClose = { fullPlayerOpen = false },
                    onTogglePlay = { vm.togglePlayPause() },
                    onNext = { vm.playNextInQueue() },
                    onPrev = { vm.playPrevInQueue() },
                    onSeek = { vm.seekTo(it) },
                    onToggleShuffle = { vm.toggleShuffle() },
                    onCycleRepeat = { vm.cycleRepeatMode() },
                    onLike = { vm.toggleLike(it) },
                    onDownload = { pendingDownloadTrack = it },
                    onPlayQueueTrack = { t -> vm.playTrack(t, queue) },
                    onLoadLyrics = { vm.loadLyricsForCurrentTrack() },
                    onStartSleepTimer = { mins -> vm.startSleepTimer(mins) },
                    onSleepEndOfSong = { vm.setSleepEndOfSong() },
                    onCancelSleepTimer = { vm.cancelSleepTimer() }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        )

        // Change Name Dialog
        if (showChangeNameDialog) {
            var editedName by remember(userName) { mutableStateOf(userName) }
            AlertDialog(
                onDismissRequest = { showChangeNameDialog = false },
                containerColor = Color(0xFF14141B),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = { Text("Change Name", fontSize = 17.sp, fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it },
                        singleLine = true,
                        placeholder = { Text("Your name", color = TextSecondary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedBorderColor = AccentWhite,
                            unfocusedBorderColor = GlassBorder,
                            cursorColor = AccentWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = editedName.isNotBlank(),
                        onClick = {
                            vm.saveUserName(editedName)
                            showChangeNameDialog = false
                        }
                    ) {
                        Text("Save", color = AccentWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showChangeNameDialog = false }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // Download confirmation dialog
        pendingDownloadTrack?.let { trackToDownload ->
            AlertDialog(
                onDismissRequest = { pendingDownloadTrack = null },
                containerColor = Color(0xFF14141B),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text("Download Audio", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        "Save \"${trackToDownload.title}\" in highest available quality to $downloadPathLabel?",
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            vm.downloadTrack(trackToDownload)
                            pendingDownloadTrack = null
                        }
                    ) {
                        Text("Download", color = AccentWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDownloadTrack = null }) {
                        Text("Cancel", color = TextSecondary)
                    }
                }
            )
        }

        // In-app GitHub Release Update Dialog
        availableUpdate?.let { update ->
            AlertDialog(
                onDismissRequest = { vm.dismissUpdate() },
                containerColor = Color(0xFF14141B),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text("Update Available (${update.latestVersion})", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                },
                text = {
                    Text(
                        if (update.notes.isNotBlank()) update.notes else "A newer version of JoMusic is ready to download.",
                        fontSize = 13.sp
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.downloadUrl))
                            context.startActivity(intent)
                            vm.dismissUpdate()
                        }
                    ) {
                        Text("Update", color = AccentWhite, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { vm.dismissUpdate() }) {
                        Text("Later", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) AccentWhite else TextSecondary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = label,
            color = if (selected) AccentWhite else TextSecondary,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeView(
    userName: String,
    playlists: List<PlaylistCard>,
    tracks: List<Track>,
    loading: Boolean,
    error: String?,
    currentTrack: Track?,
    likedIds: Set<String>,
    onRetry: () -> Unit,
    onOpenPlaylist: (PlaylistCard) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        state = pullState,
        isRefreshing = loading,
        onRefresh = onRetry,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = loading,
                containerColor = Color(0xFF1C1C24),
                color = AccentWhite,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize().elasticOverscroll(allowTopOverscroll = false)
        ) {
        item {
            Text(
                text = "${timeGreeting()}, $userName",
                color = TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        if (!loading && error != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error, color = TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentWhite, contentColor = BgBase)
                    ) { Text("Retry", fontSize = 12.sp) }
                }
            }
        } else {
            if (playlists.isNotEmpty()) {
                item {
                    Text("Playlists", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(playlists, key = { it.url }) { pl ->
                            Column(
                                modifier = Modifier
                                    .width(128.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GlassSurface)
                                    .clickable { onOpenPlaylist(pl) }
                                    .padding(8.dp)
                            ) {
                                AsyncImage(
                                    model = pl.thumbnailUrl,
                                    contentDescription = pl.title,
                                    modifier = Modifier
                                        .size(112.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(GlassSurface),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(pl.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pl.subtitle, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (tracks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("Top Songs", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                items(tracks, key = { it.id }) { track ->
                    TrackItemRow(
                        track = track,
                        isActive = currentTrack?.id == track.id,
                        isLiked = likedIds.contains(track.id),
                        onClick = { onPlayTrack(track) },
                        onLike = { onLike(track) },
                        onDownload = { onDownload(track) }
                    )
                }
            }
            if (playlists.isNotEmpty() || tracks.isNotEmpty()) {
                item { EndOfListFooter() }
            }
        }
    }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocalFolderView(
    hasPermission: Boolean,
    tracks: List<Track>,
    loading: Boolean,
    currentTrack: Track?,
    likedIds: Set<String>,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit
) {
    val pullState = rememberPullToRefreshState()
    PullToRefreshBox(
        state = pullState,
        isRefreshing = loading && hasPermission,
        onRefresh = onRefresh,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = loading && hasPermission,
                containerColor = Color(0xFF1C1C24),
                color = AccentWhite,
                modifier = Modifier.align(Alignment.TopCenter)
            )
        },
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize().elasticOverscroll(allowTopOverscroll = false)
        ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            ) {
                Text(
                    "Local Songs",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (hasPermission) {
                    IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassSurface)
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Allow audio access to scan and play songs stored in your device folders (including Downloads/JoMusic).",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentWhite, contentColor = BgBase),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Allow Audio Access", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        } else if (!loading && tracks.isEmpty()) {
            item {
                Text("No local audio files found on this device.", color = TextSecondary, fontSize = 12.sp)
            }
        } else {
            items(tracks) { track ->
                TrackItemRow(
                    track = track,
                    isActive = currentTrack?.id == track.id,
                    isLiked = likedIds.contains(track.id),
                    onClick = { onPlayTrack(track) },
                    onLike = { onLike(track) },
                    onDownload = null
                )
            }
            if (tracks.isNotEmpty()) {
                item { EndOfListFooter() }
            }
        }
    }
    }
}

@Composable
private fun SearchView(
    searchQuery: String,
    history: List<String>,
    suggestions: List<String>,
    results: List<Track>,
    searching: Boolean,
    currentTrack: Track?,
    likedIds: Set<String>,
    onSelectSuggestion: (String) -> Unit,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize().elasticOverscroll()
    ) {
        if (searchQuery.isBlank() && history.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Recent Searches",
                        color = TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearHistory) {
                        Text("Clear", color = TextSecondary, fontSize = 12.sp)
                    }
                }
            }
            items(history, key = { "hist_$it" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF111115))
                        .clickable { onSelectSuggestion(item) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        item,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onRemoveHistory(item) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Remove", tint = TextSecondary, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            items(suggestions) { sug ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF111115))
                        .clickable { onSelectSuggestion(sug) }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(sug, color = TextPrimary, fontSize = 12.sp)
                }
            }
        }

        if (searching) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp)
                }
            }
        } else {
            items(results) { track ->
                TrackItemRow(
                    track = track,
                    isActive = currentTrack?.id == track.id,
                    isLiked = likedIds.contains(track.id),
                    onClick = { onPlayTrack(track) },
                    onLike = { onLike(track) },
                    onDownload = { onDownload(track) }
                )
            }
            if (results.isNotEmpty()) {
                item { EndOfListFooter() }
            }
        }
    }
}

@Composable
private fun LikedView(
    tracks: List<Track>,
    currentTrack: Track?,
    likedIds: Set<String>,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize().elasticOverscroll()
    ) {
        item {
            Text("Liked Songs", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        }
        if (tracks.isEmpty()) {
            item {
                Text("Tap the heart icon on any song to save it here.", color = TextSecondary, fontSize = 12.sp)
            }
        } else {
            items(tracks) { track ->
                TrackItemRow(
                    track = track,
                    isActive = currentTrack?.id == track.id,
                    isLiked = likedIds.contains(track.id),
                    onClick = { onPlayTrack(track) },
                    onLike = { onLike(track) },
                    onDownload = if (track.isLocal) null else { { onDownload(track) } }
                )
            }
        }
    }
}

@Composable
private fun PlaylistDetailView(
    title: String,
    tracks: List<Track>,
    loading: Boolean,
    currentTrack: Track?,
    likedIds: Set<String>,
    onBack: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize().elasticOverscroll()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(
                    title,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (tracks.isNotEmpty()) {
                    TextButton(onClick = { onPlayTrack(tracks.first()) }) {
                        Text("Play All", color = AccentWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp)
                }
            }
        } else {
            items(tracks) { track ->
                TrackItemRow(
                    track = track,
                    isActive = currentTrack?.id == track.id,
                    isLiked = likedIds.contains(track.id),
                    onClick = { onPlayTrack(track) },
                    onLike = { onLike(track) },
                    onDownload = { onDownload(track) }
                )
            }
            if (tracks.isNotEmpty()) {
                item { EndOfListFooter() }
            }
        }
    }
}

@Composable
private fun EndOfListFooter(text: String = "You're all caught up") {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = null,
            tint = TextSecondary.copy(alpha = 0.55f),
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = TextSecondary.copy(alpha = 0.6f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun TrackItemRow(
    track: Track,
    isActive: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onDownload: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) Color(0xFF18181E) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(GlassSurface),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) AccentWhite else TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onDownload != null) {
            IconButton(onClick = onDownload, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Download, contentDescription = "Download", tint = TextSecondary, modifier = Modifier.size(16.dp))
            }
        }
        IconButton(onClick = onLike, modifier = Modifier.size(32.dp)) {
            Icon(
                if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Like",
                tint = if (isLiked) AccentWhite else TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenFull: () -> Unit
) {
    val positionMs by positionFlow.collectAsState()
    val durationMs by durationFlow.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GlassDock)
            .clickable(onClick = onOpenFull)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(GlassSurface),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isBuffering) {
                CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
            } else {
                IconButton(onClick = onTogglePlay, modifier = Modifier.size(34.dp)) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = AccentWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }
        }
        val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { progress },
            color = AccentWhite,
            trackColor = Color.White.copy(alpha = 0.12f),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullPlayerOverlay(
    track: Track,
    queue: List<Track>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    durationFlow: kotlinx.coroutines.flow.StateFlow<Long>,
    isLiked: Boolean,
    likedIds: Set<String>,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    lyrics: LyricsResult?,
    loadingLyrics: Boolean,
    lyricsError: String?,
    sleepTimerLabel: String?,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onPlayQueueTrack: (Track) -> Unit,
    onLoadLyrics: () -> Unit,
    onStartSleepTimer: (Int) -> Unit,
    onSleepEndOfSong: () -> Unit,
    onCancelSleepTimer: () -> Unit
) {
    var playerTab by remember { mutableStateOf("playing") } // playing | lyrics | queue
    var showSleepDialog by remember { mutableStateOf(false) }
    var useFallbackThumb by remember(track.id) { mutableStateOf(false) }
    val hdThumbUrl = if (useFallbackThumb) track.thumbnailUrl else highResThumb(track.thumbnailUrl)
    val positionMs by positionFlow.collectAsState()
    val durationMs by durationFlow.collectAsState()
    var dragPos by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(playerTab, track.id) {
        if (playerTab == "lyrics") {
            onLoadLyrics()
        }
    }

    // Running backlight sync animation
    val infiniteTransition = rememberInfiniteTransition(label = "backlight")
    val haloRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart
        ),
        label = "haloRotation"
    )
    val haloPulse by infiniteTransition.animateFloat(
        initialValue = 0.38f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200),
            repeatMode = AnimRepeatMode.Reverse
        ),
        label = "haloPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        // Ambient full-screen color backlight
        if (hdThumbUrl.isNotBlank()) {
            AsyncImage(
                model = hdThumbUrl,
                contentDescription = null,
                onError = { useFallbackThumb = true },
                modifier = Modifier
                    .fillMaxSize()
                    .blur(75.dp),
                contentScale = ContentScale.Crop,
                alpha = if (isPlaying) 0.55f else 0.35f
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x55000000),
                            Color(0xCC07070A)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(GlassSurface)
                ) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimize", tint = TextPrimary, modifier = Modifier.size(22.dp))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(GlassSurface)
                        .padding(3.dp)
                ) {
                    listOf(
                        "playing" to "Playing",
                        "lyrics" to "Lyrics",
                        "queue" to "Up Next (${queue.size})"
                    ).forEach { (tabId, tabLabel) ->
                        val active = playerTab == tabId
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) AccentWhite else Color.Transparent)
                                .clickable { playerTab = tabId }
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                tabLabel,
                                color = if (active) BgBase else TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (sleepTimerLabel != null) AccentWhite else GlassSurface)
                        .clickable { showSleepDialog = true }
                        .padding(horizontal = if (sleepTimerLabel != null) 10.dp else 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Bedtime,
                            contentDescription = "Sleep Timer",
                            tint = if (sleepTimerLabel != null) BgBase else TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        if (sleepTimerLabel != null) {
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (sleepTimerLabel == "End of song") "End" else sleepTimerLabel,
                                color = BgBase,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (playerTab == "playing") {
                // Crisp HD poster with soft faded edges melting into the backlight
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.95f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (isPlaying) haloPulse * 0.45f else 0.14f),
                                        Color(0xFF93C5FD).copy(alpha = if (isPlaying) haloPulse * 0.25f else 0.06f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    AsyncImage(
                        model = hdThumbUrl,
                        contentDescription = track.title,
                        onError = { useFallbackThumb = true },
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(GlassSurface),
                        contentScale = ContentScale.Crop
                    )
                }

                // Bottom ~Half Glass Control Panel (borderless)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(GlassDock)
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                track.title,
                                color = TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                track.artist,
                                color = TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!track.isLocal) {
                            IconButton(onClick = { onDownload(track) }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.Download, contentDescription = "Download", tint = TextSecondary, modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(onClick = { onLike(track) }, modifier = Modifier.size(40.dp)) {
                            Icon(
                                if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) AccentWhite else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                    val displayPos = dragPos ?: positionMs.toFloat().coerceIn(0f, maxDur)
                    Slider(
                        value = displayPos,
                        onValueChange = { dragPos = it },
                        onValueChangeFinished = {
                            dragPos?.let { onSeek(it.toLong()) }
                            dragPos = null
                        },
                        valueRange = 0f..maxDur,
                        thumb = {
                            Box(
                                modifier = Modifier.size(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(AccentWhite)
                                )
                            }
                        },
                        track = { sliderState ->
                            val fraction = (sliderState.value / maxDur).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.16f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .fillMaxHeight()
                                            .background(AccentWhite)
                                    )
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatMs(displayPos.toLong()), color = TextSecondary, fontSize = 11.sp)
                        Text(formatMs(durationMs), color = TextSecondary, fontSize = 11.sp)
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(44.dp)) {
                            Icon(
                                Icons.Default.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffleEnabled) AccentWhite else TextSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Prev", tint = TextPrimary, modifier = Modifier.size(28.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(AccentWhite)
                                .clickable(onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isBuffering) {
                                CircularProgressIndicator(color = BgBase, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                            } else {
                                Icon(
                                    if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = BgBase,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(28.dp))
                        }
                        IconButton(onClick = onCycleRepeat, modifier = Modifier.size(44.dp)) {
                            Icon(
                                if (repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatMode != RepeatMode.OFF) AccentWhite else TextSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else if (playerTab == "lyrics") {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        loadingLyrics -> {
                            CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp)
                        }
                        lyrics != null && lyrics.syncedLines.isNotEmpty() -> {
                            val synced = lyrics.syncedLines
                            val activeIndex = synced.indexOfLast { it.timeMs <= positionMs + 250L }
                            val lyricsListState = rememberLazyListState()

                            LaunchedEffect(activeIndex) {
                                if (activeIndex >= 0) {
                                    lyricsListState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                                }
                            }

                            LazyColumn(
                                state = lyricsListState,
                                contentPadding = PaddingValues(vertical = 32.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.fillMaxSize().elasticOverscroll()
                            ) {
                                itemsIndexed(synced) { idx, line ->
                                    val isCurrent = idx == activeIndex
                                    Text(
                                        text = line.text,
                                        color = if (isCurrent) AccentWhite else TextSecondary.copy(alpha = 0.5f),
                                        fontSize = if (isCurrent) 20.sp else 16.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        lineHeight = if (isCurrent) 28.sp else 23.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSeek(line.timeMs) }
                                            .padding(vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        lyrics != null && !lyrics.plainLyrics.isNullOrBlank() -> {
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 24.dp),
                                modifier = Modifier.fillMaxSize().elasticOverscroll()
                            ) {
                                item {
                                    Text(
                                        text = lyrics.plainLyrics,
                                        color = TextPrimary.copy(alpha = 0.9f),
                                        fontSize = 16.sp,
                                        lineHeight = 25.sp
                                    )
                                }
                            }
                        }
                        else -> {
                            Text(
                                text = lyricsError ?: "No lyrics found for this track",
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp)
                        .elasticOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(queue, key = { it.id }) { item ->
                        TrackItemRow(
                            track = item,
                            isActive = item.id == track.id,
                            isLiked = likedIds.contains(item.id),
                            onClick = {
                                onPlayQueueTrack(item)
                                playerTab = "playing"
                            },
                            onLike = { onLike(item) },
                            onDownload = if (item.isLocal) null else { { onDownload(item) } }
                        )
                    }
                }
            }
        }

        if (showSleepDialog) {
            AlertDialog(
                onDismissRequest = { showSleepDialog = false },
                containerColor = Color(0xFF14141B),
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                title = {
                    Text(
                        text = if (sleepTimerLabel != null) "Sleep Timer ($sleepTimerLabel)" else "Sleep Timer",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 60).forEach { mins ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GlassSurface)
                                    .clickable {
                                        onStartSleepTimer(mins)
                                        showSleepDialog = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Bedtime, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("$mins minutes", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(GlassSurface)
                                .clickable {
                                    onSleepEndOfSong()
                                    showSleepDialog = false
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("End of current song", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                        if (sleepTimerLabel != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GlassSurfaceStrong)
                                    .clickable {
                                        onCancelSleepTimer()
                                        showSleepDialog = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = AccentWhite, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(10.dp))
                                Text("Turn Off Timer", color = AccentWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSleepDialog = false }) {
                        Text("Close", color = TextSecondary)
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsMenuOverlay(
    userName: String,
    downloadPathLabel: String,
    updateCheckStatus: String?,
    searchHistoryCount: Int,
    likedCount: Int,
    localCount: Int,
    currentTrackThumbnail: String?,
    onClose: () -> Unit,
    onChangeName: () -> Unit,
    onChangeDownloadFolder: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onCheckUpdates: () -> Unit,
    onOpenReleases: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBase)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        currentTrackThumbnail?.takeIf { it.isNotBlank() }?.let { thumb ->
            AsyncImage(
                model = thumb,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(80.dp),
                contentScale = ContentScale.Crop,
                alpha = 0.25f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .elasticOverscroll()
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(GlassSurface)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Settings & About",
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(18.dp))

            // Profile Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GlassSurface)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "JoMusic",
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(13.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userName.ifBlank { "Listener" },
                        color = TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "$likedCount liked • $localCount local",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                }
                TextButton(
                    onClick = onChangeName,
                    colors = ButtonDefaults.textButtonColors(
                        containerColor = GlassSurfaceStrong,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text("Edit", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(22.dp))

            // Settings Section
            Text(
                text = "SETTINGS",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Default.Download,
                title = "Download Path",
                subtitle = downloadPathLabel,
                onClick = onChangeDownloadFolder
            )

            Spacer(Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Default.History,
                title = "Clear Search History",
                subtitle = if (searchHistoryCount > 0) "$searchHistoryCount saved searches" else "No saved searches",
                onClick = onClearSearchHistory
            )

            Spacer(Modifier.height(22.dp))

            // Updates & About Section
            Text(
                text = "ABOUT",
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Default.SystemUpdate,
                title = "Check for Updates",
                subtitle = updateCheckStatus ?: "Installed version v${BuildConfig.VERSION_NAME}",
                onClick = onCheckUpdates
            )

            Spacer(Modifier.height(10.dp))

            MenuActionRow(
                icon = Icons.Default.OpenInNew,
                title = "GitHub Releases",
                subtitle = "github.com/joelj2/JoMusic",
                onClick = onOpenReleases
            )

            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(GlassSurface)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "JoMusic",
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Made by Jo",
                    color = TextSecondary.copy(alpha = 0.75f),
                    fontSize = 11.sp
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(GlassSurface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(GlassSurfaceStrong),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onClick != null) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
