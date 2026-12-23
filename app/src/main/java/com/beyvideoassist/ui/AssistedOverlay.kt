package com.beyvideoassist.ui

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.PixelCopy
import android.view.SurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beyvideoassist.R
import com.beyvideoassist.assist.Arena
import com.beyvideoassist.assist.AssistLog
import com.beyvideoassist.assist.Bookmark
import com.beyvideoassist.assist.BookmarkKind
import com.beyvideoassist.assist.Countdown
import com.beyvideoassist.assist.CountdownAudio
import com.beyvideoassist.assist.LaunchArea
import com.beyvideoassist.assist.LaunchDetector
import com.beyvideoassist.assist.Side
import com.beyvideoassist.assist.Verdict
import com.beyvideoassist.assist.Watched
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs

private const val SNAPSHOT_SIZE = 96
/** Average time between something moving and it reaching the preview. */
private const val PREVIEW_LATENCY_MS = 60L
/** A top is seen when it reaches the stadium, this long (about) after it left the launcher. */
private const val FLIGHT_MS = 120L
/** The camera adjusts exposure when recording starts: motion is looked for only from this long after the button is pressed. */
const val DETECT_AFTER_MS = 800L
/** The countdown starts this long after the record button is pressed. */
const val COUNTDOWN_AFTER_MS = 1500L

/** The rectangle the user points at the stadium, or the rail found. Fills the same box as the camera preview. */
@Composable
fun ArenaGuide(watched: Watched, modifier: Modifier) {
    Canvas(modifier) {
        when (watched) {
            is LaunchArea -> drawArea(watched)
            is Arena -> drawArena(watched)
        }
    }
}

private fun DrawScope.drawArea(area: LaunchArea) {
    drawRect(
        color = Color.White.copy(alpha = 0.75f),
        topLeft = Offset(size.width * (1 - LaunchArea.WIDTH) / 2, size.height * area.top),
        size = Size(size.width * LaunchArea.WIDTH, size.height * area.height),
        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
    )
}

/** The rail as an ellipse, and the line down the middle of the screen that splits the two bladers. */
private fun DrawScope.drawArena(arena: Arena) {
    val green = Color(0xFF69F0AE)
    val path = Path()
    var top = Float.MAX_VALUE
    var bottom = 0f
    for (i in 0..72) {
        val (x, y) = arena.point((2 * Math.PI * i / 72).toFloat())
        top = minOf(top, y); bottom = maxOf(bottom, y)
        if (i == 0) path.moveTo(x * size.width, y * size.height) else path.lineTo(x * size.width, y * size.height)
    }
    path.close()
    drawPath(path, green.copy(alpha = 0.9f), style = Stroke(3.dp.toPx()))
    val mid = size.width * Arena.SPLIT
    drawLine(
        green.copy(alpha = 0.7f), Offset(mid, size.height * top), Offset(mid, size.height * bottom), 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f)),
    )
}

/**
 * Lets the user set the custom area by dragging its top and bottom edges. Fills the same box as
 * the camera preview. A drag moves the edge closest to where it started.
 */
@Composable
fun AreaEditor(area: LaunchArea, onChange: (LaunchArea) -> Unit, modifier: Modifier) {
    val current by rememberUpdatedState(area)
    Canvas(
        modifier.pointerInput(Unit) {
            var top = true
            var y = 0f
            detectVerticalDragGestures(
                onDragStart = {
                    val at = it.y / size.height
                    top = abs(at - current.top) < abs(at - current.bottom)
                    y = if (top) current.top else current.bottom
                },
                onVerticalDrag = { change, amount ->
                    change.consume()
                    y += amount / size.height
                    onChange(if (top) current.withTop(y) else current.withBottom(y))
                },
            )
        },
    ) {
        val left = size.width * (1 - LaunchArea.WIDTH) / 2
        val width = size.width * LaunchArea.WIDTH
        drawRect(
            Color.White.copy(alpha = 0.12f),
            topLeft = Offset(left, size.height * area.top), size = Size(width, size.height * area.height),
        )
        drawArea(area)
        val grip = Size(72.dp.toPx(), 10.dp.toPx())
        for (edge in listOf(area.top, area.bottom)) {
            val edgeY = size.height * edge
            val halo = Color.Black.copy(alpha = 0.45f)
            val rim = 2.dp.toPx()
            drawLine(halo, Offset(left, edgeY), Offset(left + width, edgeY), 3.dp.toPx() + 2 * rim)
            drawRoundRect(
                halo,
                topLeft = Offset((size.width - grip.width) / 2 - rim, edgeY - grip.height / 2 - rim),
                size = Size(grip.width + 2 * rim, grip.height + 2 * rim), cornerRadius = CornerRadius(grip.height / 2 + rim),
            )
            drawLine(Color.White, Offset(left, edgeY), Offset(left + width, edgeY), 3.dp.toPx())
            drawRoundRect(
                Color.White,
                topLeft = Offset((size.width - grip.width) / 2, edgeY - grip.height / 2),
                size = grip, cornerRadius = CornerRadius(grip.height / 2),
            )
        }
    }
}

/**
 * Runs while a recording in assisted mode is going on: plays the countdown, shows it, watches the
 * preview for the launch and frames the screen in red if it came too early or too late.
 */
@Composable
fun AssistedRecording(countdown: Countdown, preview: SurfaceView?, words: List<String>, watched: Watched, sensitivity: Int, log: AssistLog) {
    // From the start of the countdown: negative until it starts, so no word is shown before then.
    var elapsed by remember { mutableLongStateOf(-COUNTDOWN_AFTER_MS) }
    // One verdict for the area, or one for each blader when the rail was found.
    var verdicts by remember { mutableStateOf<Map<Side, Verdict>>(emptyMap()) }

    LaunchedEffect(countdown) {
        val detector = LaunchDetector(SNAPSHOT_SIZE, watched, sensitivity)
        val bitmap = Bitmap.createBitmap(SNAPSHOT_SIZE, SNAPSHOT_SIZE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(SNAPSHOT_SIZE * SNAPSHOT_SIZE)
        // Times are counted from the press of the button; the countdown starts COUNTDOWN_AFTER_MS later.
        val pressed = SystemClock.elapsedRealtime()
        var played = false
        try {
            while (true) {
                val sincePress = SystemClock.elapsedRealtime() - pressed
                elapsed = sincePress - COUNTDOWN_AFTER_MS
                if (!played && elapsed >= 0) {
                    played = true
                    log.countdownStartedAt = SystemClock.elapsedRealtime()
                    countdown.play()
                }
                if (sincePress >= DETECT_AFTER_MS && preview != null && preview.holder.surface.isValid) {
                    if (copy(preview, bitmap)) {
                        bitmap.getPixels(pixels, 0, SNAPSHOT_SIZE, 0, 0, SNAPSHOT_SIZE, SNAPSHOT_SIZE)
                        for (i in pixels.indices) {
                            val p = pixels[i]
                            pixels[i] = (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
                        }
                        val at = sincePress - PREVIEW_LATENCY_MS - FLIGHT_MS // when the top left the launcher, from the press
                        detector.add(pixels, at)
                        // Oldest movement first: of two early starts only the one that moved first is shown.
                        for (track in detector.tracks.sortedBy { it.onsetMs ?: Long.MAX_VALUE }) {
                            val onset = track.onsetMs ?: continue
                            if (track.launchSide in verdicts) continue
                            val verdict = countdown.window.judge(onset - COUNTDOWN_AFTER_MS)
                            if (verdict == Verdict.EARLY && Verdict.EARLY in verdicts.values) continue
                            verdicts = verdicts + (track.launchSide to verdict)
                        }
                        while (log.movements.size < detector.moves.size) {
                            val move = detector.moves[log.movements.size]
                            val kind = if (!move.first) BookmarkKind.MOTION else when (countdown.window.judge(move.timeMs - COUNTDOWN_AFTER_MS)) {
                                Verdict.EARLY -> BookmarkKind.EARLY
                                Verdict.ON_TIME -> BookmarkKind.ON_TIME
                                Verdict.LATE -> BookmarkKind.LATE
                            }
                            // The bookmark is where the movement is seen in the video, so without the flight time.
                            log.movements.add(Bookmark(pressed + move.timeMs + FLIGHT_MS, kind, move.side))
                        }
                    }
                }
                delay(25)
            }
        } finally {
            countdown.stop()
        }
    }

    Box(Modifier.fillMaxSize()) {
        val step = (elapsed / CountdownAudio.STEP_MS).toInt()
        val word = when {
            elapsed < 0 -> null
            step < words.lastIndex -> words[step]
            elapsed < countdown.window.endMs + 900 -> words.last()
            else -> null
        }
        if (word != null) {
            Text(
                word, color = Color.White,
                style = TextStyle(
                    fontSize = if (word.length <= 2) 180.sp else 72.sp, fontWeight = FontWeight.Black,
                    shadow = Shadow(Color.Black, blurRadius = 24f),
                ),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        for ((side, verdict) in verdicts) {
            val foul = when (verdict) {
                Verdict.EARLY -> R.string.launch_early
                Verdict.LATE -> R.string.launch_late
                else -> continue
            }
            val red = Color(0xFFFF1F1F)
            if (side == Side.ANY) {
                Box(Modifier.fillMaxSize().border(18.dp, red))
                Text(
                    stringResource(foul), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 110.dp)
                        .background(Color(0xFFD50000), RoundedCornerShape(50))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            } else {
                // A half is lit up as well as framed, so it is seen from across the table.
                val half = Modifier.fillMaxHeight().fillMaxWidth(0.5f)
                    .align(if (side == Side.LEFT) Alignment.CenterStart else Alignment.CenterEnd)
                    .background(red.copy(alpha = 0.28f)).border(18.dp, red)
                Box(half, contentAlignment = Alignment.TopCenter) {
                    Text(
                        stringResource(if (side == Side.LEFT) R.string.side_left else R.string.side_right) + "\n" + stringResource(foul),
                        color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 110.dp, start = 24.dp, end = 24.dp)
                            .background(Color(0xFFD50000), RoundedCornerShape(20.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

/** A [size] x [size] luminance snapshot of the preview, or null if it cannot be taken now. */
internal class Snapshot(val luma: IntArray, val green: BooleanArray)

internal suspend fun snapshotLuma(view: SurfaceView, size: Int): Snapshot? {
    if (!view.holder.surface.isValid) return null
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    if (!copy(view, bitmap)) return null
    val pixels = IntArray(size * size)
    bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
    val green = com.beyvideoassist.assist.ArenaDetector.greenMask(pixels)
    for (i in pixels.indices) {
        val p = pixels[i]
        pixels[i] = (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
    }
    return Snapshot(pixels, green)
}

internal suspend fun copy(view: SurfaceView, into: Bitmap): Boolean = suspendCancellableCoroutine { cont ->
    try {
        PixelCopy.request(view, into, { result ->
            if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
        }, Handler(Looper.getMainLooper()))
    } catch (e: IllegalArgumentException) { // the surface went away
        if (cont.isActive) cont.resume(false)
    }
}
