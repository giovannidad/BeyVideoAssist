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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beyvideoassist.R
import com.beyvideoassist.assist.Countdown
import com.beyvideoassist.assist.CountdownAudio
import com.beyvideoassist.assist.LaunchDetector
import com.beyvideoassist.assist.Verdict
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private const val SNAPSHOT_SIZE = 96
/** Average time between something moving and it reaching the preview. */
private const val PREVIEW_LATENCY_MS = 60L
/** A top is seen when it reaches the stadium, this long (about) after it left the launcher. */
private const val FLIGHT_MS = 120L
/** The camera adjusts exposure when recording starts: do not look for motion yet. */
private const val SETTLE_MS = 500L

/** The oval the user points at the stadium. Fills the same box as the camera preview. */
@Composable
fun ArenaGuide(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width * LaunchDetector.RADIUS * 2
        val h = size.height * LaunchDetector.RADIUS * 2
        drawOval(
            color = Color.White.copy(alpha = 0.75f),
            topLeft = Offset((size.width - w) / 2, (size.height - h) / 2),
            size = Size(w, h),
            style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))),
        )
    }
}

/**
 * Runs while a recording in assisted mode is going on: plays the countdown, shows it, watches the
 * preview for the launch and frames the screen in red if it came too early or too late.
 */
@Composable
fun AssistedRecording(countdown: Countdown, preview: SurfaceView?, words: List<String>) {
    var elapsed by remember { mutableLongStateOf(0L) }
    var verdict by remember { mutableStateOf<Verdict?>(null) }

    LaunchedEffect(countdown) {
        val detector = LaunchDetector(SNAPSHOT_SIZE)
        val bitmap = Bitmap.createBitmap(SNAPSHOT_SIZE, SNAPSHOT_SIZE, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(SNAPSHOT_SIZE * SNAPSHOT_SIZE)
        countdown.play()
        val start = SystemClock.elapsedRealtime()
        try {
            while (true) {
                elapsed = SystemClock.elapsedRealtime() - start
                if (verdict == null && elapsed >= SETTLE_MS && preview != null && preview.holder.surface.isValid) {
                    if (copy(preview, bitmap)) {
                        bitmap.getPixels(pixels, 0, SNAPSHOT_SIZE, 0, 0, SNAPSHOT_SIZE, SNAPSHOT_SIZE)
                        for (i in pixels.indices) {
                            val p = pixels[i]
                            pixels[i] = (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
                        }
                        val at = SystemClock.elapsedRealtime() - start - PREVIEW_LATENCY_MS - FLIGHT_MS // when the top left the launcher
                        detector.add(pixels, at)?.let { verdict = countdown.window.judge(it) }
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
