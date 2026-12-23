package com.beyvideoassist.assist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

class TrailTrackerTest {
    private val n = 96

    /** A flat grey picture with bright discs at the given places (fractions of the frame), a little noise. */
    private fun frame(rnd: Random, vararg at: Pair<Float, Float>, radius: Float = 0.045f): IntArray = IntArray(n * n) { i ->
        val x = ((i % n) + 0.5f) / n; val y = ((i / n) + 0.5f) / n
        var v = 110 + rnd.nextInt(5)
        for ((cx, cy) in at) if ((x - cx) * (x - cx) + (y - cy) * (y - cy) < radius * radius) v = 235
        v
    }

    @Test fun twoTopsMakeTwoPathsThatKeepApart() {
        val rnd = Random(1)
        val tracker = TrailTracker(n, Everywhere)
        tracker.add(frame(rnd), 0)
        for (k in 1..60) {
            val t = k * 66L
            val a = 0.5f + 0.25f * cos(k / 8.0).toFloat() to 0.5f + 0.2f * sin(k / 8.0).toFloat()      // circles on the left...
            val b = 0.75f - 0.012f * k to 0.25f + 0.008f * k                                           // ...and a line across
            tracker.add(frame(rnd, a, b), t)
        }
        val trails = tracker.trails()
        assertEquals(2, trails.size)
        // Each path stays with its own top from start to end.
        for (trail in trails) assertTrue(trail.points.size > 40)
        val circle = trails.maxByOrNull { t -> t.points.maxOf { it.x } - t.points.minOf { it.x } }!!
        val line = trails.first { it !== circle }
        assertTrue(line.points.first().x > line.points.last().x)
        assertTrue(line.points.first().y < line.points.last().y)
    }

    @Test fun neverMoreThanTwoPaths() {
        val rnd = Random(9)
        val tracker = TrailTracker(n, Everywhere)
        tracker.add(frame(rnd), 0)
        for (k in 1..40) {
            val t = k * 66L
            tracker.add(frame(rnd, 0.1f + 0.015f * k to 0.2f, 0.9f - 0.015f * k to 0.5f, 0.1f + 0.012f * k to 0.8f), t)
        }
        assertTrue(tracker.trails().size <= 2)
    }

    @Test fun topsInTheFirstPictureLeaveNoGhost() {
        val rnd = Random(6)
        val tracker = TrailTracker(n, Everywhere)
        tracker.add(frame(rnd, 0.3f to 0.5f), 0) // the top is already there...
        for (k in 1..50) tracker.add(frame(rnd, (0.3f + 0.01f * k) to 0.5f), k * 66L) // ...and goes away
        val trail = tracker.trails().single()
        assertTrue(trail.points.last().x - trail.points.first().x > 0.3f)
    }

    @Test fun aHandIsNotATop() {
        val rnd = Random(2)
        val tracker = TrailTracker(n, Everywhere)
        tracker.add(frame(rnd), 0)
        for (k in 1..40) tracker.add(frame(rnd, 0.3f + 0.01f * k to 0.5f, radius = 0.3f), k * 66L)
        assertTrue(tracker.trails().isEmpty())
    }

    @Test fun nothingMovingMakesNoPath() {
        val rnd = Random(3)
        val tracker = TrailTracker(n, Everywhere)
        for (k in 0..40) tracker.add(frame(rnd), k * 66L)
        assertTrue(tracker.trails().isEmpty())
    }

    @Test fun aPathIsPickedUpAgainAfterAShortGap() {
        val rnd = Random(4)
        val tracker = TrailTracker(n, Everywhere)
        tracker.add(frame(rnd), 0)
        for (k in 1..50) {
            val x = 0.2f + 0.012f * k
            // hidden for a second (a hand over it), then it comes out where it would be
            if (k in 20..35) tracker.add(frame(rnd), k * 66L) else tracker.add(frame(rnd, x to 0.5f), k * 66L)
        }
        assertEquals(1, tracker.trails().size)
    }

    @Test fun onlyTheWatchedPartCounts() {
        val rnd = Random(5)
        val tracker = TrailTracker(n, LaunchArea(0.4f, 0.6f))
        tracker.add(frame(rnd), 0)
        for (k in 1..40) tracker.add(frame(rnd, (0.2f + 0.015f * k) to 0.15f), k * 66L)
        assertTrue(tracker.trails().isEmpty())
    }
}
