package com.beyvideoassist.assist

import kotlin.math.roundToInt

/**
 * How easily movement counts as a launch, from 1 (only clear movement) to 100 (the slightest one).
 * 50 is the default; 75 is how sensitive the app was up to 0.9.0.
 */
object Sensitivity {
    const val MIN = 1
    const val MAX = 100
    const val DEFAULT = 50

    /** How much a pixel must change to count, out of 255. */
    fun pixelDelta(value: Int): Int = (52 - 0.32f * value.coerceIn(MIN, MAX)).roundToInt()

    /** How much of the frame must change to count as movement. */
    fun minFrameFraction(value: Int): Float = 0.006f + (DEFAULT - value.coerceIn(MIN, MAX)) * 0.000064f
}

/** The three ready-made levels of tolerance, plus the one the user sets. More tolerance, less sensitivity. */
enum class ToleranceChoice(val sensitivity: Int?) { HIGH(25), MEDIUM(50), LOW(75), CUSTOM(null) }
