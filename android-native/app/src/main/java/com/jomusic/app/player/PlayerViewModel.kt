package com.jomusic.app.player

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.jomusic.app.BuildConfig
import com.jomusic.app.data.AppUpdateInfo
import com.jomusic.app.data.LANGUAGES
import com.jomusic.app.data.LanguageOption
import com.jomusic.app.data.LyricsResult
import com.jomusic.app.data.PlaylistCard
import com.jomusic.app.data.Track
import com.jomusic.app.data.YouTubeMusicRepo
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class RepeatMode { OFF, ALL, ONE }

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("jomusic_prefs", Context.MODE_PRIVATE)
    private var controller: MediaController? = null
    private var playJob: Job? = null
    private var suggestionJob: Job? = null
    private var lyricsJob: Job? = null
    private var sleepJob: Job? = null
    private var currentFallbacks: MutableList<String> = mutableListOf()
    private var hasRecoveredCurrentTrack = false
    private var lastLyricsTrackId: String? = null

    private val _userName = MutableStateFlow(prefs.getString("user_name", "") ?: "")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _downloadTreeUri = MutableStateFlow(prefs.getString("download_tree_uri", null))
    private val _downloadPathLabel = MutableStateFlow(formatTreeUriLabel(prefs.getString("download_tree_uri", null)))
    val downloadPathLabel: StateFlow<String> = _downloadPathLabel.asStateFlow()

    private val _selectedLang = MutableStateFlow(LANGUAGES.first())
    val selectedLang: StateFlow<LanguageOption> = _selectedLang.asStateFlow()

    private val _homePlaylists = MutableStateFlow<List<PlaylistCard>>(emptyList())
    val homePlaylists: StateFlow<List<PlaylistCard>> = _homePlaylists.asStateFlow()

    private val _homeTracks = MutableStateFlow<List<Track>>(emptyList())
    val homeTracks: StateFlow<List<Track>> = _homeTracks.asStateFlow()

    private val _loadingHome = MutableStateFlow(false)
    val loadingHome: StateFlow<Boolean> = _loadingHome.asStateFlow()

    private val _homeError = MutableStateFlow<String?>(null)
    val homeError: StateFlow<String?> = _homeError.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _searching = MutableStateFlow(false)
    val searching: StateFlow<Boolean> = _searching.asStateFlow()

    private val _openedPlaylistTitle = MutableStateFlow<String?>(null)
    val openedPlaylistTitle: StateFlow<String?> = _openedPlaylistTitle.asStateFlow()

    private val _openedPlaylistTracks = MutableStateFlow<List<Track>>(emptyList())
    val openedPlaylistTracks: StateFlow<List<Track>> = _openedPlaylistTracks.asStateFlow()

    private val _loadingPlaylist = MutableStateFlow(false)
    val loadingPlaylist: StateFlow<Boolean> = _loadingPlaylist.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _likedTracks = MutableStateFlow<List<Track>>(loadSavedLikedTracks())
    val likedTracks: StateFlow<List<Track>> = _likedTracks.asStateFlow()

    private val _likedIds = MutableStateFlow<Set<String>>(
        _likedTracks.value.map { it.id }.toSet()
    )
    val likedIds: StateFlow<Set<String>> = _likedIds.asStateFlow()

    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    private val _loadingLocal = MutableStateFlow(false)
    val loadingLocal: StateFlow<Boolean> = _loadingLocal.asStateFlow()

    private val _searchHistory = MutableStateFlow<List<String>>(loadSearchHistory())
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateCheckStatus = MutableStateFlow<String?>(null)
    val updateCheckStatus: StateFlow<String?> = _updateCheckStatus.asStateFlow()

    private val _lyrics = MutableStateFlow<LyricsResult?>(null)
    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    private val _loadingLyrics = MutableStateFlow(false)
    val loadingLyrics: StateFlow<Boolean> = _loadingLyrics.asStateFlow()

    private val _lyricsError = MutableStateFlow<String?>(null)
    val lyricsError: StateFlow<String?> = _lyricsError.asStateFlow()

    private val _sleepTimerLabel = MutableStateFlow<String?>(null)
    val sleepTimerLabel: StateFlow<String?> = _sleepTimerLabel.asStateFlow()

    private val _sleepEndOfSong = MutableStateFlow(false)
    val sleepEndOfSong: StateFlow<Boolean> = _sleepEndOfSong.asStateFlow()

    init {
        connectMediaController()
        loadHomeFeed(_selectedLang.value)
        startProgressPoller()
        checkForUpdates()
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener({
            val mc = future.get()
            controller = mc

            // Restore UI state if PlaybackService was already playing after app reopen
            mc.currentMediaItem?.let { item ->
                val meta = item.mediaMetadata
                val extras = meta.extras
                val restored = Track(
                    id = item.mediaId,
                    url = extras?.getString("track_url") ?: "https://www.youtube.com/watch?v=${item.mediaId}",
                    title = meta.title?.toString() ?: "JoMusic",
                    artist = meta.artist?.toString() ?: "",
                    thumbnailUrl = meta.artworkUri?.toString() ?: "",
                    durationSec = if (mc.duration > 0) mc.duration / 1000L else 0L,
                    isLocal = extras?.getBoolean("is_local", false) ?: false
                )
                _currentTrack.value = restored
                _isPlaying.value = mc.isPlaying
                _isBuffering.value = mc.playbackState == Player.STATE_BUFFERING
                _positionMs.value = mc.currentPosition.coerceAtLeast(0L)
                if (mc.duration > 0) _durationMs.value = mc.duration
                if (_queue.value.isEmpty()) {
                    _queue.value = listOf(restored)
                }
            }

            mc.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    _isBuffering.value = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_ENDED) {
                        if (_sleepEndOfSong.value) {
                            _sleepEndOfSong.value = false
                            _sleepTimerLabel.value = null
                            controller?.volume = 1.0f
                            controller?.pause()
                            _statusMessage.value = "Sleep timer stopped after song"
                        } else if (_repeatMode.value == RepeatMode.ONE) {
                            seekTo(0L)
                            controller?.play()
                        } else {
                            playNextInQueue()
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (playJob?.isActive == true) return
                    val track = _currentTrack.value
                    val nextFallback = currentFallbacks.removeFirstOrNull()
                    if (track != null && nextFallback != null) {
                        val resumeMs = _positionMs.value.coerceAtLeast(0L)
                        controller?.let { mc ->
                            mc.setMediaItem(buildMediaItem(track, nextFallback), resumeMs)
                            mc.prepare()
                            mc.play()
                        }
                        return
                    }
                    if (track != null && !track.isLocal && !hasRecoveredCurrentTrack) {
                        hasRecoveredCurrentTrack = true
                        val resumeMs = _positionMs.value.coerceAtLeast(0L)
                        val targetId = track.id
                        _isBuffering.value = true
                        _statusMessage.value = "Refreshing audio stream..."
                        playJob = viewModelScope.launch {
                            try {
                                val resolved = YouTubeMusicRepo.resolveStreamAndRadio(track.url)
                                if (_currentTrack.value?.id != targetId) return@launch
                                currentFallbacks = resolved.fallbackUrls.toMutableList()
                                controller?.let { mc ->
                                    mc.setMediaItem(buildMediaItem(track, resolved.audioUrl), resumeMs)
                                    mc.prepare()
                                    mc.play()
                                }
                            } catch (_: Exception) {
                                if (_currentTrack.value?.id != targetId) return@launch
                                _isBuffering.value = false
                                _isPlaying.value = false
                                _statusMessage.value = "Could not play this track, skipping..."
                                playNextInQueue()
                            }
                        }
                        return
                    }
                    _isBuffering.value = false
                    _isPlaying.value = false
                    _statusMessage.value = "Could not play this track, skipping..."
                    playNextInQueue()
                }
            })
        }, ContextCompat.getMainExecutor(app))
    }

    private fun startProgressPoller() {
        viewModelScope.launch {
            while (true) {
                controller?.let { mc ->
                    if (mc.isPlaying || mc.playbackState == Player.STATE_READY) {
                        _positionMs.value = mc.currentPosition.coerceAtLeast(0L)
                        val d = mc.duration
                        if (d > 0) _durationMs.value = d
                    }
                }
                delay(350)
            }
        }
    }

    fun saveUserName(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        prefs.edit().putString("user_name", clean).apply()
        _userName.value = clean
    }

    private fun formatTreeUriLabel(uriStr: String?): String {
        if (uriStr.isNullOrBlank()) return "Downloads/JoMusic"
        return try {
            val docId = DocumentsContract.getTreeDocumentId(Uri.parse(uriStr))
            when {
                docId.startsWith("primary:") -> {
                    val sub = docId.removePrefix("primary:").trim('/')
                    if (sub.isEmpty()) "Internal Storage" else sub
                }
                docId.contains(":") -> docId.substringAfter(":").trim('/').ifEmpty { "Selected Folder" }
                else -> docId
            }
        } catch (_: Exception) {
            "Selected Folder"
        }
    }

    fun setDownloadTreeUri(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { resolver.takePersistableUriPermission(uri, flags) }
        val uriStr = uri.toString()
        prefs.edit().putString("download_tree_uri", uriStr).apply()
        _downloadTreeUri.value = uriStr
        val label = formatTreeUriLabel(uriStr)
        _downloadPathLabel.value = label
        _statusMessage.value = "Download path set to $label"
    }

    fun clearUserName() {
        _userName.value = ""
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun selectLanguage(lang: LanguageOption) {
        _selectedLang.value = lang
        loadHomeFeed(lang)
    }

    fun loadHomeFeed(lang: LanguageOption = _selectedLang.value) {
        viewModelScope.launch {
            _loadingHome.value = true
            _homeError.value = null
            try {
                val playlists = YouTubeMusicRepo.searchPlaylists("${lang.queryPrefix} playlist")
                val tracks = YouTubeMusicRepo.searchSongs(lang.queryPrefix)
                _homePlaylists.value = playlists.take(12)
                _homeTracks.value = tracks.take(20)
            } catch (e: Exception) {
                _homeError.value = e.message ?: "Failed to load music"
            } finally {
                _loadingHome.value = false
            }
        }
    }

    fun onSearchQueryChanged(q: String) {
        _searchQuery.value = q
        suggestionJob?.cancel()
        if (q.trim().isEmpty()) {
            _suggestions.value = emptyList()
            _searchResults.value = emptyList()
            return
        }
        if (q.trim().length < 2) {
            _suggestions.value = emptyList()
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(180)
            try {
                _suggestions.value = YouTubeMusicRepo.getSuggestions(q)
            } catch (_: Exception) {}
        }
    }

    fun runSearch(query: String = _searchQuery.value) {
        val q = query.trim()
        if (q.isEmpty()) return
        suggestionJob?.cancel()
        _searchQuery.value = q
        _suggestions.value = emptyList()
        addToSearchHistory(q)
        viewModelScope.launch {
            _searching.value = true
            try {
                _searchResults.value = YouTubeMusicRepo.searchSongsAndVideos(q)
            } catch (e: Exception) {
                _statusMessage.value = "Search failed: ${e.message}"
            } finally {
                _searching.value = false
            }
        }
    }

    private fun loadSearchHistory(): List<String> {
        val raw = prefs.getString("search_history_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until minOf(arr.length(), 10)) {
                    val item = arr.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSearchHistory(list: List<String>) {
        val arr = JSONArray()
        list.take(10).forEach { arr.put(it) }
        prefs.edit().putString("search_history_json", arr.toString()).apply()
    }

    private fun addToSearchHistory(query: String) {
        val next = listOf(query) + _searchHistory.value.filterNot { it.equals(query, ignoreCase = true) }
        val trimmed = next.take(10)
        _searchHistory.value = trimmed
        saveSearchHistory(trimmed)
    }

    fun removeSearchHistoryItem(query: String) {
        val next = _searchHistory.value.filterNot { it == query }
        _searchHistory.value = next
        saveSearchHistory(next)
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        saveSearchHistory(emptyList())
    }

    fun checkForUpdates(manual: Boolean = false) {
        viewModelScope.launch {
            if (manual) {
                _updateCheckStatus.value = "Checking for updates..."
            }
            try {
                val update = YouTubeMusicRepo.checkLatestRelease(BuildConfig.VERSION_NAME)
                _availableUpdate.value = update
                if (manual) {
                    _updateCheckStatus.value = if (update == null) {
                        "Already up to date (v${BuildConfig.VERSION_NAME})"
                    } else {
                        "Update available: ${update.latestVersion}"
                    }
                }
            } catch (_: Exception) {
                if (manual) {
                    _updateCheckStatus.value = "Could not check for updates"
                }
            }
        }
    }

    fun dismissUpdate() {
        _availableUpdate.value = null
    }

    fun openPlaylist(card: PlaylistCard) {
        _openedPlaylistTitle.value = card.title
        _openedPlaylistTracks.value = emptyList()
        viewModelScope.launch {
            _loadingPlaylist.value = true
            try {
                _openedPlaylistTracks.value = YouTubeMusicRepo.getPlaylistTracks(card.url)
            } catch (e: Exception) {
                _statusMessage.value = "Could not load playlist: ${e.message}"
            } finally {
                _loadingPlaylist.value = false
            }
        }
    }

    fun closePlaylist() {
        _openedPlaylistTitle.value = null
        _openedPlaylistTracks.value = emptyList()
    }

    fun loadLocalTracks() {
        viewModelScope.launch {
            _loadingLocal.value = true
            try {
                _localTracks.value = YouTubeMusicRepo.scanLocalAudio(getApplication())
            } catch (e: Exception) {
                _statusMessage.value = "Could not scan local songs: ${e.message}"
            } finally {
                _loadingLocal.value = false
            }
        }
    }

    private fun buildMediaItem(track: Track, streamUri: String): MediaItem {
        val extras = Bundle().apply {
            putString("track_id", track.id)
            putString("track_url", track.url)
            putBoolean("is_local", track.isLocal)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle("JoMusic")
            .setArtworkUri(if (track.thumbnailUrl.isNotBlank()) Uri.parse(track.thumbnailUrl) else null)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(streamUri)
            .setMediaMetadata(metadata)
            .build()
    }

    fun playTrack(track: Track, customQueue: List<Track>? = null) {
        playJob?.cancel()
        currentFallbacks.clear()
        hasRecoveredCurrentTrack = false
        lyricsJob?.cancel()
        _lyrics.value = null
        _lyricsError.value = null
        lastLyricsTrackId = null
        controller?.pause()
        controller?.clearMediaItems()

        val targetId = track.id
        _currentTrack.value = track
        _isPlaying.value = false
        _isBuffering.value = true
        _positionMs.value = 0L
        _durationMs.value = track.durationSec * 1000L

        playJob = viewModelScope.launch {
            try {
                val streamUri: String
                val fullQueue: List<Track>

                if (track.isLocal) {
                    streamUri = track.url
                    fullQueue = if (!customQueue.isNullOrEmpty()) customQueue else _localTracks.value.ifEmpty { listOf(track) }
                } else {
                    val resolved = YouTubeMusicRepo.resolveStreamAndRadio(track.url)
                    if (_currentTrack.value?.id != targetId) return@launch
                    currentFallbacks = resolved.fallbackUrls.toMutableList()
                    streamUri = resolved.audioUrl
                    fullQueue = if (!customQueue.isNullOrEmpty()) {
                        customQueue
                    } else {
                        listOf(track) + resolved.relatedTracks.filter { it.id != track.id }
                    }
                }
                if (_currentTrack.value?.id != targetId) return@launch
                _queue.value = fullQueue

                val mediaItem = buildMediaItem(track, streamUri)

                controller?.let { mc ->
                    mc.setMediaItem(mediaItem)
                    mc.prepare()
                    mc.play()
                }
            } catch (e: Exception) {
                _isBuffering.value = false
                _statusMessage.value = "Playback error: ${e.message}"
            }
        }
    }

    fun loadLyricsForCurrentTrack(force: Boolean = false) {
        val track = _currentTrack.value ?: return
        if (!force && lastLyricsTrackId == track.id && (_lyrics.value != null || _loadingLyrics.value)) return
        lastLyricsTrackId = track.id
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _loadingLyrics.value = true
            _lyricsError.value = null
            try {
                val res = YouTubeMusicRepo.fetchLyrics(track.title, track.artist, track.durationSec)
                if (_currentTrack.value?.id != track.id) return@launch
                _lyrics.value = res
                if (res.syncedLines.isEmpty() && res.plainLyrics.isNullOrBlank()) {
                    _lyricsError.value = "No lyrics found for this track"
                }
            } catch (_: Exception) {
                if (_currentTrack.value?.id == track.id) {
                    _lyricsError.value = "Could not load lyrics"
                }
            } finally {
                if (_currentTrack.value?.id == track.id) {
                    _loadingLyrics.value = false
                }
            }
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        _sleepEndOfSong.value = false
        controller?.volume = 1.0f
        if (minutes <= 0) {
            _sleepTimerLabel.value = null
            return
        }
        val totalMs = minutes * 60_000L
        val fadeMs = 10_000L
        _statusMessage.value = "Sleep timer set for $minutes min"
        sleepJob = viewModelScope.launch {
            var remainingMs = totalMs
            while (remainingMs > 0L) {
                val totalSec = (remainingMs + 999L) / 1000L
                val m = totalSec / 60L
                val s = totalSec % 60L
                _sleepTimerLabel.value = "$m:${s.toString().padStart(2, '0')}"

                val stepMs = if (remainingMs <= fadeMs) 100L else 1000L
                if (remainingMs <= fadeMs) {
                    val vol = (remainingMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
                    controller?.volume = vol
                }
                delay(stepMs)
                remainingMs -= stepMs
            }
            controller?.pause()
            controller?.volume = 1.0f
            _sleepTimerLabel.value = null
            _statusMessage.value = "Sleep timer paused playback"
        }
    }

    fun setSleepEndOfSong() {
        sleepJob?.cancel()
        controller?.volume = 1.0f
        _sleepEndOfSong.value = true
        _sleepTimerLabel.value = "End of song"
        _statusMessage.value = "Music will stop after this song"
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        _sleepEndOfSong.value = false
        _sleepTimerLabel.value = null
        controller?.volume = 1.0f
        _statusMessage.value = "Sleep timer turned off"
    }

    fun togglePlayPause() {
        controller?.let { mc ->
            if (mc.isPlaying) mc.pause() else mc.play()
        }
    }

    fun seekTo(ms: Long) {
        controller?.seekTo(ms.coerceAtLeast(0L))
        _positionMs.value = ms.coerceAtLeast(0L)
    }

    fun toggleShuffle() {
        _shuffleEnabled.value = !_shuffleEnabled.value
    }

    fun cycleRepeatMode() {
        _repeatMode.value = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun playNextInQueue() {
        val list = _queue.value
        val cur = _currentTrack.value ?: return
        if (list.isEmpty()) return

        if (_shuffleEnabled.value && list.size > 1) {
            val candidates = list.filter { it.id != cur.id }
            val next = candidates.randomOrNull() ?: list.first()
            playTrack(next, list)
            return
        }

        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx >= 0 && idx + 1 < list.size) {
            playTrack(list[idx + 1], list)
        } else if (_repeatMode.value == RepeatMode.ALL) {
            playTrack(list.first(), list)
        }
    }

    fun playPrevInQueue() {
        val pos = _positionMs.value
        if (pos > 3500L) {
            seekTo(0L)
            return
        }
        val list = _queue.value
        val cur = _currentTrack.value ?: return
        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx > 0) {
            playTrack(list[idx - 1], list)
        }
    }

    private fun loadSavedLikedTracks(): List<Track> {
        val raw = prefs.getString("liked_tracks_json", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        Track(
                            id = obj.optString("id"),
                            url = obj.optString("url"),
                            title = obj.optString("title"),
                            artist = obj.optString("artist"),
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            durationSec = obj.optLong("durationSec", 0L),
                            isLocal = obj.optBoolean("isLocal", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLikedTracks(tracks: List<Track>) {
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("url", t.url)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("thumbnailUrl", t.thumbnailUrl)
                    put("durationSec", t.durationSec)
                    put("isLocal", t.isLocal)
                }
            )
        }
        prefs.edit().putString("liked_tracks_json", arr.toString()).apply()
    }

    fun toggleLike(track: Track) {
        val nextIds = _likedIds.value.toMutableSet()
        val nextTracks = _likedTracks.value.toMutableList()
        if (nextIds.contains(track.id)) {
            nextIds.remove(track.id)
            nextTracks.removeAll { it.id == track.id }
        } else {
            nextIds.add(track.id)
            nextTracks.add(0, track)
        }
        _likedIds.value = nextIds
        _likedTracks.value = nextTracks
        saveLikedTracks(nextTracks)
    }

    fun downloadTrack(track: Track) {
        viewModelScope.launch {
            val treeUri = _downloadTreeUri.value
            val pathLabel = _downloadPathLabel.value
            _statusMessage.value = "Downloading: ${track.title}"
            try {
                val file = YouTubeMusicRepo.downloadTrackToDevice(getApplication(), track, treeUri)
                _statusMessage.value = if (treeUri.isNullOrBlank()) {
                    "Downloading to $pathLabel/$file"
                } else {
                    "Saved to $pathLabel/$file"
                }
            } catch (e: Exception) {
                _statusMessage.value = "Download failed: ${e.message}"
            }
        }
    }
}
