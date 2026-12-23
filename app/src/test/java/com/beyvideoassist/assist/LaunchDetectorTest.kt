package com.beyvideoassist.assist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LaunchDetectorTest {
    private val n = 96
    private fun still() = IntArray(n * n) { 100 }
    private fun top(cx: Int, cy: Int, r: Int = 6) = still().also {
        for (y in cy - r..cy + r) for (x in cx - r..cx + r) it[y * n + x] = 230
    }

    @Test fun nothingMoves() {
        val d = LaunchDetector(n)
        repeat(100) { assertNull(d.add(still(), it * 33L)) }
    }

    @Test fun topInTheArena() {
        val d = LaunchDetector(n)
        d.add(still(), 0); d.add(still(), 33)
        d.add(top(40, 48), 66)
        assertEquals(66L, d.add(top(56, 48), 99))
    }

    @Test fun movementOutsideTheAreaIsIgnored() {
        val d = LaunchDetector(n)
        repeat(20) { assertNull(d.add(if (it % 2 == 0) top(8, 8) else still(), it * 33L)) }
    }

    @Test fun aLowAreaIgnoresWhatIsAboveAndBelowIt() {
        for (y in listOf(22, 74)) {
            val d = LaunchDetector(n, LaunchArea.LOW)
            repeat(20) { assertNull(d.add(if (it % 2 == 0) top(48, y) else still(), it * 33L)) }
        }
    }

    @Test fun theAreaIsAlmostAsWideAsTheFrame() {
        val d = LaunchDetector(n, LaunchArea.LOW)
        d.add(still(), 0)
        d.add(top(9, 48), 33)
        assertEquals(33L, d.add(top(86, 48), 66))
    }

    @Test fun aTopIsSeenWithEveryHeight() {
        for (area in listOf(LaunchArea.LOW, LaunchArea.MEDIUM, LaunchArea.HIGH)) {
            val d = LaunchDetector(n, area)
            d.add(still(), 0)
            d.add(top(40, 48, 4), 33)
            assertEquals(33L, d.add(top(56, 48, 4), 66))
        }
    }

    @Test fun aSoftShadowIsIgnored() {
        val d = LaunchDetector(n)
        val shadow = still().also { for (y in 40..55) for (x in 30..60) it[y * n + x] = 68 }
        repeat(20) { assertNull(d.add(if (it % 2 == 0) shadow else still(), it * 33L)) }
    }

    @Test fun aSmallJitterIsIgnored() {
        val d = LaunchDetector(n)
        val speck = still().also { for (y in 45..51) for (x in 45..51) it[y * n + x] = 230 }
        repeat(20) { assertNull(d.add(if (it % 2 == 0) speck else still(), it * 33L)) }
    }

    @Test fun theMediumLevelIsTheDefault() {
        assertEquals(36, Sensitivity.pixelDelta(50))
        assertEquals(0.006f, Sensitivity.minFrameFraction(50), 1e-6f)
        assertEquals(28, Sensitivity.pixelDelta(75))
        assertEquals(0.0044f, Sensitivity.minFrameFraction(75), 1e-6f)
    }

    @Test fun sensitivityDecidesWhetherASoftShadowCounts() {
        val shadow = still().also { for (y in 40..55) for (x in 30..60) it[y * n + x] = 68 }
        fun onset(sensitivity: Int): Long? {
            val d = LaunchDetector(n, sensitivity = sensitivity)
            d.add(still(), 0); d.add(shadow, 33)
            return d.add(still(), 66)
        }
        assertNull(onset(1))
        assertNull(onset(50))
        assertEquals(33L, onset(75))
        assertEquals(33L, onset(100))
    }

    @Test fun edgesRespectTheLimits() {
        val a = LaunchArea.MEDIUM
        assertEquals(LaunchArea.MIN_HEIGHT, a.withTop(1f).height, 1e-5f)
        assertEquals(LaunchArea.MIN_HEIGHT, a.withBottom(0f).height, 1e-5f)
        assertEquals(LaunchArea.MAX_HEIGHT, a.withTop(0f).withBottom(1f).height, 1e-5f)
        assertEquals(LaunchArea.MAX_HEIGHT, a.withBottom(1f).withTop(0f).height, 1e-5f)
    }

    @Test fun storedValuesAreSanitised() {
        assertEquals(LaunchArea(0.2f, 0.5f), LaunchArea.restore(0.2f, 0.5f))
        assertEquals(LaunchArea.MEDIUM, LaunchArea.restore(Float.NaN, 0.5f))
        val wild = LaunchArea.restore(-3f, 9f)
        assertEquals(LaunchArea.MIN_TOP, wild.top, 1e-5f)
        assertEquals(LaunchArea.MAX_HEIGHT, wild.height, 1e-5f)
    }

    @Test fun aSingleGlitchIsIgnored() {
        val d = LaunchDetector(n)
        d.add(still(), 0)
        val noisy = still().also { it.fill(100); for (x in 40..52) for (y in 40..52) it[y * n + x] = 125 }
        repeat(20) { assertNull(d.add(if (it == 5) noisy else still(), 33L + it * 33L)) }
    }

    @Test fun wholeFrameChangeIsIgnored() {
        val d = LaunchDetector(n)
        repeat(20) { assertNull(d.add(IntArray(n * n) { _ -> if (it % 2 == 0) 40 else 220 }, it * 33L)) }
    }

    @Test fun verdicts() {
        val w = LaunchWindow(4000, 4600)
        assertEquals(Verdict.EARLY, w.judge(2500))
        assertEquals(Verdict.EARLY, w.judge(3900))
        assertEquals(Verdict.ON_TIME, w.judge(3950))
        assertEquals(Verdict.ON_TIME, w.judge(4300))
        assertEquals(Verdict.ON_TIME, w.judge(4670))
        assertEquals(Verdict.LATE, w.judge(4700))
    }

    /** A picture with texture all over, so that moving the camera changes most of it. */
    private fun scene(dx: Int = 0, dy: Int = 0, disc: Pair<Int, Int>? = null) = IntArray(n * n) { i ->
        val x = i % n + dx; val y = i / n + dy
        var v = 60 + ((x / 4 + y / 4) % 2) * 90 + (x * 7 + y * 13) % 23
        if (disc != null && (i % n - disc.first) * (i % n - disc.first) + (i / n - disc.second) * (i / n - disc.second) < 49) v = 250
        v
    }

    @Test fun movingTheCameraIsNotALaunch() {
        val d = LaunchDetector(n, LaunchArea.HIGH)
        d.add(scene(0, 0), 0)
        for (k in 1..12) assertNull(d.add(scene(k * 3, k * 2), k * 33L))
    }

    @Test fun aTopOnATexturedSceneIsStillSeen() {
        val d = LaunchDetector(n, LaunchArea.HIGH)
        d.add(scene(), 0)
        d.add(scene(disc = 30 to 48), 33)
        assertEquals(33L, d.add(scene(disc = 45 to 48), 66))
    }

    @Test fun theHalfThatMovedIsKnownEvenWithoutTheRail() {
        val d = LaunchDetector(n, LaunchArea.HIGH)
        d.add(still(), 0)
        d.add(top(70, 48), 33)
        d.add(top(80, 48), 66)
        assertEquals(Side.RIGHT, d.tracks.single().launchSide)
    }
}
