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

    @Test fun movementOutsideTheOvalIsIgnored() {
        val d = LaunchDetector(n)
        repeat(20) { assertNull(d.add(if (it % 2 == 0) top(8, 8) else still(), it * 33L)) }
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
}
