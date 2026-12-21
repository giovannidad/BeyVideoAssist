package com.beyvideoassist.assist

import java.io.File

enum class BookmarkKind { EARLY, ON_TIME, LATE, MOTION }

/** [side] is ANY when the rail was not found: the whole area is watched as one. */
data class Bookmark(val timeMs: Long, val kind: BookmarkKind, val side: Side = Side.ANY)

/**
 * What assisted mode knows about a recording, kept in two files next to the video: where movement
 * was seen, and the countdown's audio with the moment it starts. All times are in the video's time.
 */
data class RecordingInfo(
    val countdownStartMs: Long,
    val bookmarks: List<Bookmark>,
    /** Where "Lancio!" is said, from the L to the O. Null for recordings made before 1.1.0. */
    val launch: LongRange? = null,
) {

    fun encode(): String = buildString {
        appendLine(countdownStartMs)
        launch?.let { appendLine("launch ${it.first} ${it.last}") }
        bookmarks.forEach { appendLine(if (it.side == Side.ANY) "${it.timeMs} ${it.kind}" else "${it.timeMs} ${it.kind} ${it.side}") }
    }

    companion object {
        fun infoFile(video: File) = File(video.parentFile, "${video.nameWithoutExtension}.assist")
        fun countdownFile(video: File) = File(video.parentFile, "${video.nameWithoutExtension}_countdown.wav")

        fun decode(text: String): RecordingInfo? {
            val lines = text.lines().filter { it.isNotBlank() }
            val start = lines.firstOrNull()?.toLongOrNull() ?: return null
            val marks = lines.drop(1).mapNotNull { line ->
                val parts = line.split(' ')
                val time = parts[0].toLongOrNull() ?: return@mapNotNull null
                val kind = BookmarkKind.entries.firstOrNull { it.name == parts.getOrNull(1) } ?: return@mapNotNull null
                Bookmark(time, kind, Side.entries.firstOrNull { it.name == parts.getOrNull(2) } ?: Side.ANY)
            }
            val launch = lines.firstNotNullOfOrNull { line ->
                val parts = line.split(' ')
                if (parts.size != 3 || parts[0] != "launch") return@firstNotNullOfOrNull null
                val from = parts[1].toLongOrNull() ?: return@firstNotNullOfOrNull null
                val to = parts[2].toLongOrNull() ?: return@firstNotNullOfOrNull null
                from..to
            }
            return RecordingInfo(start, marks, launch)
        }

        /** Null for videos recorded without assisted mode. */
        fun load(video: File): RecordingInfo? {
            val file = infoFile(video)
            if (!file.exists() || !countdownFile(video).exists()) return null
            return runCatching { decode(file.readText()) }.getOrNull()
        }
    }
}

/** Filled in while an assisted recording runs. Times are on the SystemClock.elapsedRealtime clock. */
class AssistLog {
    var countdownStartedAt: Long? = null
    val movements = mutableListOf<Bookmark>()

    fun reset() {
        countdownStartedAt = null
        movements.clear()
    }

    fun save(video: File, videoStartedAt: Long, countdown: Countdown) {
        val start = countdownStartedAt ?: return
        val info = RecordingInfo(
            start - videoStartedAt,
            movements.map { it.copy(timeMs = (it.timeMs - videoStartedAt).coerceAtLeast(0)) },
            (start - videoStartedAt + countdown.window.startMs)..(start - videoStartedAt + countdown.window.endMs),
        )
        runCatching {
            countdown.writeWav(RecordingInfo.countdownFile(video))
            RecordingInfo.infoFile(video).writeText(info.encode())
        }
    }
}
