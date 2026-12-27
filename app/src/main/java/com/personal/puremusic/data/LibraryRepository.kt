package com.personal.puremusic.data

import android.content.Context
import com.personal.puremusic.model.LibraryBackupPayload
import com.personal.puremusic.model.PlayerMenuSurface
import com.personal.puremusic.model.Playlist
import com.personal.puremusic.model.PreferredAudioQuality
import com.personal.puremusic.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class LibraryRepository(
    context: Context,
    private val sourceEngine: MusicSourceEngine
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("puremusic_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    private val cacheDir: File = File(appContext.filesDir, "AudioCache").apply { mkdirs() }
    private val downloadJobs = mutableMapOf<String, Job>()

    private val _favorites = MutableStateFlow<List<Track>>(loadList("favorites_json"))
    val favorites: StateFlow<List<Track>> = _favorites.asStateFlow()

    private val _playlists = MutableStateFlow<List<Playlist>>(loadList("playlists_json"))
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    private val _recentTracks = MutableStateFlow<List<Track>>(loadList("recent_json"))
    val recentTracks: StateFlow<List<Track>> = _recentTracks.asStateFlow()

    private val _cachedTracks = MutableStateFlow<List<Track>>(loadList("cached_tracks_json"))
    val cachedTracks: StateFlow<List<Track>> = _cachedTracks.asStateFlow()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _preferredQuality = MutableStateFlow(
        PreferredAudioQuality.fromRaw(prefs.getString("preferred_quality", PreferredAudioQuality.LOSSLESS.rawValue))
    )
    val preferredQuality: StateFlow<PreferredAudioQuality> = _preferredQuality.asStateFlow()

    private val _menuSurface = MutableStateFlow(
        PlayerMenuSurface.fromRaw(prefs.getString("player_menu_surface_v2", PlayerMenuSurface.GLASS.rawValue))
    )
    val menuSurface: StateFlow<PlayerMenuSurface> = _menuSurface.asStateFlow()

    private val _useCustomApi = MutableStateFlow(prefs.getBoolean("use_custom_api", false))
    val useCustomApi: StateFlow<Boolean> = _useCustomApi.asStateFlow()

    private val _customApiBaseUrl = MutableStateFlow(prefs.getString("custom_api_url", "").orEmpty())
    val customApiBaseUrl: StateFlow<String> = _customApiBaseUrl.asStateFlow()

    private val _dislikedKeys = MutableStateFlow(
        prefs.getStringSet("disliked_keys", emptySet())?.toSet() ?: emptySet()
    )
    val dislikedKeys: StateFlow<Set<String>> = _dislikedKeys.asStateFlow()

    fun setPreferredQuality(quality: PreferredAudioQuality) {
        _preferredQuality.value = quality
        prefs.edit().putString("preferred_quality", quality.rawValue).apply()
    }

    fun setMenuSurface(surface: PlayerMenuSurface) {
        _menuSurface.value = surface
        prefs.edit().putString("player_menu_surface_v2", surface.rawValue).apply()
    }

    fun setUseCustomApi(enabled: Boolean) {
        _useCustomApi.value = enabled
        prefs.edit().putBoolean("use_custom_api", enabled).apply()
    }

    fun setCustomApiBaseUrl(url: String) {
        _customApiBaseUrl.value = url
        prefs.edit().putString("custom_api_url", url).apply()
    }

    fun activeCustomApiUrl(): String? =
        if (_useCustomApi.value && _customApiBaseUrl.value.isNotBlank()) _customApiBaseUrl.value.trim() else null

    fun isFavorite(trackId: String): Boolean = _favorites.value.any { it.id == trackId }

    fun toggleFavorite(track: Track) {
        _favorites.update { list ->
            if (list.any { it.id == track.id }) list.filterNot { it.id == track.id }
            else listOf(track) + list
        }
        saveList("favorites_json", _favorites.value)
    }

    fun recordPlayed(track: Track) {
        _recentTracks.update { list ->
            (listOf(track) + list.filterNot { it.id == track.id }).take(50)
        }
        saveList("recent_json", _recentTracks.value)
    }

    fun dislike(track: Track) {
        _dislikedKeys.update { it + track.radioKey }
        prefs.edit().putStringSet("disliked_keys", _dislikedKeys.value).apply()
    }

    fun seedArtists(): List<String> {
        val counts = mutableMapOf<String, Int>()
        (_favorites.value + _recentTracks.value.take(20)).forEach { t ->
            t.artist.split("/", "、", ",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { artist ->
                counts[artist] = (counts[artist] ?: 0) + 1
            }
        }
        return counts.entries.sortedByDescending { it.value }.map { it.key }.take(6)
    }

    fun createPlaylist(name: String): Playlist {
        val trimmed = name.trim().ifBlank { "新建歌单" }
        val playlist = Playlist(name = trimmed)
        _playlists.update { listOf(playlist) + it }
        saveList("playlists_json", _playlists.value)
        return playlist
    }

    fun deletePlaylist(playlistId: String) {
        _playlists.update { it.filterNot { p -> p.id == playlistId } }
        saveList("playlists_json", _playlists.value)
    }

    fun addTrackToPlaylist(track: Track, playlistId: String) {
        _playlists.update { list ->
            list.map { pl ->
                if (pl.id == playlistId && pl.tracks.none { it.id == track.id }) {
                    pl.copy(tracks = pl.tracks + track)
                } else pl
            }
        }
        saveList("playlists_json", _playlists.value)
    }

    // MARK: - Offline Audio Cache

    fun localAudioFile(track: Track): File? {
        val safe = safeFileStem(track.id)
        val candidates = listOf("flac", "mp3", "m4a", "wav")
        return candidates.map { File(cacheDir, "$safe.$it") }.firstOrNull { it.exists() && it.length() > 100_000 }
    }

    fun isCached(track: Track): Boolean = localAudioFile(track) != null

    fun isDownloading(trackId: String): Boolean = _downloadProgress.value.containsKey(trackId)

    fun totalCacheSizeText(): String {
        val bytes = cacheDir.listFiles()?.sumOf { it.length() } ?: 0L
        val mb = bytes / (1024.0 * 1024.0)
        return String.format("%.1f MB", mb)
    }

    fun downloadTrack(track: Track) {
        if (isCached(track) || isDownloading(track.id)) return
        _downloadProgress.update { it + (track.id to 0.01f) }
        val job = scope.launch {
            try {
                val stream = sourceEngine.resolveStream(
                    track = track,
                    preferredQuality = _preferredQuality.value,
                    customApiBaseUrl = activeCustomApiUrl()
                )
                val best = stream.candidates.first()
                val reqBuilder = Request.Builder().url(best.url)
                best.headers.forEach { (k, v) -> reqBuilder.header(k, v) }
                val dest = File(cacheDir, "${safeFileStem(track.id)}.${best.fileExtension}")
                val temp = File(cacheDir, "${safeFileStem(track.id)}.part")

                sourceEngine.okHttpClient.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
                    val body = resp.body ?: throw IllegalStateException("Empty body")
                    val total = body.contentLength().coerceAtLeast(1L)
                    body.byteStream().use { input ->
                        FileOutputStream(temp).use { out ->
                            val buf = ByteArray(16 * 1024)
                            var copied = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                out.write(buf, 0, read)
                                copied += read
                                val progress = (copied.toFloat() / total.toFloat()).coerceIn(0.02f, 0.99f)
                                _downloadProgress.update { it + (track.id to progress) }
                            }
                        }
                    }
                }
                if (dest.exists()) dest.delete()
                temp.renameTo(dest)
                val savedTrack = track.copy(qualityLabel = best.qualityLabel)
                _cachedTracks.update { list -> listOf(savedTrack) + list.filterNot { it.id == track.id } }
                saveList("cached_tracks_json", _cachedTracks.value)
            } catch (_: Exception) {
                File(cacheDir, "${safeFileStem(track.id)}.part").delete()
            } finally {
                downloadJobs.remove(track.id)
                _downloadProgress.update { it - track.id }
            }
        }
        downloadJobs[track.id] = job
    }

    fun cancelDownload(trackId: String) {
        downloadJobs.remove(trackId)?.cancel()
        _downloadProgress.update { it - trackId }
        File(cacheDir, "${safeFileStem(trackId)}.part").delete()
    }

    fun deleteCache(track: Track) {
        localAudioFile(track)?.delete()
        _cachedTracks.update { it.filterNot { t -> t.id == track.id } }
        saveList("cached_tracks_json", _cachedTracks.value)
    }

    // MARK: - JSON Backup Export / Import (iOS-compatible schema)

    fun exportBackupJson(): String = json.encodeToString(
        LibraryBackupPayload(
            version = 1,
            favorites = _favorites.value,
            playlists = _playlists.value
        )
    )

    fun importBackupJson(raw: String): String {
        val payload = json.decodeFromString<LibraryBackupPayload>(raw)
        var addedFav = 0
        _favorites.update { existing ->
            val ids = existing.map { it.id }.toMutableSet()
            val merged = existing.toMutableList()
            payload.favorites.forEach { t ->
                if (ids.add(t.id)) {
                    merged.add(t)
                    addedFav++
                }
            }
            merged
        }
        saveList("favorites_json", _favorites.value)

        var addedPl = 0
        _playlists.update { existing ->
            val ids = existing.map { it.id }.toMutableSet()
            val merged = existing.toMutableList()
            payload.playlists.forEach { pl ->
                if (ids.add(pl.id)) {
                    merged.add(pl)
                    addedPl++
                }
            }
            merged
        }
        saveList("playlists_json", _playlists.value)
        return "已合并 $addedFav 首收藏、$addedPl 个歌单"
    }

    private fun safeFileStem(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private inline fun <reified T> loadList(key: String): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }

    private inline fun <reified T> saveList(key: String, list: List<T>) {
        prefs.edit().putString(key, json.encodeToString(list)).apply()
    }
}
