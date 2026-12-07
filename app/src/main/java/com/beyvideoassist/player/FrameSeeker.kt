package com.beyvideoassist.player

import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coalesces rapid seek requests (jog wheel, slider) so the decoder is never flooded:
 * at most one seek is in flight; while it runs only the latest target is remembered.
 * This keeps scrubbing smooth instead of lagging behind the finger.
 */
class FrameSeeker(private val player: ExoPlayer, private val scope: CoroutineScope) {

    private var inFlight = false
    private var queued: Long? = null
    private var timeout: Job? = null

    /** Latest requested position in ms, or -1 if none since the last playback. */
    var targetMs: Long = -1L
        private set

    val busy: Boolean get() = inFlight || queued != null

    fun seekTo(positionMs: Long) {
        targetMs = positionMs
        if (inFlight) queued = positionMs else issue(positionMs)
    }

    /** Call when the player has shown the frame for the last seek. */
    fun onFrameShown() {
        timeout?.cancel()
        inFlight = false
        queued?.let {
            queued = null
            issue(it)
        }
    }

    fun reset() {
        timeout?.cancel()
        inFlight = false
        queued = null
        targetMs = -1L
    }

    private fun issue(positionMs: Long) {
        inFlight = true
        player.seekTo(positionMs)
        timeout?.cancel()
        // Safety net in case no frame callback arrives (e.g. same frame).
        timeout = scope.launch {
            delay(200)
            onFrameShown()
        }
    }
}
