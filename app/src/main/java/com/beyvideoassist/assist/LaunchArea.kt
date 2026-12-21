package com.beyvideoassist.assist

/**
 * The rectangle watched for the launch. It is always centred horizontally and [WIDTH] wide;
 * [top] and [bottom] are fractions of the frame's height.
 */
data class LaunchArea(val top: Float, val bottom: Float) : Watched {
    val height get() = bottom - top

    override fun contains(x: Float, y: Float) = x in (1 - WIDTH) / 2..(1 + WIDTH) / 2 && y in top..bottom

    fun withTop(y: Float) = copy(top = y.coerceIn(maxOf(MIN_TOP, bottom - MAX_HEIGHT), bottom - MIN_HEIGHT))

    fun withBottom(y: Float) = copy(bottom = y.coerceIn(top + MIN_HEIGHT, minOf(MAX_BOTTOM, top + MAX_HEIGHT)))

    companion object {
        const val WIDTH = 0.98f
        const val MAX_HEIGHT = 0.68f
        const val MIN_HEIGHT = 0.10f
        /** The edges stay where they can be grabbed, clear of the system bar and the buttons. */
        const val MIN_TOP = 0.06f
        const val MAX_BOTTOM = 0.86f

        fun centered(height: Float) = LaunchArea(0.5f - height / 2, 0.5f + height / 2)

        val LOW = centered(0.30f)
        val MEDIUM = centered(0.48f)
        val HIGH = centered(MAX_HEIGHT)

        /** A valid area from stored values, whatever they contain. */
        fun restore(top: Float, bottom: Float): LaunchArea {
            if (!top.isFinite() || !bottom.isFinite()) return MEDIUM
            val t = top.coerceIn(MIN_TOP, MAX_BOTTOM - MIN_HEIGHT)
            return LaunchArea(t, bottom.coerceIn(t + MIN_HEIGHT, minOf(MAX_BOTTOM, t + MAX_HEIGHT)))
        }
    }
}

enum class AreaChoice { LOW, MEDIUM, HIGH, CUSTOM }
