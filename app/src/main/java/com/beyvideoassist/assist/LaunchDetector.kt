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

/**
 * Finds the moment something starts moving inside the arena, from small snapshots of the preview.
 *
 * Snapshots are [size] x [size] luminance grids of the whole frame; only [area] (the rectangle
 * drawn on screen) is watched. Motion must last two snapshots in a row, and a change of
 * almost everything at once is ignored (the phone was bumped, or the light changed).
 */
class LaunchDetector(
    private val size: Int,
    area: LaunchArea = LaunchArea.HIGH,
    sensitivity: Int = Sensitivity.DEFAULT,
) {
    private var previous: IntArray? = null
    private var candidateMs = -1L
    private var lastMotionMs: Long? = null

    /** Start time of every movement, the launch first. Movements closer than [QUIET_MS] are one. */
    val events = mutableListOf<Long>()

    /** Time of the first snapshot with motion, or null while nothing has started. */
    var onsetMs: Long? = null
        private set

    private val mask = BooleanArray(size * size) { i ->
        area.contains(((i % size) + 0.5f) / size, ((i / size) + 0.5f) / size)
    }
    private val watched = mask.count { it }
    /** A top is as big in a low area as in a tall one, so the minimum does not depend on [area]. */
    private val minChanged = (Sensitivity.minFrameFraction(sensitivity) * size * size).toInt()
    private val pixelDelta = Sensitivity.pixelDelta(sensitivity)

    fun add(luma: IntArray, timeMs: Long): Long? {
        require(luma.size == size * size)
        val before = previous
        previous = luma.copyOf()
        if (before == null) return onsetMs
        var changed = 0
        for (i in luma.indices) if (mask[i] && abs(luma[i] - before[i]) > pixelDelta) changed++
        val fraction = changed.toFloat() / watched
        if (changed >= minChanged && fraction <= MAX_FRACTION) {
            if (candidateMs < 0) {
                candidateMs = timeMs
            } else {
                val last = lastMotionMs
                if (last == null || candidateMs - last >= QUIET_MS) events.add(candidateMs)
                if (onsetMs == null) onsetMs = candidateMs
                lastMotionMs = timeMs
            }
        } else {
            candidateMs = -1L
        }
        return onsetMs
    }

    companion object {
        const val MAX_FRACTION = 0.65f
        /** How long nothing must move before new movement is a new event. */
        const val QUIET_MS = 800L
    }
}
