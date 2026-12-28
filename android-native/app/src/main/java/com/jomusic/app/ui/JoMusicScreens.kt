package com.jomusic.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jomusic.app.R
import com.jomusic.app.data.LANGUAGES
import com.jomusic.app.data.PlaylistCard
import com.jomusic.app.data.Track
import com.jomusic.app.player.PlayerViewModel
import java.util.Calendar

private val BgBase = Color(0xFF08080A)
private val BgCard = Color(0xFF111115)
private val BgSurface = Color(0xFF18181E)
private val TextPrimary = Color(0xFFFAFAFA)
private val TextSecondary = Color(0xFFA1A1AA)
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
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(BgCard)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "JoMusic",
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "JoMusic",
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(22.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Your name", color = TextSecondary) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (name.isNotBlank()) onSubmit(name) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = BgSurface,
                    unfocusedContainerColor = BgSurface,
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
                    disabledContainerColor = BgSurface,
                    disabledContentColor = TextSecondary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Continue", fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun MainMusicShell(vm: PlayerViewModel, userName: String) {
    var activeTab by remember { mutableStateOf("home") } // home | search | liked
    var fullPlayerOpen by remember { mutableStateOf(false) }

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
    val positionMs by vm.positionMs.collectAsState()
    val durationMs by vm.durationMs.collectAsState()
    val queue by vm.queue.collectAsState()
    val likedIds by vm.likedIds.collectAsState()
    val likedTracks by vm.likedTracks.collectAsState()
    val statusMessage by vm.statusMessage.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatus()
        }
    }

    Scaffold(
        containerColor = BgBase,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.background(Color(0xFF0B0B0E))) {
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
                            positionMs = positionMs,
                            durationMs = durationMs,
                            onTogglePlay = { vm.togglePlayPause() },
                            onNext = { vm.playNextInQueue() },
                            onOpenFull = { fullPlayerOpen = true }
                        )
                    }
                }

                NavigationBar(
                    containerColor = Color(0xFF0B0B0E),
                    tonalElevation = 0.dp,
                    modifier = Modifier.height(60.dp)
                ) {
                    NavigationBarItem(
                        selected = activeTab == "home",
                        onClick = { activeTab = "home"; vm.closePlaylist() },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentWhite,
                            selectedTextColor = AccentWhite,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = BgSurface
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == "search",
                        onClick = { activeTab = "search" },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                        label = { Text("Search", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentWhite,
                            selectedTextColor = AccentWhite,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = BgSurface
                        )
                    )
                    NavigationBarItem(
                        selected = activeTab == "liked",
                        onClick = { activeTab = "liked" },
                        icon = { Icon(Icons.Default.Favorite, contentDescription = "Liked") },
                        label = { Text("Liked", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = AccentWhite,
                            selectedTextColor = AccentWhite,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = BgSurface
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BgBase)
        ) {
            // Top bar with logo + search
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                TextField(
                    value = searchQuery,
                    onValueChange = {
                        vm.onSearchQueryChanged(it)
                        activeTab = "search"
                    },
                    placeholder = { Text("Search songs, artists...", color = TextSecondary, fontSize = 13.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.onSearchQueryChanged("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { vm.runSearch() }),
                    colors = TextFieldDefaults.colors(
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedContainerColor = BgSurface,
                        unfocusedContainerColor = BgSurface,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                )
            }

            // Language bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                items(LANGUAGES) { lang ->
                    val selected = selectedLang.id == lang.id && activeTab == "home"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (selected) AccentWhite else BgSurface)
                            .clickable {
                                vm.closePlaylist()
                                vm.selectLanguage(lang)
                                activeTab = "home"
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = lang.label,
                            color = if (selected) BgBase else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // Content area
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
                    onDownload = { vm.downloadTrack(it) }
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
                    onEditName = { vm.clearUserName() },
                    onRetry = { vm.loadHomeFeed() },
                    onOpenPlaylist = { vm.openPlaylist(it) },
                    onPlayTrack = { t -> vm.playTrack(t) },
                    onLike = { vm.toggleLike(it) },
                    onDownload = { vm.downloadTrack(it) }
                )
                "search" -> SearchView(
                    suggestions = suggestions,
                    results = searchResults,
                    searching = searching,
                    currentTrack = currentTrack,
                    likedIds = likedIds,
                    onSelectSuggestion = { vm.runSearch(it) },
                    onPlayTrack = { t -> vm.playTrack(t) }, // builds auto-radio queue
                    onLike = { vm.toggleLike(it) },
                    onDownload = { vm.downloadTrack(it) }
                )
                "liked" -> LikedView(
                    tracks = likedTracks,
                    currentTrack = currentTrack,
                    likedIds = likedIds,
                    onPlayTrack = { t -> vm.playTrack(t, likedTracks) },
                    onLike = { vm.toggleLike(it) },
                    onDownload = { vm.downloadTrack(it) }
                )
            }
        }
    }

    if (fullPlayerOpen && currentTrack != null) {
        FullPlayerOverlay(
            track = currentTrack!!,
            queue = queue,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            positionMs = positionMs,
            durationMs = durationMs,
            isLiked = likedIds.contains(currentTrack!!.id),
            likedIds = likedIds,
            onClose = { fullPlayerOpen = false },
            onTogglePlay = { vm.togglePlayPause() },
            onNext = { vm.playNextInQueue() },
            onPrev = { vm.playPrevInQueue() },
            onSeek = { vm.seekTo(it) },
            onLike = { vm.toggleLike(it) },
            onDownload = { vm.downloadTrack(it) },
            onPlayQueueTrack = { t -> vm.playTrack(t, queue) }
        )
    }
}

@Composable
private fun HomeView(
    userName: String,
    playlists: List<PlaylistCard>,
    tracks: List<Track>,
    loading: Boolean,
    error: String?,
    currentTrack: Track?,
    likedIds: Set<String>,
    onEditName: () -> Unit,
    onRetry: () -> Unit,
    onOpenPlaylist: (PlaylistCard) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                Text(
                    text = "${timeGreeting()}, $userName",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEditName, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Change name", tint = TextSecondary, modifier = Modifier.size(16.dp))
                }
            }
        }

        if (loading) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp)
                }
            }
        } else if (error != null) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error, color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentWhite, contentColor = BgBase)
                    ) { Text("Retry") }
                }
            }
        } else {
            if (playlists.isNotEmpty()) {
                item {
                    Text("Playlists", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(playlists) { pl ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(BgCard)
                                    .clickable { onOpenPlaylist(pl) }
                                    .padding(10.dp)
                            ) {
                                AsyncImage(
                                    model = pl.thumbnailUrl,
                                    contentDescription = pl.title,
                                    modifier = Modifier
                                        .size(116.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(BgSurface),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(pl.title, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pl.subtitle, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (tracks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Top Songs", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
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
            }
        }
    }
}

@Composable
private fun SearchView(
    suggestions: List<String>,
    results: List<Track>,
    searching: Boolean,
    currentTrack: Track?,
    likedIds: Set<String>,
    onSelectSuggestion: (String) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (suggestions.isNotEmpty()) {
            items(suggestions) { sug ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(BgCard)
                        .clickable { onSelectSuggestion(sug) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(sug, color = TextPrimary, fontSize = 13.sp)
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
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Liked Songs", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        }
        if (tracks.isEmpty()) {
            item {
                Text("Tap the heart icon on any song to save it here.", color = TextSecondary, fontSize = 13.sp)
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
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                }
                Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        }
    }
}

@Composable
private fun TrackItemRow(
    track: Track,
    isActive: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onLike: () -> Unit,
    onDownload: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) BgSurface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = track.thumbnailUrl,
            contentDescription = track.title,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(BgCard),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) AccentWhite else TextPrimary,
                fontSize = 13.sp,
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
        IconButton(onClick = onDownload, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.Download, contentDescription = "Download", tint = TextSecondary, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onLike, modifier = Modifier.size(34.dp)) {
            Icon(
                if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                contentDescription = "Like",
                tint = if (isLiked) AccentWhite else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MiniPlayerBar(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenFull: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF101014))
            .clickable(onClick = onOpenFull)
    ) {
        val progress = if (durationMs > 0) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
        LinearProgressIndicator(
            progress = { progress },
            color = AccentWhite,
            trackColor = Color(0xFF23232A),
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = track.thumbnailUrl,
                contentDescription = track.title,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BgSurface),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isBuffering) {
                CircularProgressIndicator(color = AccentWhite, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            } else {
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = AccentWhite
                    )
                }
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = TextPrimary)
            }
        }
    }
}

@Composable
private fun FullPlayerOverlay(
    track: Track,
    queue: List<Track>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    isLiked: Boolean,
    likedIds: Set<String>,
    onClose: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onLike: (Track) -> Unit,
    onDownload: (Track) -> Unit,
    onPlayQueueTrack: (Track) -> Unit
) {
    var showQueue by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgBase)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Close", tint = TextPrimary, modifier = Modifier.size(28.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showQueue = false }) {
                    Text("Playing", color = if (!showQueue) AccentWhite else TextSecondary, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { showQueue = true }) {
                    Text("Up Next (${queue.size})", color = if (showQueue) AccentWhite else TextSecondary, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.width(40.dp))
        }

        if (!showQueue) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AsyncImage(
                    model = track.thumbnailUrl,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(280.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BgCard),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.height(26.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(track.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(track.artist, color = TextSecondary, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onDownload(track) }) {
                        Icon(Icons.Default.Download, contentDescription = "Download", tint = TextSecondary)
                    }
                    IconButton(onClick = { onLike(track) }) {
                        Icon(
                            if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) AccentWhite else TextSecondary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, maxDur),
                    onValueChange = { onSeek(it.toLong()) },
                    valueRange = 0f..maxDur,
                    colors = SliderDefaults.colors(
                        thumbColor = AccentWhite,
                        activeTrackColor = AccentWhite,
                        inactiveTrackColor = BgSurface
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatMs(positionMs), color = TextSecondary, fontSize = 12.sp)
                    Text(formatMs(durationMs), color = TextSecondary, fontSize = 12.sp)
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPrev, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = "Prev", tint = TextPrimary, modifier = Modifier.size(34.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(AccentWhite)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(color = BgBase, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                        } else {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = BgBase,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next", tint = TextPrimary, modifier = Modifier.size(34.dp))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(queue) { item ->
                    TrackItemRow(
                        track = item,
                        isActive = item.id == track.id,
                        isLiked = likedIds.contains(item.id),
                        onClick = { onPlayQueueTrack(item) },
                        onLike = { onLike(item) },
                        onDownload = { onDownload(item) }
                    )
                }
            }
        }
    }
}
