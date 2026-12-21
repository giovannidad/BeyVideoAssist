package com.beyvideoassist.assist

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Something that tells which part of the frame is watched for movement. Points are fractions of the frame. */
interface Watched {
    fun contains(x: Float, y: Float): Boolean
}

/** The two halves of the screen, as the referee sees them. There is one blader on each. */
enum class Side { ANY, LEFT, RIGHT }

/** What to tell the referee about where the phone is. */
enum class Framing { GOOD, CUT_OFF, TOO_SMALL, OFF_CENTRE, TILTED, TOO_FLAT }

/**
 * The stadium as it appears in the frame: the ellipse of its rail (a circle seen at an angle),
 * turned by [angle] radians. Values are fractions of the frame's width and height, so the ellipse
 * is the one that is drawn when those fractions are multiplied by the frame's size.
 */
data class Arena(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val angle: Float = 0f) : Watched {

    /** Only the inside is watched, a little short of the rail so that the rail itself never counts. */
    override fun contains(x: Float, y: Float): Boolean {
        val dx = x - cx
        val dy = y - cy
        val u = (dx * cos(angle) + dy * sin(angle)) / (rx * INSIDE)
        val v = (-dx * sin(angle) + dy * cos(angle)) / (ry * INSIDE)
        return u * u + v * v <= 1f
    }

    /** A point of the rail, [t] in radians going once round. */
    fun point(t: Float): Pair<Float, Float> {
        val lx = rx * cos(t)
        val ly = ry * sin(t)
        return Pair(cx + lx * cos(angle) - ly * sin(angle), cy + lx * sin(angle) + ly * cos(angle))
    }

    /**
     * Is the phone where it should be? [aspect] is the frame's width over its height (the phone is
     * always held upright). The arena should be whole, big, in the middle, with its long side across
     * the screen, seen from a little above.
     */
    fun framing(aspect: Float): Framing {
        val pts = (0 until 72).map { point((2 * PI * it / 72).toFloat()) }
        if (pts.minOf { it.first } < 0.015f || pts.maxOf { it.first } > 0.985f ||
            pts.minOf { it.second } < 0.015f || pts.maxOf { it.second } > 0.985f
        ) return Framing.CUT_OFF
        if (pts.maxOf { it.first } - pts.minOf { it.first } < MIN_WIDTH) return Framing.TOO_SMALL
        // Halves are those of the screen: the arena has to be in the middle of it.
        if (abs(cx - SPLIT) > MAX_OFF_CENTRE) return Framing.OFF_CENTRE
        // Principal axes of the outline, as they are on the screen's pixels.
        val xs = pts.map { it.first * aspect }
        val ys = pts.map { it.second }
        val mx = xs.average().toFloat()
        val my = ys.average().toFloat()
        var sxx = 0f; var syy = 0f; var sxy = 0f
        for (i in pts.indices) {
            sxx += (xs[i] - mx) * (xs[i] - mx); syy += (ys[i] - my) * (ys[i] - my); sxy += (xs[i] - mx) * (ys[i] - my)
        }
        val common = sqrt((sxx - syy) * (sxx - syy) / 4 + sxy * sxy)
        val major = (sxx + syy) / 2 + common
        val minor = (sxx + syy) / 2 - common
        val ratio = sqrt(max(minor, 0f) / major)
        // Seen from straight above it is round: no direction to speak of.
        if (ratio < ROUND) {
            val tilt = 0.5f * atan2(2 * sxy, sxx - syy) * 180f / PI.toFloat()
            if (abs(tilt) > MAX_TILT) return Framing.TILTED
        }
        if (ratio < MIN_FLATNESS) return Framing.TOO_FLAT
        return Framing.GOOD
    }

    companion object {
        const val INSIDE = 0.96f
        /** Degrees the long side may be off the horizontal. */
        const val MAX_TILT = 8f
        const val ROUND = 0.9f
        const val MIN_FLATNESS = 0.4f
        /** Width of the arena, as a fraction of the frame's. */
        const val MIN_WIDTH = 0.6f
        const val MAX_OFF_CENTRE = 0.06f

        /** The two halves meet in the middle of the screen. */
        const val SPLIT = 0.5f
    }
}

/**
 * Looks for the rail in a [size] x [size] luminance snapshot of the whole frame: the strongest
 * ellipse, of any turn, made of edges that run along it. Part of the rail may be hidden or out of
 * the frame. Returns null when nothing looks enough like one, so the user can fall back to the rectangle.
 *
 * It looks first on a half-size picture, on a coarse grid, then slides the best ellipse into
 * place on the full-size one.
 */
object ArenaDetector {
    private const val SAMPLES = 40
    private const val REFINE_SAMPLES = 96
    private const val MIN_COVERAGE = 0.60f
    private const val MIN_INSIDE = 0.65f
    private const val MIN_EDGE = 14f
    /** How closely an edge must follow the ellipse (cosine of the angle between the two normals). */
    private const val ALIGNED = 0.9f
    /** A rail is a ring of edges with plain floor and table on both sides; busy texture is edges everywhere. */
    private const val MIN_CONTRAST = 0.3f
    private const val NEIGHBOUR = 0.18f
    private const val EPS = 1e-6f
    private val RATIOS = floatArrayOf(0.3f, 0.4f, 0.5f, 0.6f, 0.7f, 0.8f, 0.9f, 1.0f)
    /** Turns of 15 degrees: the long side may lie any way. */
    private const val TURNS = 12

    private class Edges(val size: Int, val gx: FloatArray, val gy: FloatArray, val threshold: Float)

    /**
     * [green] says which pixels are green, as [greenMask] gives: stadium rails are usually bright green, and
     * that is much easier to find than an edge. If it leads nowhere, or is null, the edges of the
     * luminance are used.
     */
    fun find(luma: IntArray, size: Int, green: BooleanArray? = null): Arena? {
        require(luma.size == size * size && size % 2 == 0)
        if (green != null && green.count { it } >= MIN_GREEN * size * size) {
            // There is a green rail in the picture: it is that or nothing. Edges would only find shelves and walls.
            return findGreen(green, size)
        }
        return findEdges(luma, size)
    }

    /** True for the pixels (ARGB) that are a clear, bright green. */
    fun greenMask(argb: IntArray): BooleanArray = BooleanArray(argb.size) { isGreen(argb[it]) }

    private fun isGreen(argb: Int): Boolean {
        val r = (argb shr 16) and 255
        val g = (argb shr 8) and 255
        val b = argb and 255
        val mx = g
        if (mx < 77 || r >= g || b >= g) return false           // bright enough, and green is the strongest
        val d = g - minOf(r, b)
        if (d * 100 < 30 * mx) return false                     // saturated enough
        val t = (b - r).toFloat() / d                            // hue 70..165 degrees
        return t > -0.833f && t < 0.75f
    }

    private fun findEdges(luma: IntArray, size: Int): Arena? {
        val fine = edges(luma, size)
        val half = size / 2
        val coarse = edges(halve(luma, size), half)

        val cs = FloatArray(SAMPLES) { cos(2 * PI * it / SAMPLES).toFloat() }
        val sn = FloatArray(SAMPLES) { sin(2 * PI * it / SAMPLES).toFloat() }
        val s = half.toFloat()
        val maxR = 0.49f * s
        var best: FloatArray? = null
        var bestScore = 0f
        var bestStrength = 0f
        var cx = 0.28f * s
        while (cx <= 0.72f * s) {
            var cy = 0.28f * s
            while (cy <= 0.72f * s) {
                var rx = 0.14f * s
                while (rx <= maxR) {
                    for (ratio in RATIOS) {
                        val ry = rx * ratio
                        if (ry < 0.08f * s) continue
                        for (turn in 0 until (if (ratio >= 0.95f) 1 else TURNS)) {
                            val p = floatArrayOf(cx, cy, rx, ry, (turn * PI / TURNS).toFloat())
                            val score = score(coarse, p, cs, sn)
                            // Equal scores are common (the check allows a pixel either way): the one whose edges are strongest wins.
                            if (score > bestScore - EPS && score > 0f) {
                                val strong = strength(coarse, p, cs, sn)
                                if (score > bestScore + EPS || strong > bestStrength) {
                                    bestScore = max(score, bestScore)
                                    bestStrength = strong
                                    best = p
                                }
                            }
                        }
                    }
                    rx += 0.025f * s
                }
                cy += 2f
            }
            cx += 2f
        }
        val found = best ?: return null
        if (bestScore < MIN_COVERAGE) return null
        val around = listOf(1 - NEIGHBOUR, 1 + NEIGHBOUR).map { k ->
            score(coarse, floatArrayOf(found[0], found[1], found[2] * k, found[3] * k, found[4]), cs, sn)
        }.average().toFloat()
        if (bestScore - around < MIN_CONTRAST) return null

        val p = refine(fine, floatArrayOf(found[0] * 2, found[1] * 2, found[2] * 2, found[3] * 2, found[4]))
        return Arena(p[0] / size, p[1] / size, p[2] / size, p[3] / size, p[4])
    }

    // ---- The rail found by its colour

    private const val MIN_GREEN = 0.004f
    private const val MIN_GREEN_COVERAGE = 0.55f
    private const val MIN_GREEN_CONTRAST = 0.4f
    private const val MIN_INSIDE_GREEN = 0.8f
    /** The arena is at least this wide (a fraction of the frame, as a radius): a rail is never small in the picture. */
    private const val MIN_GREEN_RADIUS = 0.2f
    private const val MIN_FINAL_RADIUS = 0.24f
    private const val PARTS = 8
    private const val PARTS_NEEDED = 0.75f

    /** A map of how green each pixel is, 1 or 0, and the same blurred so that there is a slope to climb. */
    private class Greens(val size: Int, val on: FloatArray, val soft: FloatArray)

    private fun greens(mask: BooleanArray, size: Int): Greens {
        val on = FloatArray(size * size) { if (mask[it]) 1f else 0f }
        val soft = FloatArray(size * size)
        for (y in 0 until size) for (x in 0 until size) {
            var t = 0f; var c = 0
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx; val yy = y + dy
                if (xx in 0 until size && yy in 0 until size) { t += on[yy * size + xx]; c++ }
            }
            soft[y * size + x] = t / c
        }
        return Greens(size, on, soft)
    }

    private fun findGreen(mask: BooleanArray, size: Int): Arena? {
        if (mask.count { it } < MIN_GREEN * size * size) return null
        val fine = greens(mask, size)
        val half = size / 2
        // A pixel of the half-size map is green if any of its four is: a thin rail must not vanish.
        val coarse = greens(BooleanArray(half * half) { i ->
            val x = (i % half) * 2; val y = (i / half) * 2
            mask[y * size + x] || mask[y * size + x + 1] || mask[(y + 1) * size + x] || mask[(y + 1) * size + x + 1]
        }, half)

        val cs = FloatArray(SAMPLES) { cos(2 * PI * it / SAMPLES).toFloat() }
        val sn = FloatArray(SAMPLES) { sin(2 * PI * it / SAMPLES).toFloat() }
        val s = half.toFloat()
        var best: FloatArray? = null
        var bestScore = 0f
        var bestStrength = 0f
        var cx = 0.28f * s
        while (cx <= 0.72f * s) {
            var cy = 0.28f * s
            while (cy <= 0.72f * s) {
                var rx = MIN_GREEN_RADIUS * s
                while (rx <= 0.49f * s) {
                    for (ratio in RATIOS) {
                        val ry = rx * ratio
                        if (ry < 0.08f * s) continue
                        for (turn in 0 until (if (ratio >= 0.95f) 1 else TURNS)) {
                            val p = floatArrayOf(cx, cy, rx, ry, (turn * PI / TURNS).toFloat())
                            val score = greenScore(coarse, p, cs, sn)
                            if (score > bestScore - EPS && score > 0f) {
                                val strong = greenStrength(coarse, p, cs, sn)
                                if (score > bestScore + EPS || strong > bestStrength) {
                                    bestScore = max(score, bestScore); bestStrength = strong; best = p
                                }
                            }
                        }
                    }
                    rx += 0.025f * s
                }
                cy += 2f
            }
            cx += 2f
        }
        val found = best ?: return null
        if (bestScore < MIN_GREEN_COVERAGE) return null
        // Green all around the ring, not only on it: a green table or a green wall is not a rail.
        val around = listOf(1 - NEIGHBOUR, 1 + NEIGHBOUR).map { k ->
            greenScore(coarse, floatArrayOf(found[0], found[1], found[2] * k, found[3] * k, found[4]), cs, sn)
        }.average().toFloat()
        if (bestScore - around < MIN_GREEN_CONTRAST) return null

        val rcs = FloatArray(REFINE_SAMPLES) { cos(2 * PI * it / REFINE_SAMPLES).toFloat() }
        val rsn = FloatArray(REFINE_SAMPLES) { sin(2 * PI * it / REFINE_SAMPLES).toFloat() }
        var p = floatArrayOf(found[0] * 2, found[1] * 2, found[2] * 2, found[3] * 2, found[4])
        var strong = greenStrength(fine, p, rcs, rsn)
        for ((step, turn) in listOf(4f to 0.14f, 3f to 0.10f, 2f to 0.07f, 1f to 0.035f)) {
            for (round in 0 until 12) {
                var improved = false
                for (k in 0 until 5) for (sign in floatArrayOf(-1f, 1f)) {
                    val q = p.copyOf().also { it[k] += sign * (if (k == 4) turn else step) }
                    if (q[2] < 4f || q[3] < 4f) continue
                    val v = greenStrength(fine, q, rcs, rsn)
                    if (v > strong + 1e-4f) { strong = v; p = q; improved = true }
                }
                if (!improved) break
            }
        }
        if (p[2] < MIN_FINAL_RADIUS * size) return null // the climb ended on a piece of the ring, not on the ring
        return Arena(p[0] / size, p[1] / size, p[2] / size, p[3] / size, p[4])
    }

    /**
     * Share of the ellipse (the part inside the frame) that lies on green, give or take a pixel. It counts
     * only if the green goes all the way round: in most of the eight parts of the ring, and most of the ring
     * is in the frame. A short green arc, or a green patch, is not a rail.
     */
    private fun greenScore(g: Greens, p: FloatArray, cs: FloatArray, sn: FloatArray): Float {
        val size = g.size
        val ca = cos(p[4]); val sa = sin(p[4])
        val perPart = cs.size / PARTS
        val inParts = IntArray(PARTS)
        val hitParts = IntArray(PARTS)
        var inside = 0
        var hits = 0
        for (k in cs.indices) {
            val lx = p[2] * cs[k]; val ly = p[3] * sn[k]
            val px = p[0] + lx * ca - ly * sa
            val py = p[1] + lx * sa + ly * ca
            if (px < 1.5f || py < 1.5f || px > size - 2.5f || py > size - 2.5f) continue
            inside++
            inParts[k / perPart]++
            val ux = cs[k] / p[2]; val uy = sn[k] / p[3]
            var nx = ux * ca - uy * sa
            var ny = ux * sa + uy * ca
            val n = sqrt(nx * nx + ny * ny)
            nx /= n; ny /= n
            for (o in -1..1) {
                val x = (px + nx * o).roundToInt().coerceIn(0, size - 1)
                val y = (py + ny * o).roundToInt().coerceIn(0, size - 1)
                if (g.on[y * size + x] > 0f) { hits++; hitParts[k / perPart]++; break }
            }
        }
        if (inside < MIN_INSIDE_GREEN * cs.size) return 0f
        val seen = (0 until PARTS).count { inParts[it] > 0 }
        val covered = (0 until PARTS).count { inParts[it] > 0 && hitParts[it] >= 0.45f * inParts[it] }
        if (covered < PARTS_NEEDED * seen) return 0f
        return hits.toFloat() / inside
    }

    /** Mean greenness exactly on the ellipse, on the blurred map. */
    private fun greenStrength(g: Greens, p: FloatArray, cs: FloatArray, sn: FloatArray): Float {
        val size = g.size
        val ca = cos(p[4]); val sa = sin(p[4])
        var total = 0f
        var n = 0
        for (k in cs.indices) {
            val lx = p[2] * cs[k]; val ly = p[3] * sn[k]
            val px = p[0] + lx * ca - ly * sa
            val py = p[1] + lx * sa + ly * ca
            if (px < 1.5f || py < 1.5f || px > size - 2.5f || py > size - 2.5f) continue
            n++
            total += g.soft[py.roundToInt() * size + px.roundToInt()]
        }
        return if (n == 0) 0f else total / n
    }

    private fun halve(luma: IntArray, size: Int): IntArray {
        val h = size / 2
        return IntArray(h * h) { i ->
            val x = (i % h) * 2
            val y = (i / h) * 2
            (luma[y * size + x] + luma[y * size + x + 1] + luma[(y + 1) * size + x] + luma[(y + 1) * size + x + 1]) / 4
        }
    }

    private fun edges(luma: IntArray, size: Int): Edges {
        val smooth = blur(luma, size)
        val gx = FloatArray(size * size)
        val gy = FloatArray(size * size)
        var sum = 0f
        for (y in 1 until size - 1) for (x in 1 until size - 1) {
            val i = y * size + x
            val a = smooth[i - size - 1]; val b = smooth[i - size]; val c = smooth[i - size + 1]
            val d = smooth[i - 1]; val f = smooth[i + 1]
            val g = smooth[i + size - 1]; val h = smooth[i + size]; val k = smooth[i + size + 1]
            gx[i] = (c + 2 * f + k) - (a + 2 * d + g)
            gy[i] = (g + 2 * h + k) - (a + 2 * b + c)
            sum += hypot(gx[i], gy[i])
        }
        // Gradients are 4 times a luminance step (Sobel weights).
        val mean = sum / ((size - 2) * (size - 2)) / 4f
        return Edges(size, gx, gy, max(MIN_EDGE, 2.2f * mean) * 4f)
    }

    /** Share of the ellipse (the part inside the frame) where an edge runs along it. */
    private fun score(e: Edges, p: FloatArray, cs: FloatArray, sn: FloatArray): Float {
        val size = e.size
        val ca = cos(p[4]); val sa = sin(p[4])
        var inside = 0
        var hits = 0
        for (k in cs.indices) {
            val lx = p[2] * cs[k]; val ly = p[3] * sn[k]
            val px = p[0] + lx * ca - ly * sa
            val py = p[1] + lx * sa + ly * ca
            if (px < 1.5f || py < 1.5f || px > size - 2.5f || py > size - 2.5f) continue
            inside++
            // The normal of the ellipse there.
            val ux = cs[k] / p[2]; val uy = sn[k] / p[3]
            var nx = ux * ca - uy * sa
            var ny = ux * sa + uy * ca
            val n = sqrt(nx * nx + ny * ny)
            nx /= n; ny /= n
            for (o in -1..1) {
                val x = (px + nx * o).roundToInt().coerceIn(1, size - 2)
                val y = (py + ny * o).roundToInt().coerceIn(1, size - 2)
                val i = y * size + x
                val along = abs(e.gx[i] * nx + e.gy[i] * ny)
                // A strong edge that runs along the ellipse: its gradient points across it.
                if (along >= e.threshold && along >= ALIGNED * hypot(e.gx[i], e.gy[i])) { hits++; break }
            }
        }
        return if (inside < MIN_INSIDE * cs.size) 0f else hits.toFloat() / inside
    }

    /** Mean strength of the edges along the ellipse; the root keeps one very bright spot from winning. */
    private fun strength(e: Edges, p: FloatArray, cs: FloatArray, sn: FloatArray): Float {
        val size = e.size
        val ca = cos(p[4]); val sa = sin(p[4])
        var total = 0f
        var n = 0
        for (k in cs.indices) {
            val lx = p[2] * cs[k]; val ly = p[3] * sn[k]
            val px = p[0] + lx * ca - ly * sa
            val py = p[1] + lx * sa + ly * ca
            if (px < 1.5f || py < 1.5f || px > size - 2.5f || py > size - 2.5f) continue
            n++
            val ux = cs[k] / p[2]; val uy = sn[k] / p[3]
            var nx = ux * ca - uy * sa
            var ny = ux * sa + uy * ca
            val len = sqrt(nx * nx + ny * ny)
            nx /= len; ny /= len
            val i = py.roundToInt() * size + px.roundToInt()
            total += sqrt(abs(e.gx[i] * nx + e.gy[i] * ny) / e.threshold)
        }
        return if (n == 0) 0f else total / n
    }

    /**
     * The search is on a coarse grid: slide the ellipse to where the edges are strongest. A wide rail has
     * an edge on each side and either fits, so the result may sit anywhere within the rail's width.
     */
    private fun refine(e: Edges, start: FloatArray): FloatArray {
        val cs = FloatArray(REFINE_SAMPLES) { cos(2 * PI * it / REFINE_SAMPLES).toFloat() }
        val sn = FloatArray(REFINE_SAMPLES) { sin(2 * PI * it / REFINE_SAMPLES).toFloat() }
        var p = start
        var best = strength(e, p, cs, sn)
        // Big steps first, to get out of the valley between the two edges of a wide rail.
        for ((step, turn) in listOf(4f to 0.14f, 3f to 0.10f, 2f to 0.07f, 1f to 0.035f)) {
            for (round in 0 until 12) {
                var improved = false
                for (k in 0 until 5) for (sign in floatArrayOf(-1f, 1f)) {
                    val q = p.copyOf().also { it[k] += sign * (if (k == 4) turn else step) }
                    if (q[2] < 4f || q[3] < 4f) continue
                    val v = strength(e, q, cs, sn)
                    if (v > best + 1e-4f) { best = v; p = q; improved = true }
                }
                if (!improved) break
            }
        }
        return p
    }

    private fun blur(luma: IntArray, size: Int): FloatArray {
        val out = FloatArray(luma.size)
        for (y in 0 until size) for (x in 0 until size) {
            var total = 0f
            var count = 0
            for (dy in -1..1) for (dx in -1..1) {
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until size && yy in 0 until size) { total += luma[yy * size + xx]; count++ }
            }
            out[y * size + x] = total / count
        }
        return out
    }
}
