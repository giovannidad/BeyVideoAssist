package com.beyvideoassist.assist

import kotlin.math.abs

enum class Verdict { EARLY, ON_TIME, LATE }

/** Valid window for a launch, in ms from the start of the countdown: from the L to the O of "Lancio". */
data class LaunchWindow(val startMs: Long, val endMs: Long) {
    fun judge(onsetMs: Long, toleranceMs: Long = TOLERANCE_MS): Verdict = when {
        onsetMs < startMs - toleranceMs -> Verdict.EARLY
        onsetMs > endMs + toleranceMs -> Verdict.LATE
        else -> Verdict.ON_TIME
    }

    companion object {
        /** Preview sampling and audio output are not frame-exact. */
        const val TOLERANCE_MS = 80L
    }
}

/** A movement seen in the arena. [first] is the first one on its [side]: the launch, the one that is judged. */
data class Move(val timeMs: Long, val side: Side, val first: Boolean)

/**
 * Finds the moment something starts moving inside the arena, from small snapshots of the preview.
 *
 * Snapshots are [size] x [size] luminance grids of the whole frame; only [watched] (the rectangle
 * drawn on screen, or the inside of the rail) is looked at. Motion must last two snapshots in a
 * row, and a change of almost everything at once is ignored (the phone was bumped, or the light
 * changed). With an [Arena] the two halves are followed separately, as there is one blader on each.
 */
class LaunchDetector(
    private val size: Int,
    watched: Watched = LaunchArea.HIGH,
    sensitivity: Int = Sensitivity.DEFAULT,
) {
    /** What happened on one side of the arena. */
    class Track(val side: Side, val mask: BooleanArray) {
        internal var candidateMs = -1L
        internal var lastMotionMs: Long? = null
        val watched = mask.count { it }

        /** Start time of every movement, the launch first. Movements closer than [QUIET_MS] are one. */
        val events = mutableListOf<Long>()

        /** Time of the first snapshot with motion, or null while nothing has started. */
        var onsetMs: Long? = null
            internal set
    }

    private var previous: IntArray? = null

    val tracks: List<Track> = run {
        fun mask(side: Side) = BooleanArray(size * size) { i ->
            val x = ((i % size) + 0.5f) / size
            val y = ((i / size) + 0.5f) / size
            watched.contains(x, y) && when (side) {
                Side.ANY -> true
                Side.LEFT -> x < Arena.SPLIT
                Side.RIGHT -> x >= Arena.SPLIT
            }
        }
        if (watched is Arena) listOf(Track(Side.LEFT, mask(Side.LEFT)), Track(Side.RIGHT, mask(Side.RIGHT)))
        else listOf(Track(Side.ANY, mask(Side.ANY)))
    }

    /** Every movement in the order it was seen, on both sides. */
    val moves = mutableListOf<Move>()

    /** Start time of every movement, the launch first. */
    val events get() = moves.map { it.timeMs }

    /** Time of the first snapshot with motion on any side, or null while nothing has started. */
    val onsetMs: Long? get() = tracks.mapNotNull { it.onsetMs }.minOrNull()

    /** A top is as big in a low area as in a tall one, so the minimum does not depend on the area. */
    private val minChanged = (Sensitivity.minFrameFraction(sensitivity) * size * size).toInt()
    private val pixelDelta = Sensitivity.pixelDelta(sensitivity)

    fun add(luma: IntArray, timeMs: Long): Long? {
        require(luma.size == size * size)
        val before = previous
        previous = luma.copyOf()
        if (before == null) return onsetMs
        for (track in tracks) {
            var changed = 0
            for (i in luma.indices) if (track.mask[i] && abs(luma[i] - before[i]) > pixelDelta) changed++
            val fraction = if (track.watched == 0) 0f else changed.toFloat() / track.watched
            if (changed >= minChanged && fraction <= MAX_FRACTION) {
                if (track.candidateMs < 0) {
                    track.candidateMs = timeMs
                } else {
                    val last = track.lastMotionMs
                    if (last == null || track.candidateMs - last >= QUIET_MS) {
                        moves.add(Move(track.candidateMs, track.side, first = track.events.isEmpty()))
                        track.events.add(track.candidateMs)
                    }
                    if (track.onsetMs == null) track.onsetMs = track.candidateMs
                    track.lastMotionMs = timeMs
                }
            } else {
                track.candidateMs = -1L
            }
        }
        return onsetMs
    }

    companion object {
        const val MAX_FRACTION = 0.65f
        /** How long nothing must move before new movement is a new event. */
        const val QUIET_MS = 800L
    }
}
