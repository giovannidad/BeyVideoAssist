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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beyvideoassist.R
import com.beyvideoassist.assist.AssistLog
import com.beyvideoassist.assist.Bookmark
import com.beyvideoassist.assist.BookmarkKind
import com.beyvideoassist.assist.Countdown
import com.beyvideoassist.assist.CountdownAudio
import com.beyvideoassist.assist.LaunchArea
import com.beyvideoassist.assist.LaunchDetector
import com.beyvideoassist.assist.Verdict
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs

private const val SNAPSHOT_SIZE = 96
/** Average time between something moving and it reaching the preview. */
private const val PREVIEW_LATENCY_MS = 60L
/** A top is seen when it reaches the stadium, this long (about) after it left the launcher. */
private const val FLIGHT_MS = 120L
/** The camera adjusts exposure when recording starts: do not look for motion yet. */
private const val SETTLE_MS = 500L

/** The rectangle the user points at the stadium. Fills the same box as the camera preview. */
@Composable
fun ArenaGuide(area: LaunchArea, modifier: Modifier) {
    Canvas(modifier) { drawArea(area) }
}

private fun DrawScope.drawArea(area: LaunchArea) {
    drawRect(
        color = Color.White.copy(alpha = 0.75f),
        topLeft = Offset(size.width * (1 - LaunchArea.WIDTH) / 2, size.height * area.top),
        size = Size(size.width * LaunchArea.WIDTH, size.height * area.height),
        style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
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
fun AssistedRecording(countdown: Countdown, preview: SurfaceView?, words: List<String>, area: LaunchArea, sensitivity: Int, log: AssistLog) {
    var elapsed by remember { mutableLongStateOf(0L) }
    var verdict by remember { mutableStateOf<Verdict?>(null) }

    LaunchedEffect(countdown) {
        val detector = LaunchDetector(SNAPSHOT_SIZE, area, sensitivity)
        val bitmap = Bitmap.createBitmap(SNAPSHOT_SIZE, SNAPSHOT_SIZE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(SNAPSHOT_SIZE * SNAPSHOT_SIZE)
        countdown.play()
        val start = SystemClock.elapsedRealtime()
        log.countdownStartedAt = start
        try {
            while (true) {
                elapsed = SystemClock.elapsedRealtime() - start
                if (elapsed >= SETTLE_MS && preview != null && preview.holder.surface.isValid) {
                    if (copy(preview, bitmap)) {
                        bitmap.getPixels(pixels, 0, SNAPSHOT_SIZE, 0, 0, SNAPSHOT_SIZE, SNAPSHOT_SIZE)
                        for (i in pixels.indices) {
                            val p = pixels[i]
                            pixels[i] = (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
                        }
                        val at = SystemClock.elapsedRealtime() - start - PREVIEW_LATENCY_MS - FLIGHT_MS // when the top left the launcher
                        detector.add(pixels, at)?.let { if (verdict == null) verdict = countdown.window.judge(it) }
                        while (log.movements.size < detector.events.size) {
                            val event = detector.events[log.movements.size]
                            val kind = if (log.movements.isNotEmpty()) BookmarkKind.MOTION else when (countdown.window.judge(event)) {
                                Verdict.EARLY -> BookmarkKind.EARLY
                                Verdict.ON_TIME -> BookmarkKind.ON_TIME
                                Verdict.LATE -> BookmarkKind.LATE
                            }
                            // The bookmark is where the movement is seen in the video, so without the flight time.
                            log.movements.add(Bookmark(start + event + FLIGHT_MS, kind))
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
        val foul = when (verdict) {
            Verdict.EARLY -> R.string.launch_early
            Verdict.LATE -> R.string.launch_late
            else -> null
        }
        if (foul != null) {
            Box(Modifier.fillMaxSize().border(18.dp, Color(0xFFFF1F1F)))
            Text(
                stringResource(foul), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 110.dp)
                    .background(Color(0xFFD50000), RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

private suspend fun copy(view: SurfaceView, into: Bitmap): Boolean = suspendCancellableCoroutine { cont ->
    try {
        PixelCopy.request(view, into, { result ->
            if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS)
        }, Handler(Looper.getMainLooper()))
    } catch (e: IllegalArgumentException) { // the surface went away
        if (cont.isActive) cont.resume(false)
    }
}
