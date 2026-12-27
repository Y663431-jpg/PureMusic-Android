package com.personal.puremusic.service

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.personal.puremusic.PureMusicApplication
import com.personal.puremusic.data.LibraryRepository
import com.personal.puremusic.data.MusicSourceEngine
import com.personal.puremusic.model.AudioStreamCandidate
import com.personal.puremusic.model.LyricLine
import com.personal.puremusic.model.PlaybackMode
import com.personal.puremusic.model.SleepTimerOption
import com.personal.puremusic.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.random.Random

data class PlaybackProgress(
    val currentTimeSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val currentLyricIndex: Int = 0
)

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val isPlayingFromCache: Boolean = false,
    val currentQualityLabel: String = "未播放",
    val currentSourceName: String = "",
    val availableCandidates: List<AudioStreamCandidate> = emptyList(),
    val activeCandidateId: String? = null,
    val playbackMode: PlaybackMode = PlaybackMode.LIST_LOOP,
    val sleepTimerOption: SleepTimerOption = SleepTimerOption.OFF,
    val sleepTimerRemainingSec: Int? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val isFetchingLyrics: Boolean = false,
    val roaming: Boolean = false,
    val preparingRadio: Boolean = false,
    val radioReason: String = "私人漫游",
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class AudioPlayerController(
    private val context: Context,
    private val sourceEngine: MusicSourceEngine,
    private val library: LibraryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private var generation = UUID.randomUUID()
    private var loadJob: Job? = null
    private var lyricsJob: Job? = null
    private var sleepJob: Job? = null
    private var radioRefillJob: Job? = null

    private var remainingCandidates: List<AudioStreamCandidate> = emptyList()
    private val radioReasons = mutableMapOf<String, String>()
    private var playbackPausedByUser = false
    private var streamFailed = false
    private var retryCount = 0

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_READY -> {
                        streamFailed = false
                        retryCount = 0
                        val durSec = exoPlayer.duration.takeIf { it > 0 }?.div(1000.0)
                        if (durSec != null) {
                            _progress.update { it.copy(durationSec = durSec) }
                        }
                        _state.update { cur ->
                            cur.copy(
                                isLoading = false,
                                errorMessage = null
                            )
                        }
                    }
                    Player.STATE_BUFFERING -> {
                        _state.update { it.copy(isLoading = true) }
                    }
                    Player.STATE_ENDED -> {
                        if (!playbackPausedByUser) {
                            if (_state.value.sleepTimerOption == SleepTimerOption.END_OF_TRACK) {
                                setSleepTimer(SleepTimerOption.OFF)
                                pause()
                            } else {
                                nextTrack(userInitiated = false)
                            }
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                handlePlaybackError(error)
            }
        })

        startProgressTicker()
        observeNetworkRecovery()
    }

    private fun startProgressTicker() {
        scope.launch {
            while (isActive) {
                delay(250)
                val cur = _state.value
                if (cur.currentTrack != null && cur.isPlaying) {
                    val posSec = (exoPlayer.currentPosition.coerceAtLeast(0L)) / 1000.0
                    val durSec = exoPlayer.duration.takeIf { it > 0 }?.div(1000.0)
                        ?: _progress.value.durationSec
                    val activeLyric = computeActiveLyricIndex(cur.lyrics, posSec)
                    _progress.value = PlaybackProgress(
                        currentTimeSec = posSec,
                        durationSec = durSec,
                        currentLyricIndex = activeLyric
                    )
                }
            }
        }
    }

    private fun observeNetworkRecovery() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        runCatching {
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch {
                        if (streamFailed && !playbackPausedByUser && _state.value.currentTrack != null) {
                            retryCount = 0
                            reconnectCurrentTrack()
                        }
                    }
                }
            })
        }
    }

    fun startRadio() {
        if (_state.value.preparingRadio) return
        if (_state.value.roaming) {
            if (!_state.value.isPlaying) resume()
            return
        }
        _state.update { it.copy(preparingRadio = true, errorMessage = null) }
        fillRadio(firstBatch = true)
    }

    fun leaveRadio() {
        radioRefillJob?.cancel()
        radioRefillJob = null
        radioReasons.clear()
        _state.update { it.copy(roaming = false, preparingRadio = false, radioReason = "私人漫游") }
    }

    private fun fillRadio(firstBatch: Boolean) {
        if (radioRefillJob?.isActive == true) return
        radioRefillJob = scope.launch {
            val excluded = library.dislikedKeys.value + _state.value.queue.map { it.radioKey }
            val picks = sourceEngine.fetchRadioBatch(library.seedArtists(), excluded)
            if (picks.isEmpty()) {
                _state.update {
                    it.copy(
                        preparingRadio = false,
                        errorMessage = if (firstBatch) "暂时无法获取私人漫游推荐，请稍后重试" else it.errorMessage
                    )
                }
                return@launch
            }
            picks.forEach { radioReasons[it.track.id] = it.reason }
            val newTracks = picks.map { it.track }
            if (firstBatch) {
                _state.update {
                    it.copy(
                        queue = newTracks,
                        currentIndex = 0,
                        roaming = true,
                        preparingRadio = false
                    )
                }
                startPlayingTrack(newTracks.first())
            } else {
                _state.update { it.copy(queue = it.queue + newTracks) }
            }
        }
    }

    fun dislikeCurrentTrack() {
        val cur = _state.value
        val track = cur.currentTrack ?: return
        if (!cur.roaming) return
        library.dislike(track)
        nextTrack(userInitiated = false)
    }

    fun play(track: Track, inList: List<Track>? = null) {
        leaveRadio()
        val currentQueue = _state.value.queue
        val (nextQueue, nextIndex) = if (!inList.isNullOrEmpty()) {
            val idx = inList.indexOfFirst { it.id == track.id }
            if (idx >= 0) inList to idx else (listOf(track) + inList) to 0
        } else {
            val idx = currentQueue.indexOfFirst { it.id == track.id }
            if (idx >= 0) currentQueue to idx else (listOf(track) + currentQueue) to 0
        }
        _state.update { it.copy(queue = nextQueue, currentIndex = nextIndex) }
        startPlayingTrack(track)
    }

    fun playQueueAt(index: Int) {
        val q = _state.value.queue
        if (index !in q.indices) return
        _state.update { it.copy(currentIndex = index) }
        startPlayingTrack(q[index])
    }

    fun appendToQueue(track: Track) {
        _state.update { cur ->
            if (cur.queue.any { it.id == track.id }) cur else cur.copy(queue = cur.queue + track)
        }
    }

    fun removeFromQueue(index: Int) {
        val cur = _state.value
        if (index !in cur.queue.indices) return
        val newQueue = cur.queue.toMutableList().apply { removeAt(index) }
        if (newQueue.isEmpty()) {
            stop()
            return
        }
        val currentId = cur.currentTrack?.id
        val newIdx = newQueue.indexOfFirst { it.id == currentId }
        if (newIdx >= 0) {
            _state.update { it.copy(queue = newQueue, currentIndex = newIdx) }
        } else {
            val clamped = index.coerceIn(0, newQueue.lastIndex)
            _state.update { it.copy(queue = newQueue, currentIndex = clamped) }
            startPlayingTrack(newQueue[clamped])
        }
    }

    fun togglePlayPause() {
        val cur = _state.value
        if (cur.currentTrack == null) return
        if (!playbackPausedByUser && (cur.isPlaying || cur.isLoading)) {
            pause()
        } else {
            resume()
        }
    }

    fun pause() {
        playbackPausedByUser = true
        exoPlayer.pause()
        _state.update { it.copy(isPlaying = false) }
    }

    fun resume() {
        val cur = _state.value
        if (cur.currentTrack == null) return
        playbackPausedByUser = false
        if (streamFailed || exoPlayer.currentMediaItem == null) {
            reconnectCurrentTrack()
            return
        }
        exoPlayer.play()
        _state.update { it.copy(isPlaying = true, errorMessage = null) }
    }

    fun stop() {
        loadJob?.cancel()
        lyricsJob?.cancel()
        leaveRadio()
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        _state.value = PlayerUiState()
        _progress.value = PlaybackProgress()
    }

    fun seekTo(seconds: Double) {
        val clamped = seconds.coerceAtLeast(0.0)
        val targetMs = (clamped * 1000.0).toLong()
        exoPlayer.seekTo(targetMs)
        val lyrics = _state.value.lyrics
        _progress.update { cur ->
            cur.copy(
                currentTimeSec = clamped,
                currentLyricIndex = computeActiveLyricIndex(lyrics, clamped)
            )
        }
    }

    fun nextTrack(userInitiated: Boolean = true) {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        if (!userInitiated && !cur.roaming && cur.playbackMode == PlaybackMode.SINGLE_LOOP) {
            seekTo(0.0)
            exoPlayer.play()
            return
        }
        val nextIndex = when {
            cur.roaming -> {
                val candidate = (cur.currentIndex + 1 until cur.queue.size).firstOrNull { idx ->
                    cur.queue[idx].radioKey !in library.dislikedKeys.value
                }
                if (candidate != null) candidate else {
                    fillRadio(firstBatch = false)
                    (cur.currentIndex + 1) % cur.queue.size
                }
            }
            cur.playbackMode == PlaybackMode.SHUFFLE && cur.queue.size > 1 -> {
                var r = Random.nextInt(cur.queue.size)
                if (r == cur.currentIndex) r = (cur.currentIndex + 1) % cur.queue.size
                r
            }
            else -> (cur.currentIndex + 1) % cur.queue.size
        }
        _state.update { it.copy(currentIndex = nextIndex) }
        if (cur.roaming && cur.queue.size - nextIndex <= 4) {
            fillRadio(firstBatch = false)
        }
        startPlayingTrack(cur.queue[nextIndex])
    }

    fun previousTrack() {
        val cur = _state.value
        if (cur.queue.isEmpty()) return
        if (_progress.value.currentTimeSec > 5.0) {
            seekTo(0.0)
            return
        }
        val prevIndex = (cur.currentIndex - 1 + cur.queue.size) % cur.queue.size
        _state.update { it.copy(currentIndex = prevIndex) }
        startPlayingTrack(cur.queue[prevIndex])
    }

    fun cyclePlaybackMode() {
        if (_state.value.roaming) {
            leaveRadio()
            return
        }
        _state.update { it.copy(playbackMode = it.playbackMode.next()) }
    }

    fun switchQuality(candidate: AudioStreamCandidate) {
        val resumeSec = _progress.value.currentTimeSec
        remainingCandidates = emptyList()
        playCandidate(candidate, seekSec = resumeSec)
    }

    fun reloadForPreferredQuality() {
        val track = _state.value.currentTrack ?: return
        if (_state.value.isPlayingFromCache) return
        reconnectCurrentTrack()
    }

    fun setSleepTimer(option: SleepTimerOption) {
        sleepJob?.cancel()
        sleepJob = null
        if (option == SleepTimerOption.OFF || option == SleepTimerOption.END_OF_TRACK) {
            _state.update { it.copy(sleepTimerOption = option, sleepTimerRemainingSec = null) }
            return
        }
        var remaining = option.minutes * 60
        _state.update { it.copy(sleepTimerOption = option, sleepTimerRemainingSec = remaining) }
        sleepJob = scope.launch {
            while (remaining > 0) {
                delay(1000)
                remaining -= 1
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            _state.update { it.copy(sleepTimerOption = SleepTimerOption.OFF, sleepTimerRemainingSec = null) }
            pause()
        }
    }

    private fun startPlayingTrack(track: Track) {
        ensureServiceStarted()
        loadJob?.cancel()
        lyricsJob?.cancel()
        generation = UUID.randomUUID()
        val token = generation
        playbackPausedByUser = false
        streamFailed = false
        retryCount = 0
        remainingCandidates = emptyList()

        exoPlayer.pause()
        exoPlayer.clearMediaItems()
        library.recordPlayed(track)

        _progress.value = PlaybackProgress(
            currentTimeSec = 0.0,
            durationSec = track.duration,
            currentLyricIndex = 0
        )
        _state.update {
            it.copy(
                currentTrack = track,
                isLoading = true,
                isPlaying = false,
                isPlayingFromCache = false,
                currentQualityLabel = "探测高音质...",
                currentSourceName = track.platformDisplayName,
                availableCandidates = emptyList(),
                activeCandidateId = null,
                lyrics = emptyList(),
                isFetchingLyrics = true,
                radioReason = radioReasons[track.id] ?: "私人漫游",
                errorMessage = null
            )
        }

        fetchLyrics(track, token)
        resolveAndPlay(track, seekSec = 0.0, token = token)
    }

    private fun reconnectCurrentTrack() {
        val track = _state.value.currentTrack ?: return
        val resumeSec = _progress.value.currentTimeSec
        loadJob?.cancel()
        generation = UUID.randomUUID()
        val token = generation
        streamFailed = false
        _state.update { it.copy(isLoading = true, errorMessage = null) }
        resolveAndPlay(track, seekSec = resumeSec, token = token)
    }

    private fun resolveAndPlay(track: Track, seekSec: Double, token: UUID) {
        loadJob = scope.launch {
            val localFile: File? = library.localAudioFile(track)
            if (localFile != null) {
                if (generation != token) return@launch
                _state.update {
                    it.copy(
                        isPlayingFromCache = true,
                        currentQualityLabel = track.qualityLabel ?: "离线高音质",
                        currentSourceName = "本地缓存",
                        errorMessage = null
                    )
                }
                playLocalFile(track, localFile, seekSec)
                return@launch
            }

            try {
                val stream = sourceEngine.resolveStream(
                    track = track,
                    preferredQuality = library.preferredQuality.value,
                    customApiBaseUrl = library.activeCustomApiUrl()
                )
                if (generation != token) return@launch
                val candidates = stream.candidates
                remainingCandidates = candidates.drop(1)
                _state.update { it.copy(availableCandidates = candidates) }
                playCandidate(candidates.first(), seekSec = seekSec)
            } catch (e: Exception) {
                if (generation != token) return@launch
                streamFailed = true
                _state.update {
                    it.copy(
                        isLoading = false,
                        isPlaying = false,
                        currentQualityLabel = "加载失败",
                        errorMessage = e.localizedMessage ?: "音源解析失败"
                    )
                }
            }
        }
    }

    private fun playLocalFile(track: Track, file: File, seekSec: Double) {
        val mediaItem = MediaItem.Builder()
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(buildMetadata(track))
            .build()
        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        if (seekSec > 0.5) exoPlayer.seekTo((seekSec * 1000.0).toLong())
        if (!playbackPausedByUser) exoPlayer.play()
    }

    private fun playCandidate(candidate: AudioStreamCandidate, seekSec: Double) {
        val track = _state.value.currentTrack ?: return
        _state.update {
            it.copy(
                activeCandidateId = candidate.id,
                currentQualityLabel = candidate.qualityLabel,
                currentSourceName = candidate.sourceName,
                isLoading = true,
                errorMessage = null
            )
        }

        val okHttpFactory = OkHttpDataSource.Factory(sourceEngine.okHttpClient).apply {
            if (candidate.headers.isNotEmpty()) {
                setDefaultRequestProperties(candidate.headers)
            }
        }
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(
            MediaItem.Builder()
                .setUri(Uri.parse(candidate.url))
                .setMediaMetadata(buildMetadata(track))
                .build()
        )
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        if (seekSec > 0.5) exoPlayer.seekTo((seekSec * 1000.0).toLong())
        if (!playbackPausedByUser) exoPlayer.play()
    }

    private fun handlePlaybackError(error: PlaybackException) {
        val next = remainingCandidates.firstOrNull()
        if (next != null) {
            remainingCandidates = remainingCandidates.drop(1)
            playCandidate(next, seekSec = _progress.value.currentTimeSec)
            return
        }
        if (retryCount < 1 && !playbackPausedByUser && _state.value.currentTrack != null) {
            retryCount += 1
            reconnectCurrentTrack()
            return
        }
        streamFailed = true
        val reason = error.cause?.localizedMessage ?: error.localizedMessage ?: "音频流连接失败"
        _state.update {
            it.copy(
                isLoading = false,
                isPlaying = false,
                errorMessage = "播放失败（${error.errorCodeName}）：$reason"
            )
        }
    }

    private fun fetchLyrics(track: Track, token: UUID) {
        lyricsJob = scope.launch {
            val lines = sourceEngine.fetchLyrics(track)
            if (generation != token) return@launch
            _state.update {
                it.copy(
                    lyrics = lines,
                    isFetchingLyrics = false
                )
            }
            _progress.update {
                it.copy(currentLyricIndex = computeActiveLyricIndex(lines, it.currentTimeSec))
            }
        }
    }

    private fun computeActiveLyricIndex(lines: List<LyricLine>, timeSec: Double): Int {
        if (lines.isEmpty()) return 0
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timeSec <= timeSec + 0.1) active = i else break
        }
        return active
    }

    private fun buildMetadata(track: Track): MediaMetadata = MediaMetadata.Builder()
        .setTitle(track.title)
        .setArtist(track.artist)
        .setAlbumTitle(track.album)
        .apply {
            track.normalizedCoverUrl?.let { setArtworkUri(Uri.parse(it)) }
        }
        .build()

    private fun ensureServiceStarted() {
        runCatching {
            context.startService(Intent(context, PlaybackService::class.java))
        }
    }
}

class PlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val app = application as PureMusicApplication
        mediaSession = MediaSession.Builder(this, app.playerController.exoPlayer).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }
}
