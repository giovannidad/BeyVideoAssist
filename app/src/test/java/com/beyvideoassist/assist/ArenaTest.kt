package com.beyvideoassist.assist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.abs

class ArenaTest {
    private val n = 128

    /**
     * A table, a lighter floor inside an ellipse and a bright rail around it, with a little noise.
     * The ellipse is in fractions of the frame, turned by [angle] radians.
     */
    private fun scene(
        cx: Float, cy: Float, rx: Float, ry: Float, angle: Float = 0f,
        rail: Int = 225, floor: Int = 120, table: Int = 85, hide: ((Int, Int) -> Boolean)? = null,
    ): IntArray {
        val noise = Random(7)
        return IntArray(n * n) { i ->
            val x = (i % n + 0.5f) / n - cx
            val y = (i / n + 0.5f) / n - cy
            val u = (x * Math.cos(angle.toDouble()) + y * Math.sin(angle.toDouble())).toFloat() / rx
            val v = (-x * Math.sin(angle.toDouble()) + y * Math.cos(angle.toDouble())).toFloat() / ry
            val d = Math.sqrt((u * u + v * v).toDouble())
            val base = when {
                hide?.invoke(i % n, i / n) == true -> table
                d in 0.93..1.0 -> rail
                d < 0.93 -> floor
                else -> table
            }
            (base + noise.nextInt(7) - 3).coerceIn(0, 255)
        }
    }

    /** How far the rail of [truth] is from the ellipse found: 0 = on it, 0.1 = a tenth of the radius off. */
    private fun misfit(found: Arena, truth: Arena): Float {
        var total = 0f
        for (k in 0 until 48) {
            val (x, y) = truth.point((2 * Math.PI * k / 48).toFloat())
            val dx = x - found.cx
            val dy = y - found.cy
            val u = (dx * Math.cos(found.angle.toDouble()) + dy * Math.sin(found.angle.toDouble())).toFloat() / found.rx
            val v = (-dx * Math.sin(found.angle.toDouble()) + dy * Math.cos(found.angle.toDouble())).toFloat() / found.ry
            total += abs(Math.sqrt((u * u + v * v).toDouble()).toFloat() - 1f)
        }
        return total / 48
    }

    private fun assertFound(found: Arena?, truth: Arena) {
        assertNotNull(found)
        found!!
        assertTrue("misfit ${misfit(found, truth)} for $found", misfit(found, truth) < 0.08f)
        assertEquals("cx", truth.cx, found.cx, 0.04f)
        assertEquals("cy", truth.cy, found.cy, 0.04f)
    }

    private fun check(cx: Float, cy: Float, rx: Float, ry: Float, angleDeg: Float = 0f) =
        Arena(cx, cy, rx, ry, Math.toRadians(angleDeg.toDouble()).toFloat()).let {
            assertFound(ArenaDetector.find(scene(it.cx, it.cy, it.rx, it.ry, it.angle), n), it)
        }

    @Test fun aCentredRail() = check(0.5f, 0.5f, 0.40f, 0.30f)

    @Test fun aRailOffCentreAndSeenFromTheTop() = check(0.56f, 0.46f, 0.30f, 0.30f)

    @Test fun aDarkRailOnALightTable() {
        val truth = Arena(0.5f, 0.52f, 0.36f, 0.24f)
        assertFound(ArenaDetector.find(scene(0.5f, 0.52f, 0.36f, 0.24f, rail = 30, floor = 150, table = 200), n), truth)
    }

    @Test fun aHandCoveringPartOfTheRail() {
        val hand = { x: Int, y: Int -> x in 20..52 && y in 76..118 }
        assertFound(ArenaDetector.find(scene(0.5f, 0.5f, 0.38f, 0.28f, hide = hand), n), Arena(0.5f, 0.5f, 0.38f, 0.28f))
    }

    @Test fun aRailTurnedALittle() { check(0.5f, 0.5f, 0.40f, 0.26f, 8f); check(0.5f, 0.5f, 0.40f, 0.26f, -12f) }

    @Test fun aRailTurnedALot() {
        check(0.5f, 0.5f, 0.40f, 0.24f, 25f)
        check(0.5f, 0.5f, 0.40f, 0.24f, -35f)
        check(0.5f, 0.5f, 0.40f, 0.24f, 45f)
    }

    @Test fun aRailWhoseLongSideIsUpright() = check(0.5f, 0.5f, 0.38f, 0.22f, 90f)

    @Test fun aTiltedPhoneInAPortraitFrame() {
        // 9:16 frame squeezed into a square: a rail turned by 25 degrees on the screen is turned differently in the snapshot.
        val aspect = 9f / 16f
        val roll = Math.toRadians(25.0)
        val a = 0.22f; val b = 0.11f // semi-axes in units of the frame's height
        val noise = Random(5)
        val luma = IntArray(n * n) { i ->
            val px = ((i % n + 0.5f) / n - 0.5f) * aspect
            val py = (i / n + 0.5f) / n - 0.5f
            val u = (px * Math.cos(roll) + py * Math.sin(roll)).toFloat() / a
            val v = (-px * Math.sin(roll) + py * Math.cos(roll)).toFloat() / b
            val d = Math.sqrt((u * u + v * v).toDouble())
            (if (d in 0.93..1.0) 225 else if (d < 0.93) 120 else 85) + noise.nextInt(7) - 3
        }
        val found = ArenaDetector.find(luma, n)
        assertNotNull(found)
        // Rail points in the snapshot's fractions.
        var total = 0f
        for (k in 0 until 48) {
            val t = 2 * Math.PI * k / 48
            val lx = a * Math.cos(t); val ly = b * Math.sin(t)
            val x = ((lx * Math.cos(roll) - ly * Math.sin(roll)) / aspect + 0.5).toFloat()
            val y = (lx * Math.sin(roll) + ly * Math.cos(roll) + 0.5).toFloat()
            val dx = x - found!!.cx; val dy = y - found.cy
            val u = (dx * Math.cos(found.angle.toDouble()) + dy * Math.sin(found.angle.toDouble())).toFloat() / found.rx
            val v = (-dx * Math.sin(found.angle.toDouble()) + dy * Math.cos(found.angle.toDouble())).toFloat() / found.ry
            total += abs(Math.sqrt((u * u + v * v).toDouble()).toFloat() - 1f)
        }
        assertTrue("misfit ${total / 48}", total / 48 < 0.08f)
    }

    // Where the phone is. It is always held upright: the frame is 9:16.
    private val portrait = 9f / 16f

    @Test fun aGoodPlaceToStand() = assertEquals(Framing.GOOD, Arena(0.5f, 0.5f, 0.40f, 0.12f).framing(portrait))
    @Test fun anArenaCutByTheFrame() = assertEquals(Framing.CUT_OFF, Arena(0.5f, 0.5f, 0.55f, 0.12f).framing(portrait))
    @Test fun anArenaTooFarAway() = assertEquals(Framing.TOO_SMALL, Arena(0.5f, 0.5f, 0.24f, 0.08f).framing(portrait))
    @Test fun anArenaOffTheMiddle() = assertEquals(Framing.OFF_CENTRE, Arena(0.6f, 0.5f, 0.34f, 0.12f).framing(portrait))
    @Test fun aCrookedArena() = assertEquals(Framing.TILTED, Arena(0.5f, 0.5f, 0.40f, 0.12f, 0.35f).framing(portrait))
    @Test fun anArenaSeenFromTooLow() = assertEquals(Framing.TOO_FLAT, Arena(0.5f, 0.5f, 0.40f, 0.05f).framing(portrait))
    @Test fun aRoundArenaSeenFromAboveIsFine() = assertEquals(Framing.GOOD, Arena(0.5f, 0.5f, 0.40f, 0.225f).framing(portrait))

    @Test fun anEmptyTableHasNoArena() {
        assertNull(ArenaDetector.find(IntArray(n * n) { 100 + (it * 31 % 7) }, n))
    }

    @Test fun aStraightEdgeIsNotAnArena() {
        val edge = IntArray(n * n) { if (it / n > 70) 200 else 70 }
        assertNull(ArenaDetector.find(edge, n))
    }

    @Test fun aCheckerboardIsNotAnArena() {
        // A TV showing a chessboard: edges everywhere, none of them a ring.
        val board = IntArray(n * n) { if ((it % n / 9 + it / n / 7) % 2 == 0) 40 else 190 }
        assertNull(ArenaDetector.find(board, n))
    }

    @Test fun woodGrainIsNotAnArena() {
        val noise = Random(3)
        val wood = IntArray(n * n) { 110 + ((it / n) % 6) * 12 + noise.nextInt(9) }
        assertNull(ArenaDetector.find(wood, n))
    }

    @Test fun randomBlobsAreNotAnArena() {
        val noise = Random(11)
        val blobs = IntArray(n * n) { 100 }
        repeat(40) {
            val bx = noise.nextInt(n - 12); val by = noise.nextInt(n - 12); val v = 40 + noise.nextInt(180)
            for (y in by until by + 4 + noise.nextInt(8)) for (x in bx until bx + 4 + noise.nextInt(8)) blobs[y * n + x] = v
        }
        assertNull(ArenaDetector.find(blobs, n))
    }

    @Test fun aTurnedArenaIsWatchedWhereItIs() {
        val a = Arena(0.5f, 0.5f, 0.4f, 0.1f, (Math.PI / 2).toFloat())
        assertTrue(a.contains(0.5f, 0.8f))
        assertTrue(!a.contains(0.8f, 0.5f))
    }

    @Test fun theInsideIsWatchedAndTheRailIsNot() {
        val a = Arena(0.5f, 0.5f, 0.4f, 0.3f)
        assertTrue(a.contains(0.5f, 0.5f))
        assertTrue(!a.contains(0.5f + 0.4f, 0.5f))
        assertTrue(!a.contains(0.05f, 0.05f))
    }

    // Two sides.
    private val m = 96
    private fun still() = IntArray(m * m) { 100 }
    private fun top(cx: Int, cy: Int, r: Int = 6) = still().also {
        for (y in cy - r..cy + r) for (x in cx - r..cx + r) it[y * m + x] = 230
    }

    @Test fun eachSideIsFollowedOnItsOwn() {
        val d = LaunchDetector(m, Arena(0.5f, 0.5f, 0.45f, 0.35f))
        assertEquals(2, d.tracks.size)
        d.add(still(), 0)
        // Right side moves first, the left a little later.
        d.add(top(70, 48), 33); d.add(top(74, 48), 66)
        d.add(top(70, 48), 99); d.add(top(74, 48), 132)
        d.add(top(20, 48), 165); d.add(top(24, 48), 198)
        val right = d.tracks.first { it.side == Side.RIGHT }
        val left = d.tracks.first { it.side == Side.LEFT }
        assertEquals(33L, right.onsetMs)
        assertNotNull(left.onsetMs)
        assertTrue(left.onsetMs!! > right.onsetMs!!)
        assertEquals(listOf(Side.RIGHT, Side.LEFT), d.moves.map { it.side })
        assertTrue(d.moves.all { it.first })
    }

    @Test fun aSecondMovementOnTheSameSideIsNotTheLaunch() {
        val d = LaunchDetector(m, Arena(0.5f, 0.5f, 0.45f, 0.35f))
        d.add(still(), 0)
        d.add(top(70, 48), 33); d.add(top(74, 48), 66)
        var t = 100L
        repeat(40) { d.add(still(), t); t += 33 }
        d.add(top(70, 48), t); d.add(top(74, 48), t + 33)
        assertEquals(listOf(true, false), d.moves.map { it.first })
    }

    @Test fun motionOutsideTheRailIsIgnored() {
        val d = LaunchDetector(m, Arena(0.5f, 0.5f, 0.3f, 0.3f))
        repeat(20) { assertNull(d.add(if (it % 2 == 0) top(8, 8) else still(), it * 33L)) }
    }

    @Test fun sidesSurviveTheFile() {
        val info = RecordingInfo(1000, listOf(Bookmark(2000, BookmarkKind.EARLY, Side.LEFT), Bookmark(3000, BookmarkKind.MOTION)))
        val back = RecordingInfo.decode(info.encode())!!
        assertEquals(listOf(Side.LEFT, Side.ANY), back.bookmarks.map { it.side })
        // A file from before sides.
        assertEquals(Side.ANY, RecordingInfo.decode("1000\n2000 ON_TIME\n")!!.bookmarks.single().side)
    }

    @Test fun greenRailIsFoundByItsColour() {
        val n = 128
        val argb = IntArray(n * n) { 0xFFD0D0D0.toInt() }
        for (y in 0 until n) for (x in 0 until n) {
            val dx = (x - 64) / 44.0; val dy = (y - 62) / 24.0
            val d = Math.sqrt(dx * dx + dy * dy)
            if (d in 0.94..1.06) argb[y * n + x] = 0xFF30C040.toInt()
        }
        val luma = IntArray(n * n) { 150 }
        val a = ArenaDetector.find(luma, n, ArenaDetector.greenMask(argb))!!
        assertEquals(0.5f, a.cx, 0.03f); assertEquals(0.484f, a.cy, 0.03f)
        assertEquals(0.344f, a.rx, 0.03f); assertEquals(0.1875f, a.ry, 0.03f)
    }

    @Test fun smallGreenPatchIsNotARail() {
        val n = 128
        val argb = IntArray(n * n) { 0xFFD0D0D0.toInt() }
        for (y in 50 until 60) for (x in 40 until 90) argb[y * n + x] = 0xFF30C040.toInt()
        assertNull(ArenaDetector.find(IntArray(n * n) { 150 }, n, ArenaDetector.greenMask(argb)))
    }
}
