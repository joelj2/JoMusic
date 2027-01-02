package com.jomusic.app.data

import android.app.DownloadManager
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.net.URLEncoder

data class AppUpdateInfo(
    val latestVersion: String,
    val downloadUrl: String,
    val notes: String
)

data class ResolvedStream(
    val audioUrl: String,
    val fallbackUrls: List<String>,
    val extension: String,
    val bitrate: Int,
    val relatedTracks: List<Track>
)

data class LyricLine(
    val timeMs: Long,
    val text: String
)

data class LyricsResult(
    val syncedLines: List<LyricLine>,
    val plainLyrics: String?
)

object YouTubeMusicRepo {

    private val yt = ServiceList.YouTube
    private val http = OkHttpClient()

    private fun extractVideoId(url: String): String {
        val vMatch = Regex("[?&]v=([^&]+)").find(url)
        if (vMatch != null) return vMatch.groupValues[1]
        return url.substringAfterLast("/").substringBefore("?")
    }

    private fun bestThumb(item: StreamInfoItem): String {
        return item.thumbnails.maxByOrNull { it.width }?.url ?: ""
    }

    private fun bestThumb(item: PlaylistInfoItem): String {
        return item.thumbnails.maxByOrNull { it.width }?.url ?: ""
    }

    suspend fun searchSongs(query: String, filter: String = "music_songs"): List<Track> =
        withContext(Dispatchers.IO) {
            val extractor = yt.getSearchExtractor(query, listOf(filter), "")
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<StreamInfoItem>()
                .map { item ->
                    Track(
                        id = extractVideoId(item.url),
                        url = item.url,
                        title = item.name ?: "Untitled",
                        artist = item.uploaderName ?: "",
                        thumbnailUrl = bestThumb(item),
                        durationSec = item.duration.coerceAtLeast(0L)
                    )
                }
        }

    /**
     * Searches both official music songs and music videos / YouTube tracks so
     * songs uploaded as videos are also listed and played as audio-only.
     */
    suspend fun searchSongsAndVideos(query: String): List<Track> =
        withContext(Dispatchers.IO) {
            val combined = LinkedHashMap<String, Track>()
            for (filter in listOf("music_songs", "music_videos", "videos")) {
                try {
                    val items = searchSongs(query, filter)
                    for (t in items) {
                        combined.putIfAbsent(t.id, t)
                    }
                    if (combined.size >= 25 && filter != "music_songs") break
                } catch (_: Exception) {}
            }
            combined.values.toList()
        }

    suspend fun searchPlaylists(query: String): List<PlaylistCard> =
        withContext(Dispatchers.IO) {
            val extractor = yt.getSearchExtractor(query, listOf("music_playlists"), "")
            extractor.fetchPage()
            extractor.initialPage.items
                .filterIsInstance<PlaylistInfoItem>()
                .map { item ->
                    PlaylistCard(
                        url = item.url,
                        title = item.name ?: "Playlist",
                        subtitle = item.uploaderName ?: "JoMusic",
                        thumbnailUrl = bestThumb(item)
                    )
                }
        }

    suspend fun getPlaylistTracks(playlistUrl: String): List<Track> =
        withContext(Dispatchers.IO) {
            val info = PlaylistInfo.getInfo(yt, playlistUrl)
            info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { item ->
                    val vid = extractVideoId(item.url)
                    Track(
                        id = vid,
                        url = "https://www.youtube.com/watch?v=$vid",
                        title = item.name ?: "Untitled",
                        artist = item.uploaderName ?: "",
                        thumbnailUrl = bestThumb(item),
                        durationSec = item.duration.coerceAtLeast(0L)
                    )
                }
        }

    suspend fun getSuggestions(query: String): List<String> =
        withContext(Dispatchers.IO) {
            if (query.trim().length < 2) return@withContext emptyList()
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://suggestqueries-clients6.youtube.com/complete/search?client=youtube&ds=yt&q=$encoded"
            val req = Request.Builder().url(url).build()
            val body = http.newCall(req).execute().use { it.body?.string() ?: "" }
            val start = body.indexOf('[')
            val end = body.lastIndexOf(']')
            if (start < 0 || end <= start) return@withContext emptyList()
            val arr = JSONArray(body.substring(start, end + 1))
            val items = arr.optJSONArray(1) ?: return@withContext emptyList()
            buildList {
                for (i in 0 until minOf(items.length(), 7)) {
                    val text = items.optJSONArray(i)?.optString(0)
                    if (!text.isNullOrBlank()) add(text)
                }
            }
        }

    suspend fun resolveStreamAndRadio(trackUrl: String): ResolvedStream =
        withContext(Dispatchers.IO) {
            var lastErr: Exception? = null
            var info: StreamInfo? = null
            for (attempt in 1..2) {
                try {
                    info = StreamInfo.getInfo(yt, trackUrl)
                    break
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            val streamInfo = info ?: throw (lastErr ?: IllegalStateException("Failed to load track"))

            val audioCandidates = streamInfo.audioStreams
                .filter { !it.content.isNullOrBlank() && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .ifEmpty { streamInfo.audioStreams.filter { !it.content.isNullOrBlank() } }
                .sortedByDescending {
                    val m4aBonus = if (it.format == MediaFormat.M4A || it.format?.suffix == "m4a") 100000 else 0
                    m4aBonus + it.averageBitrate
                }
            val videoFallbacks = streamInfo.videoStreams
                .filter { !it.content.isNullOrBlank() && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
                .map { it.content }

            val allUrls = (audioCandidates.map { it.content } + videoFallbacks).distinct()
            if (allUrls.isEmpty()) {
                throw IllegalStateException("No playable audio stream found")
            }

            val primary = audioCandidates.firstOrNull()
            val ext = primary?.format?.suffix ?: "m4a"
            val bitrate = primary?.averageBitrate ?: 128

            val related = streamInfo.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { item ->
                    val vid = extractVideoId(item.url)
                    Track(
                        id = vid,
                        url = "https://www.youtube.com/watch?v=$vid",
                        title = item.name ?: "Untitled",
                        artist = item.uploaderName ?: "",
                        thumbnailUrl = bestThumb(item),
                        durationSec = item.duration.coerceAtLeast(0L)
                    )
                }

            ResolvedStream(
                audioUrl = allUrls.first(),
                fallbackUrls = allUrls.drop(1),
                extension = ext,
                bitrate = bitrate,
                relatedTracks = related
            )
        }

    suspend fun downloadTrackToDevice(
        context: Context,
        track: Track,
        downloadTreeUri: String? = null
    ): String =
        withContext(Dispatchers.IO) {
            val resolved = resolveStreamAndRadio(track.url)
            val rawName = if (track.artist.isNotBlank()) "${track.artist} - ${track.title}" else track.title
            val safeName = rawName.replace(Regex("[\\\\/:*?\"<>|]"), "").take(100).ifBlank { "track" }
            val fileName = "$safeName.${resolved.extension}"

            if (!downloadTreeUri.isNullOrBlank()) {
                val treeUri = Uri.parse(downloadTreeUri)
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(
                    treeUri,
                    DocumentsContract.getTreeDocumentId(treeUri)
                )
                val mimeType = when (resolved.extension.lowercase()) {
                    "m4a" -> "audio/mp4"
                    "webm" -> "audio/webm"
                    "mp3" -> "audio/mpeg"
                    else -> "audio/*"
                }
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    mimeType,
                    fileName
                ) ?: throw IllegalStateException("Cannot create file in selected folder")

                val urls = listOf(resolved.audioUrl) + resolved.fallbackUrls
                var saved = false
                var lastErr: Exception? = null
                for (url in urls) {
                    try {
                        val req = Request.Builder().url(url).build()
                        http.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful) {
                                throw IllegalStateException("HTTP ${resp.code}")
                            }
                            val body = resp.body ?: throw IllegalStateException("Empty body")
                            context.contentResolver.openOutputStream(createdUri)?.use { out ->
                                body.byteStream().copyTo(out)
                            } ?: throw IllegalStateException("Cannot open output stream")
                        }
                        saved = true
                        break
                    } catch (e: Exception) {
                        lastErr = e
                    }
                }
                if (!saved) {
                    runCatching { DocumentsContract.deleteDocument(context.contentResolver, createdUri) }
                    throw (lastErr ?: IllegalStateException("Download failed"))
                }
                return@withContext fileName
            }

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val req = DownloadManager.Request(Uri.parse(resolved.audioUrl))
                .setTitle(track.title)
                .setDescription("Downloading high-quality audio")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "JoMusic/$fileName")
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            dm.enqueue(req)
            fileName
        }

    suspend fun scanLocalAudio(context: Context): List<Track> =
        withContext(Dispatchers.IO) {
            val tracks = mutableListOf<Track>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.ALBUM_ID
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} >= 15000"
            val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol) ?: "Unknown Track"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Local Audio" else rawArtist
                    val durMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    val albumId = cursor.getLong(albumCol)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val artUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    )

                    tracks.add(
                        Track(
                            id = "local_$id",
                            url = contentUri.toString(),
                            title = title,
                            artist = artist,
                            thumbnailUrl = artUri.toString(),
                            durationSec = durMs / 1000L,
                            isLocal = true
                        )
                    )
                }
            }
            tracks
        }

    suspend fun checkLatestRelease(currentVersion: String): AppUpdateInfo? =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("https://api.github.com/repos/joelj2/JoMusic/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "JoMusic-Android")
                .build()
            val body = http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                res.body?.string() ?: return@withContext null
            }
            val json = JSONObject(body)
            val tag = json.optString("tag_name", "").removePrefix("v").trim()
            if (tag.isBlank() || !isNewerVersion(tag, currentVersion.removePrefix("v").trim())) {
                return@withContext null
            }
            val assets = json.optJSONArray("assets")
            var apkUrl = "https://github.com/joelj2/JoMusic/releases/latest/download/JoMusic.apk"
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "")
                    if (name.endsWith(".apk")) {
                        apkUrl = asset.optString("browser_download_url", apkUrl)
                        break
                    }
                }
            }
            AppUpdateInfo(
                latestVersion = "v$tag",
                downloadUrl = apkUrl,
                notes = json.optString("body", "").take(220)
            )
        }

    private fun isNewerVersion(latest: String, current: String): Boolean {
        val lParts = latest.split(".").map { it.toIntOrNull() ?: 0 }
        val cParts = current.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(lParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val l = lParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (l < c) return false
        }
        return false
    }

    private fun cleanForLyrics(text: String): String {
        return text
            .replace(Regex("\\s*[\\[(].*?[\\])]"), "")
            .replace(Regex("\\s*\\|.*$"), "")
            .replace(Regex("(?i)\\s*-\\s*(official|lyric|audio|video|music video).*$"), "")
            .trim()
    }

    private fun parseLrc(lrc: String): List<LyricLine> {
        val regex = Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?](.*)")
        val lines = mutableListOf<LyricLine>()
        for (rawLine in lrc.lines()) {
            val match = regex.find(rawLine.trim()) ?: continue
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val fracStr = match.groupValues[3]
            val fracMs = when (fracStr.length) {
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                3 -> fracStr.toLongOrNull() ?: 0L
                else -> 0L
            }
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                lines.add(LyricLine(timeMs = (min * 60L + sec) * 1000L + fracMs, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }

    suspend fun fetchLyrics(title: String, artist: String, durationSec: Long): LyricsResult =
        withContext(Dispatchers.IO) {
            val cleanTitle = cleanForLyrics(title).ifBlank { title }
            val cleanArtist = cleanForLyrics(artist).ifBlank { artist }

            fun queryJson(url: String): String? {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "JoMusic-Android")
                    .build()
                return http.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) null else res.body?.string()
                }
            }

            // 1. Exact get endpoint
            val exactUrl = buildString {
                append("https://lrclib.net/api/get?track_name=")
                append(URLEncoder.encode(cleanTitle, "UTF-8"))
                if (cleanArtist.isNotBlank()) {
                    append("&artist_name=")
                    append(URLEncoder.encode(cleanArtist, "UTF-8"))
                }
                if (durationSec > 0) {
                    append("&duration=")
                    append(durationSec)
                }
            }
            val exactBody = runCatching { queryJson(exactUrl) }.getOrNull()
            if (!exactBody.isNullOrBlank()) {
                val obj = JSONObject(exactBody)
                val synced = obj.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                val plain = obj.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                if (synced != null || plain != null) {
                    return@withContext LyricsResult(
                        syncedLines = synced?.let { parseLrc(it) } ?: emptyList(),
                        plainLyrics = plain
                    )
                }
            }

            // 2. Fallback search endpoint
            val searchQuery = if (cleanArtist.isNotBlank()) "$cleanTitle $cleanArtist" else cleanTitle
            val searchUrl = "https://lrclib.net/api/search?q=${URLEncoder.encode(searchQuery, "UTF-8")}"
            val searchBody = runCatching { queryJson(searchUrl) }.getOrNull()
            if (!searchBody.isNullOrBlank()) {
                val arr = JSONArray(searchBody)
                var bestPlain: String? = null
                for (i in 0 until arr.length()) {
                    val item = arr.getJSONObject(i)
                    val synced = item.optString("syncedLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                    val plain = item.optString("plainLyrics", "").takeIf { it.isNotBlank() && it != "null" }
                    if (synced != null) {
                        return@withContext LyricsResult(
                            syncedLines = parseLrc(synced),
                            plainLyrics = plain
                        )
                    }
                    if (bestPlain == null && plain != null) bestPlain = plain
                }
                if (bestPlain != null) {
                    return@withContext LyricsResult(emptyList(), bestPlain)
                }
            }

            LyricsResult(emptyList(), null)
        }
}
