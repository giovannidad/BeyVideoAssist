package com.beyvideoassist.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Degrees of rotation for one frame when turning slowly. */
private const val DEG_PER_FRAME = 8f

/**
 * A jog wheel: turn clockwise to go forward, counter-clockwise to go back.
 * Slow turns move one frame at a time; fast spins accelerate so long videos are quick to cross.
 * [content] is drawn in the middle (the play/pause button) and receives its own taps.
 */
@Composable
fun JogWheel(
    modifier: Modifier = Modifier,
    onTouchStart: () -> Unit,
    onStep: (frames: Int) -> Unit,
    content: @Composable () -> Unit,
) {
    var rotation by remember { mutableFloatStateOf(0f) }
    val stepCallback by rememberUpdatedState(onStep)
    val startCallback by rememberUpdatedState(onTouchStart)
    val view = LocalView.current
    val ringColor = MaterialTheme.colorScheme.surfaceVariant
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.matchParentSize().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val c = Offset(size.width / 2f, size.height / 2f)
                    fun angleOf(p: Offset) = (atan2(p.y - c.y, p.x - c.x) * 180 / PI).toFloat()
                    startCallback()
                    var last = angleOf(down.position)
                    var lastTime = down.uptimeMillis
                    var acc = 0f
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val p = change.position
                        val dist = sqrt((p.x - c.x) * (p.x - c.x) + (p.y - c.y) * (p.y - c.y))
                        val a = angleOf(p)
                        var d = a - last
                        if (d > 180f) d -= 360f
                        if (d < -180f) d += 360f
                        last = a
                        // Ignore jitter right at the centre, where angles are meaningless.
                        if (dist > size.width * 0.12f) {
                            val dt = (change.uptimeMillis - lastTime).coerceAtLeast(1)
                            val speed = abs(d) / dt // degrees per millisecond
                            val accel = if (speed < 0.25f) 1f else min(30f, 1f + (speed - 0.25f) * 14f)
                            rotation += d
                            acc += d / DEG_PER_FRAME * accel
                            val steps = acc.toInt()
                            if (steps != 0) {
                                acc -= steps
                                stepCallback(steps)
                                if (abs(steps) == 1) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                        }
                        lastTime = change.uptimeMillis
                        change.consume()
                    }
                }
            }
        ) {
            val r = size.minDimension / 2f
            val c = this.center
            drawCircle(ringColor, radius = r, center = c)
            drawCircle(tickColor.copy(alpha = 0.25f), radius = r * 0.98f, center = c, style = Stroke(width = 2f))
            rotate(rotation, pivot = c) {
                val ticks = 48
                for (i in 0 until ticks) {
                    val ang = (i * 360f / ticks) * (PI / 180).toFloat()
                    val long = i % 4 == 0
                    val r1 = r * if (long) 0.72f else 0.80f
                    val r2 = r * 0.92f
                    drawLine(
                        color = tickColor.copy(alpha = if (long) 0.9f else 0.5f),
                        start = Offset(c.x + r1 * cos(ang), c.y + r1 * sin(ang)),
                        end = Offset(c.x + r2 * cos(ang), c.y + r2 * sin(ang)),
                        strokeWidth = if (long) 5f else 3f,
                    )
                }
                // Finger dimple
                drawCircle(accent, radius = r * 0.07f, center = Offset(c.x, c.y - r * 0.62f))
            }
        }
        content()
    }
}
