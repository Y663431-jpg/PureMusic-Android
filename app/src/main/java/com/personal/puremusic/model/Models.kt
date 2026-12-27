package com.personal.puremusic.model

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.floor

@Serializable
data class Track(
    val id: String,
    val songId: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val coverURLString: String = "",
    val duration: Double = 0.0,
    val sourceID: String = "kuwo",
    val qualityLabel: String? = null
) {
    val radioKey: String
        get() = "${title.trim().lowercase()}|${artist.trim().lowercase()}"

    val platformDisplayName: String
        get() = when (sourceID) {
            "kuwo" -> "酷我高音质"
            "netease" -> "网易云 320K"
            "custom_api" -> "自定义源"
            else -> sourceID
        }

    val normalizedCoverUrl: String?
        get() {
            if (coverURLString.isBlank()) return null
            return if (coverURLString.startsWith("//")) "https:$coverURLString" else coverURLString
        }

    val formattedDuration: String
        get() = formatTime(duration)

    companion object {
        fun create(
            songId: String,
            title: String,
            artist: String,
            album: String? = null,
            coverURLString: String = "",
            duration: Double = 0.0,
            sourceID: String = "kuwo",
            qualityLabel: String? = null
        ): Track = Track(
            id = "${sourceID}_$songId",
            songId = songId,
            title = title,
            artist = artist,
            album = album,
            coverURLString = coverURLString,
            duration = duration.coerceAtLeast(0.0),
            sourceID = sourceID,
            qualityLabel = qualityLabel
        )

        fun formatTime(seconds: Double): String {
            if (!seconds.isFinite() || seconds < 0) return "00:00"
            val total = floor(seconds).toInt()
            val hours = total / 3600
            val minutes = (total % 3600) / 60
            val secs = total % 60
            return if (hours > 0) {
                String.format("%d:%02d:%02d", hours, minutes, secs)
            } else {
                String.format("%02d:%02d", minutes, secs)
            }
        }
    }
}

@Serializable
data class Playlist(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val tracks: List<Track> = emptyList()
)

@Serializable
data class LibraryBackupPayload(
    val version: Int = 1,
    val favorites: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

data class LyricLine(
    val id: String = UUID.randomUUID().toString(),
    val timeSec: Double,
    val text: String
)

enum class PreferredAudioQuality(val rawValue: String, val title: String, val shortTitle: String) {
    LOSSLESS("lossless", "无损 FLAC", "无损"),
    HIGH_320("high320", "320K 极高", "320K"),
    STANDARD("standard", "标准音质", "标准");

    companion object {
        fun fromRaw(raw: String?): PreferredAudioQuality =
            entries.firstOrNull { it.rawValue == raw } ?: LOSSLESS
    }
}

enum class SearchChannel(val title: String) {
    AGGREGATED("全网无损聚合"),
    NETEASE("网易云 320K")
}

enum class PlayerMenuSurface(val rawValue: String, val title: String) {
    GLASS("glass", "液态玻璃"),
    FROSTED("frosted", "磨砂玻璃"),
    SOLID("solid", "纯色");

    companion object {
        fun fromRaw(raw: String?): PlayerMenuSurface =
            entries.firstOrNull { it.rawValue == raw } ?: GLASS
    }
}

enum class PlaybackMode(val title: String) {
    LIST_LOOP("列表循环"),
    SINGLE_LOOP("单曲循环"),
    SHUFFLE("随机播放");

    fun next(): PlaybackMode = when (this) {
        LIST_LOOP -> SINGLE_LOOP
        SINGLE_LOOP -> SHUFFLE
        SHUFFLE -> LIST_LOOP
    }
}

enum class SleepTimerOption(val minutes: Int, val title: String) {
    OFF(0, "关闭定时"),
    MINUTES_15(15, "15 分钟"),
    MINUTES_30(30, "30 分钟"),
    MINUTES_45(45, "45 分钟"),
    MINUTES_60(60, "60 分钟"),
    END_OF_TRACK(-1, "播完当前歌曲")
}

data class AudioStreamCandidate(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val qualityLabel: String,
    val shortQualityLabel: String,
    val sourceName: String = "聚合音源",
    val bitrate: Int = 320,
    val fileExtension: String = "mp3",
    val contentType: String = "audio/mpeg"
) {
    val id: String = "${sourceName}_${fileExtension}_${bitrate}_${url.hashCode()}"
}

data class ResolvedAudioStream(
    val url: String,
    val headers: Map<String, String>,
    val qualityLabel: String,
    val shortQualityLabel: String,
    val candidates: List<AudioStreamCandidate>
)

data class RadioPick(
    val track: Track,
    val reason: String
)
