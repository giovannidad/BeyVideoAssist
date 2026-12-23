package com.beyvideoassist.assist

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.abs
import kotlin.math.hypot

/** The whole frame is watched. */
object Everywhere : Watched {
    override fun contains(x: Float, y: Float) = true
}

/** Where a top was at [timeMs]; x and y are fractions of the frame. */
data class TrailPoint(val timeMs: Long, val x: Float, val y: Float)

/** The path of one top. */
class Trail {
    val points = mutableListOf<TrailPoint>()
    val last get() = points.last()
    val length: Float
        get() = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
}

/**
 * Follows what moves in the arena, from small luminance snapshots of the preview, and keeps the path of
 * each top. A slow background is subtracted from every snapshot; what is left is grouped into blobs the
 * size of a top, and each blob goes to the path it continues (or starts one). Hands and the launcher are
 * bigger than a top and are skipped.
 */
class TrailTracker(private val size: Int, watched: Watched) {
    private val mask = BooleanArray(size * size) { i ->
        watched.contains(((i % size) + 0.5f) / size, ((i / size) + 0.5f) / size)
    }
    private val watchedCount = mask.count { it }
    private var background: FloatArray? = null
    private var previous: IntArray? = null
    private val all = mutableListOf<Trail>()

    private class Blob(var x: Float, var y: Float, var area: Int)

    fun add(luma: IntArray, timeMs: Long) {
        require(luma.size == size * size)
        val bg = background
        val before = previous
        previous = luma.copyOf()
        if (bg == null || before == null) { background = FloatArray(luma.size) { luma[it].toFloat() }; return }
        // What differs from the background is a candidate; it counts only if part of it also changed since the
        // last snapshot. What a top left behind (it was in the first picture, say) does not change: it is
        // not moving, and fades into the background.
        val moving = BooleanArray(luma.size)
        val changing = BooleanArray(luma.size)
        var count = 0
        for (i in luma.indices) {
            if (!mask[i]) continue
            changing[i] = abs(luma[i] - before[i]) > STEP
            if (abs(luma[i] - bg[i]) > DELTA) { moving[i] = true; count++ }
        }
        // Everything changed at once (light, or the phone moved): start again from this picture.
        if (watchedCount == 0 || count > LIGHT_CHANGE * watchedCount) {
            for (i in luma.indices) bg[i] = luma[i].toFloat()
            return
        }
        // A still top fades into the background slowly, the rest of the arena quickly.
        for (i in luma.indices) bg[i] += (luma[i] - bg[i]) * (if (moving[i]) SLOW else FAST)
        follow(blobs(moving, changing), timeMs)
    }

    private fun blobs(moving: BooleanArray, changing: BooleanArray): List<Blob> {
        val seen = BooleanArray(moving.size)
        val found = mutableListOf<Blob>()
        val stack = IntArray(moving.size)
        for (start in moving.indices) {
            if (!moving[start] || seen[start]) continue
            var top = 0
            stack[top++] = start
            seen[start] = true
            var area = 0; var active = 0; var sx = 0L; var sy = 0L
            while (top > 0) {
                val i = stack[--top]
                val x = i % size; val y = i / size
                area++; sx += x; sy += y
                if (changing[i]) active++
                if (x > 0 && moving[i - 1] && !seen[i - 1]) { seen[i - 1] = true; stack[top++] = i - 1 }
                if (x < size - 1 && moving[i + 1] && !seen[i + 1]) { seen[i + 1] = true; stack[top++] = i + 1 }
                if (y > 0 && moving[i - size] && !seen[i - size]) { seen[i - size] = true; stack[top++] = i - size }
                if (y < size - 1 && moving[i + size] && !seen[i + size]) { seen[i + size] = true; stack[top++] = i + size }
            }
            if (active >= MIN_ACTIVE) found.add(Blob((sx.toFloat() / area + 0.5f) / size, (sy.toFloat() / area + 0.5f) / size, area))
        }
        // The pieces of one top (its pattern, its blur) are close together: join them.
        val merged = mutableListOf<Blob>()
        for (b in found.sortedByDescending { it.area }) {
            val near = merged.firstOrNull { hypot(it.x - b.x, it.y - b.y) < JOIN }
            if (near == null) merged.add(b) else {
                val n = near.area + b.area
                near.x = (near.x * near.area + b.x * b.area) / n
                near.y = (near.y * near.area + b.y * b.area) / n
                near.area = n
            }
        }
        val min = MIN_AREA * size * size
        val max = MAX_AREA * size * size
        return merged.filter { it.area >= min && it.area <= max }.take(MAX_BLOBS)
    }

    private fun follow(blobs: List<Blob>, timeMs: Long) {
        // Every blob with every path it could continue; the closest pairs first.
        class Pair(val blob: Blob, val trail: Trail, val distance: Float)
        val pairs = mutableListOf<Pair>()
        for (b in blobs) for (t in all) {
            val gap = timeMs - t.last.timeMs
            val limit = if (gap <= LIVE_MS) GATE else if (gap <= LOST_MS) LOST_GATE else continue
            val d = hypot(b.x - t.last.x, b.y - t.last.y)
            if (d <= limit) pairs.add(Pair(b, t, d))
        }
        val usedBlobs = mutableSetOf<Blob>()
        val usedTrails = mutableSetOf<Trail>()
        for (p in pairs.sortedBy { it.distance }) {
            if (p.blob in usedBlobs || p.trail in usedTrails) continue
            usedBlobs.add(p.blob); usedTrails.add(p.trail)
            p.trail.points.add(TrailPoint(timeMs, p.blob.x, p.blob.y))
        }
        for (b in blobs) {
            if (b in usedBlobs) continue
            val live = all.count { timeMs - it.last.timeMs <= LIVE_MS }
            if (live >= MAX_LIVE || all.size >= MAX_TRAILS) continue
            all.add(Trail().also { it.points.add(TrailPoint(timeMs, b.x, b.y)) })
        }
    }

    /** The paths worth showing: long enough to be a top and not a flicker, the longest [MAX_SHOWN], in order of appearance. */
    fun trails(): List<Trail> = all
        .filter { it.points.size >= MIN_POINTS && it.length >= MIN_LENGTH }
        .sortedByDescending { it.length }.take(MAX_SHOWN)
        .sortedBy { it.points.first().timeMs }

    companion object {
        const val DELTA = 24
        const val STEP = 12
        const val MIN_ACTIVE = 3
        const val FAST = 0.05f
        const val SLOW = 0.004f
        const val LIGHT_CHANGE = 0.35f
        const val MIN_AREA = 0.0004f
        const val MAX_AREA = 0.06f
        const val JOIN = 0.07f
        const val MAX_BLOBS = 4
        const val GATE = 0.15f
        const val LOST_GATE = 0.25f
        const val LIVE_MS = 500L
        const val LOST_MS = 1500L
        const val MAX_LIVE = 2
        const val MAX_TRAILS = 8
        const val MIN_POINTS = 6
        const val MIN_LENGTH = 0.15f
        /** There are two bladers: never more than two paths. */
        const val MAX_SHOWN = 2
    }
}

/** Draws the paths over a picture of the arena. */
object TrailImage {
    /** Easy to tell apart from each other and from the arena. */
    val COLORS = intArrayOf(0xFFFF5252.toInt(), 0xFF40C4FF.toInt(), 0xFFFFEB3B.toInt(), 0xFFE040FB.toInt())

    fun render(background: Bitmap, trails: List<Trail>, arena: Arena?): Bitmap {
        val out = background.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val w = out.width.toFloat(); val h = out.height.toFloat()
        val line = w * 0.012f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        arena?.let {
            val ring = Path()
            for (i in 0..72) {
                val (x, y) = it.point((2 * Math.PI * i / 72).toFloat())
                if (i == 0) ring.moveTo(x * w, y * h) else ring.lineTo(x * w, y * h)
            }
            ring.close()
            paint.color = 0xB0FFFFFF.toInt(); paint.strokeWidth = line * 0.4f
            c.drawPath(ring, paint)
        }
        for ((n, trail) in trails.withIndex()) {
            val color = COLORS[n % COLORS.size]
            val pts = smooth(trail.points)
            val path = Path()
            pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x * w, p.y * h) else path.lineTo(p.x * w, p.y * h) }
            paint.style = Paint.Style.STROKE
            paint.color = 0xA0000000.toInt(); paint.strokeWidth = line * 1.8f
            c.drawPath(path, paint)
            paint.color = color; paint.strokeWidth = line
            c.drawPath(path, paint)
            // Where it started (ring) and where it ended (dot).
            val first = pts.first(); val last = pts.last()
            paint.style = Paint.Style.FILL
            paint.color = 0xFF000000.toInt(); c.drawCircle(last.x * w, last.y * h, line * 2.4f, paint)
            paint.color = color; c.drawCircle(last.x * w, last.y * h, line * 1.8f, paint)
            paint.style = Paint.Style.STROKE
            paint.color = 0xFF000000.toInt(); paint.strokeWidth = line * 0.8f; c.drawCircle(first.x * w, first.y * h, line * 2.4f, paint)
            paint.color = color; paint.strokeWidth = line * 0.5f; c.drawCircle(first.x * w, first.y * h, line * 2.4f, paint)
        }
        return out
    }

    /** A moving average over three points, so the path does not tremble with the pixels. */
    internal fun smooth(points: List<TrailPoint>): List<TrailPoint> =
        if (points.size < 3) points else points.indices.map { i ->
            val a = points[maxOf(0, i - 1)]; val b = points[i]; val d = points[minOf(points.lastIndex, i + 1)]
            TrailPoint(b.timeMs, (a.x + b.x + d.x) / 3, (a.y + b.y + d.y) / 3)
        }
}

/** The image of the last video's trails, kept until the user says whether to save it. */
object PendingTrails {
    var bitmap: Bitmap? = null
        private set
    var name: String = "trails.jpg"
        private set

    fun set(image: Bitmap, name: String) {
        bitmap?.recycle()
        bitmap = image
        this.name = name
    }

    fun clear() {
        bitmap?.recycle()
        bitmap = null
    }
}
