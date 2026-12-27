package com.personal.puremusic.data

import com.personal.puremusic.model.AudioStreamCandidate
import com.personal.puremusic.model.LyricLine
import com.personal.puremusic.model.PreferredAudioQuality
import com.personal.puremusic.model.RadioPick
import com.personal.puremusic.model.ResolvedAudioStream
import com.personal.puremusic.model.SearchChannel
import com.personal.puremusic.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * 国内多平台高音质免代理聚合音源引擎（与 PureMusic iOS 3.1.0 同步）：
 * - 主力源：酷我车载直连主节点（mobi.kuwo.cn）+ 备用节点（nmobi.kuwo.cn）
 * - 备用源：网易云官方搜索 + Meting 320K 通道（api.qijieya.cn/meting）
 * - 内置 Range: bytes=0-1023 探活门禁，校验 200/206、真实音频 MIME、体积 > 800KB 与 FLAC 原生头 "fLaC"。
 */
class MusicSourceEngine(
    val okHttpClient: OkHttpClient = defaultOkHttpClient()
) {
    companion object {
        const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 15; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        const val KUWO_MEDIA_UA = "okhttp/3.10.0"

        private val ENCRYPTED_EXTS = setOf(
            "mgg", "mflac", "mggl", "mogg", "mmp4", "mgg9", "mflac9", "mgg1", "mflac1"
        )

        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    suspend fun search(
        keyword: String,
        page: Int = 1,
        channel: SearchChannel = SearchChannel.AGGREGATED,
        customApiBaseUrl: String? = null
    ): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        if (!customApiBaseUrl.isNullOrBlank()) {
            return@withContext searchCustomApi(customApiBaseUrl, trimmed, page)
        }

        when (channel) {
            SearchChannel.AGGREGATED -> {
                val kuwo = runCatching { searchKuwo(trimmed, page) }.getOrDefault(emptyList())
                if (kuwo.isNotEmpty()) kuwo else searchNetease(trimmed, page)
            }
            SearchChannel.NETEASE -> {
                val wy = runCatching { searchNetease(trimmed, page) }.getOrDefault(emptyList())
                if (wy.isNotEmpty()) wy else searchKuwo(trimmed, page)
            }
        }
    }

    suspend fun resolveStream(
        track: Track,
        preferredQuality: PreferredAudioQuality,
        customApiBaseUrl: String? = null
    ): ResolvedAudioStream = withContext(Dispatchers.IO) {
        if (track.sourceID == "custom_api" && !customApiBaseUrl.isNullOrBlank()) {
            return@withContext resolveCustomApiStream(customApiBaseUrl, track, preferredQuality)
        }

        val diagnostics = mutableListOf<String>()
        val verified = mutableListOf<AudioStreamCandidate>()
        val seenUrls = mutableSetOf<String>()

        fun tryAppendIfVerified(candidate: AudioStreamCandidate): Boolean {
            if (!seenUrls.add(candidate.url)) return false
            val probe = probeAudioCandidate(candidate)
            return if (probe.resolvedUrl != null) {
                verified.add(candidate.copy(url = probe.resolvedUrl))
                true
            } else {
                diagnostics.add("${candidate.sourceName}[${candidate.shortQualityLabel}]: ${probe.error}")
                false
            }
        }

        when (track.sourceID) {
            "kuwo" -> {
                val kuwoCandidates = fetchKuwoCandidates(track.songId, preferredQuality)
                for (cand in kuwoCandidates) {
                    tryAppendIfVerified(cand)
                    if (verified.size >= 2) break
                }
                if (verified.isEmpty()) {
                    val matchedWy = findMatchingNeteaseTrack(track.title, track.artist)
                    if (matchedWy != null) {
                        tryAppendIfVerified(makeNeteaseQijieyaCandidate(matchedWy.songId))
                    }
                }
            }
            "netease" -> {
                if (preferredQuality == PreferredAudioQuality.LOSSLESS) {
                    val matchedKuwo = findMatchingKuwoTrack(track.title, track.artist)
                    if (matchedKuwo != null) {
                        val flacs = fetchKuwoCandidates(matchedKuwo.songId, PreferredAudioQuality.LOSSLESS)
                            .filter { it.fileExtension == "flac" }
                        for (flac in flacs) {
                            if (tryAppendIfVerified(flac)) break
                        }
                    }
                }
                tryAppendIfVerified(makeNeteaseQijieyaCandidate(track.songId))
                if (verified.isEmpty()) {
                    val matchedKuwo = findMatchingKuwoTrack(track.title, track.artist)
                    if (matchedKuwo != null) {
                        val fallbacks = fetchKuwoCandidates(matchedKuwo.songId, preferredQuality)
                        for (cand in fallbacks) {
                            if (tryAppendIfVerified(cand)) break
                        }
                    }
                }
            }
            else -> {
                val matchedKuwo = findMatchingKuwoTrack(track.title, track.artist)
                if (matchedKuwo != null) {
                    for (cand in fetchKuwoCandidates(matchedKuwo.songId, preferredQuality)) {
                        if (tryAppendIfVerified(cand)) break
                    }
                }
                if (verified.isEmpty()) {
                    val matchedWy = findMatchingNeteaseTrack(track.title, track.artist)
                    if (matchedWy != null) {
                        tryAppendIfVerified(makeNeteaseQijieyaCandidate(matchedWy.songId))
                    }
                }
            }
        }

        val best = verified.firstOrNull()
            ?: throw IllegalStateException(
                diagnostics.take(3).joinToString("；").ifBlank { "未获取到可用的高音质完整音频流" }
            )

        ResolvedAudioStream(
            url = best.url,
            headers = best.headers,
            qualityLabel = best.qualityLabel,
            shortQualityLabel = best.shortQualityLabel,
            candidates = verified
        )
    }

    suspend fun fetchLyrics(track: Track): List<LyricLine> = withContext(Dispatchers.IO) {
        if (track.sourceID == "kuwo") {
            val kuwo = fetchKuwoLyrics(track.songId)
            if (kuwo.isNotEmpty()) return@withContext kuwo
            val wy = findMatchingNeteaseTrack(track.title, track.artist)
            if (wy != null) return@withContext fetchNeteaseLyrics(wy.songId)
        } else if (track.sourceID == "netease") {
            val wy = fetchNeteaseLyrics(track.songId)
            if (wy.isNotEmpty()) return@withContext wy
            val kuwo = findMatchingKuwoTrack(track.title, track.artist)
            if (kuwo != null) return@withContext fetchKuwoLyrics(kuwo.songId)
        }
        emptyList()
    }

    suspend fun fetchChart(playlistId: Long): List<Track> = withContext(Dispatchers.IO) {
        fetchNeteaseChart(playlistId)
    }

    suspend fun fetchRadioBatch(
        seedArtists: List<String>,
        excludedKeys: Set<String>
    ): List<RadioPick> = coroutineScope {
        val domesticDeferred = async(Dispatchers.IO) { fetchNeteaseChart(3778678L) }
        val westernDeferred = async(Dispatchers.IO) { fetchNeteaseChart(2809513713L) }
        val freshDeferred = async(Dispatchers.IO) { fetchNeteaseChart(3779629L) }
        val pickedArtists = seedArtists.take(3)
        val relatedDeferred = pickedArtists.map { artist ->
            async(Dispatchers.IO) {
                runCatching { searchKuwo(artist, 1) }.getOrDefault(emptyList())
                    .filter { it.artist.contains(artist, ignoreCase = true) }
            }
        }

        val cn = domesticDeferred.await()
        val us = westernDeferred.await()
        val fresh = freshDeferred.await()
        val matches = relatedDeferred.awaitAll().flatten()

        val seen = excludedKeys.toMutableSet()
        val picks = mutableListOf<RadioPick>()

        fun addTracks(tracks: List<Track>, limit: Int, reason: String) {
            for (song in tracks.shuffled()) {
                if (picks.size >= limit) break
                if (seen.add(song.radioKey)) {
                    picks.add(RadioPick(song, reason))
                }
            }
        }

        addTracks(matches, 6, "根据你常听的歌手推荐")
        addTracks(cn, 9, "热歌榜精选")
        addTracks(us, 12, "欧美流行热歌")
        addTracks(fresh, 15, "新歌榜精选")

        if (picks.size < 8) {
            val fallbackArtists = listOf("周杰伦", "王心凌", "薛之谦", "林俊杰", "陈奕迅", "邓紫棋").shuffled().take(3)
            val extra = fallbackArtists.flatMap { runCatching { searchKuwo(it, 1) }.getOrDefault(emptyList()) }
            addTracks(extra, 12, "华语流行精选")
        }

        picks.shuffled()
    }

    // MARK: - Kuwo

    private fun searchKuwo(keyword: String, page: Int): List<Track> {
        val pn = (page - 1).coerceAtLeast(0)
        val url = "http://search.kuwo.cn/r.s".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("client", "kt")
            .addQueryParameter("all", keyword)
            .addQueryParameter("pn", pn.toString())
            .addQueryParameter("rn", "20")
            .addQueryParameter("uid", "794762570")
            .addQueryParameter("ver", "kwplayer_ar_9.2.2.1")
            .addQueryParameter("vipver", "1")
            .addQueryParameter("show_copyright_off", "1")
            .addQueryParameter("newver", "1")
            .addQueryParameter("ft", "music")
            .addQueryParameter("cluster", "0")
            .addQueryParameter("strategy", "2012")
            .addQueryParameter("encoding", "utf8")
            .addQueryParameter("rformat", "json")
            .addQueryParameter("vermerge", "1")
            .addQueryParameter("mobi", "1")
            .addQueryParameter("issubtitle", "1")
            .build()

        val req = Request.Builder().url(url).header("User-Agent", BROWSER_UA).build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string().orEmpty()
            val root = JSONObject(body)
            val abslist = root.optJSONArray("abslist") ?: return emptyList()
            val tracks = mutableListOf<Track>()
            val seenIds = mutableSetOf<String>()
            for (i in 0 until abslist.length()) {
                val item = abslist.optJSONObject(i) ?: continue
                val rawRid = item.optString("DC_TARGETID").ifBlank {
                    item.optString("MUSICRID").replace("MUSIC_", "")
                }
                if (rawRid.isBlank() || !seenIds.add(rawRid)) continue
                val title = decodeHtml(item.optString("NAME").ifBlank { item.optString("SONGNAME") })
                if (title.isBlank()) continue
                val artist = decodeHtml(item.optString("ARTIST").ifBlank { "未知歌手" })
                val album = decodeHtml(item.optString("ALBUM")).ifBlank { null }
                val duration = item.optString("DURATION").toDoubleOrNull() ?: item.optDouble("DURATION", 0.0)
                val cover = buildKuwoCoverUrl(
                    item.optString("web_albumpic_short"),
                    item.optString("web_artistpic_short"),
                    item.optString("hts_MVPIC")
                )
                val minfo = item.optString("MINFO").lowercase()
                val hint = if (minfo.contains("format:flac")) "FLAC" else "320K"
                tracks.add(
                    Track.create(
                        songId = rawRid,
                        title = title,
                        artist = artist,
                        album = album,
                        coverURLString = cover,
                        duration = duration,
                        sourceID = "kuwo",
                        qualityLabel = hint
                    )
                )
            }
            return tracks
        }
    }

    private fun fetchKuwoCandidates(rid: String, preferredQuality: PreferredAudioQuality): List<AudioStreamCandidate> {
        val brOrder = when (preferredQuality) {
            PreferredAudioQuality.LOSSLESS -> listOf("2000kflac", "320kmp3", "128kmp3")
            PreferredAudioQuality.HIGH_320 -> listOf("320kmp3", "128kmp3", "2000kflac")
            PreferredAudioQuality.STANDARD -> listOf("128kmp3", "320kmp3")
        }
        val hosts = listOf(
            "https://mobi.kuwo.cn/mobi.s" to "酷我直连",
            "http://nmobi.kuwo.cn/mobi.s" to "酷我备用"
        )
        val results = mutableListOf<AudioStreamCandidate>()
        val seenKeys = mutableSetOf<String>()

        for (br in brOrder) {
            for ((endpoint, sourceName) in hosts) {
                val cand = requestKuwoMobileUrl(endpoint, sourceName, rid, br)
                if (cand != null) {
                    val key = "${cand.fileExtension}_${cand.bitrate}"
                    if (seenKeys.add(key)) {
                        results.add(cand)
                    }
                    break
                }
            }
        }
        return results
    }

    private fun requestKuwoMobileUrl(
        endpoint: String,
        sourceName: String,
        rid: String,
        requestedBr: String
    ): AudioStreamCandidate? {
        val user = "C_APK_guanwang_${System.currentTimeMillis()}${Random.nextInt(100_000, 999_999)}"
        val url = endpoint.toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("f", "web")
            ?.addQueryParameter("source", "kwplayercar_ar_6.0.0.9_B_jiakong_vh.apk")
            ?.addQueryParameter("from", "PC")
            ?.addQueryParameter("type", "convert_url_with_sign")
            ?.addQueryParameter("br", requestedBr)
            ?.addQueryParameter("rid", rid)
            ?.addQueryParameter("user", user)
            ?.build() ?: return null

        val req = Request.Builder().url(url).header("User-Agent", KUWO_MEDIA_UA).build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val root = JSONObject(resp.body?.string().orEmpty())
                val data = root.optJSONObject("data") ?: return null
                val streamUrl = data.optString("url")
                if (streamUrl.isBlank()) return null
                if (data.optString("ekey").isNotBlank()) return null

                val format = data.optString("format").lowercase()
                if (format in ENCRYPTED_EXTS) return null

                val bitrate = data.optInt("bitrate", data.optString("bitrate").toIntOrNull() ?: 0)
                if (bitrate in 1..95) return null

                val (ext, contentType, label, shortLabel) = when {
                    format == "flac" || streamUrl.lowercase().contains(".flac") ->
                        Quad("flac", "audio/flac", "FLAC 无损", "FLAC")
                    format == "mp3" || streamUrl.lowercase().contains(".mp3") -> when {
                        bitrate >= 256 -> Quad("mp3", "audio/mpeg", "320K MP3", "320K")
                        bitrate >= 160 -> Quad("mp3", "audio/mpeg", "192K MP3", "192K")
                        else -> Quad("mp3", "audio/mpeg", "128K MP3", "128K")
                    }
                    format == "m4a" || format == "aac" -> {
                        val b = bitrate.coerceAtLeast(128)
                        Quad("m4a", "audio/mp4", "${b}K AAC", "${b}K")
                    }
                    else -> return null
                }

                AudioStreamCandidate(
                    url = streamUrl,
                    headers = mapOf("User-Agent" to KUWO_MEDIA_UA, "Referer" to "https://www.kuwo.cn/"),
                    qualityLabel = label,
                    shortQualityLabel = shortLabel,
                    sourceName = sourceName,
                    bitrate = if (bitrate > 0) bitrate else if (ext == "flac") 1000 else 320,
                    fileExtension = ext,
                    contentType = contentType
                )
            }
        }.getOrNull()
    }

    // MARK: - Netease

    private fun searchNetease(keyword: String, page: Int): List<Track> {
        val offset = (page - 1).coerceAtLeast(0) * 20
        val url = "https://music.163.com/api/cloudsearch/pc".toHttpUrlOrNull()!!.newBuilder()
            .addQueryParameter("s", keyword)
            .addQueryParameter("type", "1")
            .addQueryParameter("limit", "20")
            .addQueryParameter("offset", offset.toString())
            .build()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = JSONObject(resp.body?.string().orEmpty())
                val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
                val list = mutableListOf<Track>()
                for (i in 0 until songs.length()) {
                    val song = songs.optJSONObject(i) ?: continue
                    val id = song.optLong("id", 0L)
                    val name = song.optString("name")
                    if (id == 0L || name.isBlank()) continue
                    val ar = song.optJSONArray("ar")
                    val artists = buildList {
                        if (ar != null) {
                            for (j in 0 until ar.length()) {
                                ar.optJSONObject(j)?.optString("name")?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }
                        }
                    }.joinToString(" / ").ifBlank { "未知歌手" }
                    val al = song.optJSONObject("al")
                    val album = al?.optString("name")?.ifBlank { null }
                    var cover = al?.optString("picUrl").orEmpty().replace("http://", "https://")
                    if (cover.isNotBlank() && !cover.contains("?param=")) cover += "?param=800y800"
                    val durationSec = song.optDouble("dt", 0.0) / 1000.0
                    list.add(
                        Track.create(
                            songId = id.toString(),
                            title = name,
                            artist = artists,
                            album = album,
                            coverURLString = cover,
                            duration = durationSec,
                            sourceID = "netease",
                            qualityLabel = "320K"
                        )
                    )
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchNeteaseChart(playlistId: Long): List<Track> {
        val url = "https://music.163.com/api/playlist/detail?id=$playlistId"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val songs = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("result")?.optJSONArray("tracks") ?: return emptyList()
                val list = mutableListOf<Track>()
                for (i in 0 until songs.length()) {
                    val song = songs.optJSONObject(i) ?: continue
                    val id = song.optLong("id", 0L)
                    val name = song.optString("name")
                    if (id == 0L || name.isBlank()) continue
                    val ar = song.optJSONArray("artists")
                    val artists = buildList {
                        if (ar != null) {
                            for (j in 0 until ar.length()) {
                                ar.optJSONObject(j)?.optString("name")?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }
                        }
                    }.joinToString(" / ").ifBlank { "未知歌手" }
                    val albumObj = song.optJSONObject("album")
                    var cover = albumObj?.optString("picUrl").orEmpty().replace("http://", "https://")
                    if (cover.isNotBlank()) cover += "?param=800y800"
                    list.add(
                        Track.create(
                            songId = id.toString(),
                            title = name,
                            artist = artists,
                            album = albumObj?.optString("name")?.ifBlank { null },
                            coverURLString = cover,
                            duration = song.optDouble("duration", 0.0) / 1000.0,
                            sourceID = "netease",
                            qualityLabel = "320K"
                        )
                    )
                }
                list
            }
        }.getOrDefault(emptyList())
    }

    private fun makeNeteaseQijieyaCandidate(songId: String): AudioStreamCandidate =
        AudioStreamCandidate(
            url = "https://api.qijieya.cn/meting/?server=netease&type=url&id=$songId",
            headers = mapOf("User-Agent" to BROWSER_UA, "Referer" to "https://music.163.com/"),
            qualityLabel = "320K MP3",
            shortQualityLabel = "320K",
            sourceName = "网易云 320K",
            bitrate = 320,
            fileExtension = "mp3",
            contentType = "audio/mpeg"
        )

    private fun findMatchingNeteaseTrack(title: String, artist: String): Track? {
        val list = runCatching { searchNetease("$title $artist".trim(), 1) }.getOrDefault(emptyList())
        return list.firstOrNull {
            it.title.contains(title, ignoreCase = true) || title.contains(it.title, ignoreCase = true)
        } ?: list.firstOrNull()
    }

    private fun findMatchingKuwoTrack(title: String, artist: String): Track? {
        val list = runCatching { searchKuwo("$title $artist".trim(), 1) }.getOrDefault(emptyList())
        return list.firstOrNull {
            it.title.contains(title, ignoreCase = true) || title.contains(it.title, ignoreCase = true)
        } ?: list.firstOrNull()
    }

    // MARK: - Custom API

    private fun searchCustomApi(baseUrl: String, keyword: String, page: Int): List<Track> {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val url = "$cleanBase/search".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("keyword", keyword)
            ?.addQueryParameter("page", page.coerceAtLeast(1).toString())
            ?.build() ?: return emptyList()
        val req = Request.Builder().url(url).build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val arr = JSONArray(resp.body?.string().orEmpty())
            val list = mutableListOf<Track>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                if (id.isBlank() || title.isBlank()) continue
                list.add(
                    Track.create(
                        songId = id,
                        title = title,
                        artist = obj.optString("artist").ifBlank { "未知歌手" },
                        album = obj.optString("album").ifBlank { null },
                        coverURLString = obj.optString("cover"),
                        duration = obj.optDouble("duration", 0.0),
                        sourceID = "custom_api"
                    )
                )
            }
            return list
        }
    }

    private fun resolveCustomApiStream(
        baseUrl: String,
        track: Track,
        preferredQuality: PreferredAudioQuality
    ): ResolvedAudioStream {
        val cleanBase = baseUrl.trim().trimEnd('/')
        val url = "$cleanBase/stream".toHttpUrlOrNull()?.newBuilder()
            ?.addQueryParameter("id", track.songId)
            ?.addQueryParameter("quality", preferredQuality.rawValue)
            ?.build() ?: throw IllegalArgumentException("自定义 API 地址无效")

        val req = Request.Builder().url(url).build()
        okHttpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("自定义源 HTTP ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val streamUrl = obj.optString("url")
            if (streamUrl.isBlank()) throw IllegalStateException("未返回播放地址")
            val headersMap = mutableMapOf<String, String>()
            obj.optJSONObject("headers")?.let { h ->
                h.keys().forEach { k -> headersMap[k] = h.optString(k) }
            }
            val ext = obj.optString("format").lowercase().ifBlank { "mp3" }
            val ct = when (ext) {
                "flac" -> "audio/flac"
                "m4a" -> "audio/mp4"
                "wav" -> "audio/wav"
                else -> "audio/mpeg"
            }
            val label = obj.optString("quality").ifBlank { if (ext == "flac") "FLAC 无损" else "320K MP3" }
            val cand = AudioStreamCandidate(
                url = streamUrl,
                headers = headersMap,
                qualityLabel = label,
                shortQualityLabel = ext.uppercase(),
                sourceName = "自定义源",
                bitrate = if (ext == "flac") 1000 else 320,
                fileExtension = ext,
                contentType = ct
            )
            return ResolvedAudioStream(streamUrl, headersMap, label, cand.shortQualityLabel, listOf(cand))
        }
    }

    // MARK: - Live Range Probe

    private data class ProbeOutcome(val resolvedUrl: String? = null, val error: String? = null)

    private fun probeAudioCandidate(candidate: AudioStreamCandidate): ProbeOutcome {
        val builder = Request.Builder()
            .url(candidate.url)
            .get()
            .header("Range", "bytes=0-1023")
        candidate.headers.forEach { (k, v) -> builder.header(k, v) }

        return try {
            okHttpClient.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 403) return ProbeOutcome(error = "HTTP 403 被拦截")
                if (resp.code != 200 && resp.code != 206) return ProbeOutcome(error = "HTTP ${resp.code}")

                val ct = resp.header("Content-Type").orEmpty().lowercase()
                if (ct.contains("text/html") || ct.contains("application/json") || ct.contains("text/plain")) {
                    return ProbeOutcome(error = "返回非音频内容($ct)")
                }

                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (bytes.size < 4) return ProbeOutcome(error = "返回数据为空")

                val totalBytes = extractTotalBytes(resp.code, resp.header("Content-Range"), resp.header("Content-Length"))
                if (totalBytes != null && totalBytes < 800_000L) {
                    return ProbeOutcome(error = "疑似试听片段(${totalBytes / 1024}KB)")
                }

                if (candidate.fileExtension == "flac") {
                    val magic = String(bytes, 0, 4, Charsets.US_ASCII)
                    if (magic != "fLaC") return ProbeOutcome(error = "非标准原生 FLAC 头($magic)")
                }

                ProbeOutcome(resolvedUrl = resp.request.url.toString())
            }
        } catch (e: Exception) {
            ProbeOutcome(error = e.localizedMessage ?: "网络异常")
        }
    }

    private fun extractTotalBytes(code: Int, contentRange: String?, contentLength: String?): Long? {
        if (!contentRange.isNullOrBlank()) {
            val slash = contentRange.lastIndexOf('/')
            if (slash >= 0) {
                contentRange.substring(slash + 1).trim().toLongOrNull()?.takeIf { it > 0 }?.let { return it }
            }
        }
        if (code == 200 && !contentLength.isNullOrBlank()) {
            contentLength.trim().toLongOrNull()?.takeIf { it > 0 }?.let { return it }
        }
        return null
    }

    // MARK: - Lyrics

    private fun fetchKuwoLyrics(rid: String): List<LyricLine> {
        val url = "https://m.kuwo.cn/newh5/singles/songinfoandlrc?musicId=$rid&httpsStatus=1"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://m.kuwo.cn/")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val arr = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("data")?.optJSONArray("lrclist") ?: return emptyList()
                val lines = mutableListOf<LyricLine>()
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val text = item.optString("lineLyric").trim()
                    val t = item.optString("time").toDoubleOrNull() ?: continue
                    if (text.isNotEmpty()) lines.add(LyricLine(timeSec = t, text = text))
                }
                lines.sortedBy { it.timeSec }
            }
        }.getOrDefault(emptyList())
    }

    private fun fetchNeteaseLyrics(songId: String): List<LyricLine> {
        val url = "https://music.163.com/api/song/lyric?id=$songId&lv=1&kv=1&tv=-1"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Referer", "https://music.163.com/")
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val raw = JSONObject(resp.body?.string().orEmpty())
                    .optJSONObject("lrc")?.optString("lyric").orEmpty()
                parseLrc(raw)
            }
        }.getOrDefault(emptyList())
    }

    private fun parseLrc(raw: String): List<LyricLine> {
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
        val result = mutableListOf<LyricLine>()
        raw.lines().forEach { line ->
            val matches = regex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(regex, "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toDoubleOrNull() ?: return@forEach
                val sec = m.groupValues[2].toDoubleOrNull() ?: return@forEach
                val fracStr = m.groupValues[3]
                val frac = when (fracStr.length) {
                    1 -> (fracStr.toDoubleOrNull() ?: 0.0) / 10.0
                    2 -> (fracStr.toDoubleOrNull() ?: 0.0) / 100.0
                    3 -> (fracStr.toDoubleOrNull() ?: 0.0) / 1000.0
                    else -> 0.0
                }
                result.add(LyricLine(timeSec = min * 60.0 + sec + frac, text = text))
            }
        }
        return result.sortedBy { it.timeSec }
    }

    private fun buildKuwoCoverUrl(albumPic: String, artistPic: String, mvPic: String): String {
        if (albumPic.isNotBlank()) {
            if (albumPic.startsWith("http")) return albumPic.replace("http://", "https://")
            val hd = albumPic.replace(Regex("""^\d+/"""), "500/")
            return "https://img4.kuwo.cn/star/albumcover/$hd"
        }
        if (artistPic.isNotBlank()) {
            val hd = artistPic.replace(Regex("""^\d+/"""), "500/")
            return "https://img1.kuwo.cn/star/starheads/$hd"
        }
        if (mvPic.startsWith("http")) return mvPic.replace("http://", "https://")
        return ""
    }

    private fun decodeHtml(raw: String): String = raw
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}
