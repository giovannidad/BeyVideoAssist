package com.beyvideoassist.ui

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.FilteringMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import com.beyvideoassist.RecordingSettings
import com.beyvideoassist.assist.AudioChoice
import com.beyvideoassist.assist.Bookmark
import com.beyvideoassist.assist.BookmarkKind
import com.beyvideoassist.assist.RecordingInfo
import com.beyvideoassist.assist.Side
import com.beyvideoassist.player.AudioRender
import kotlin.math.abs
import android.net.Uri
import android.util.Log
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import com.beyvideoassist.R
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.heightIn
import android.graphics.Bitmap
import com.beyvideoassist.assist.PendingTrails
import com.beyvideoassist.SocialExport
import com.beyvideoassist.VideoFiles
import com.beyvideoassist.player.FrameSeeker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToLong

private val SPEEDS = listOf(0.1f, 0.25f, 0.5f, 1f, 2f, 4f, 8f)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(file: File, fps: Int, onNewVideo: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Only videos recorded in assisted mode have bookmarks and a choice of audio.
    val info = remember(file) { RecordingInfo.load(file) }
    var audioChoice by remember { mutableStateOf(RecordingSettings.audioChoice(context)) }
    val audioNames = stringArrayResource(R.array.audio_options).toList()
    var audioReady by remember(file) { mutableStateOf(info == null) }

    val player = remember(file) {
        ExoPlayer.Builder(context)
            .setSeekParameters(SeekParameters.EXACT) // frame-accurate
            .build().apply {
                if (info == null) setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = false
                prepare()
            }
    }
    val seeker = remember(player) { FrameSeeker(player, scope) }
    val audioFailedMsg = stringResource(R.string.audio_failed)
    if (info != null) {
        LaunchedEffect(player, audioChoice) {
            player.pause()
            audioReady = false
            val soundtrack = try {
                AudioRender.soundtrack(file, info, audioChoice)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PlayerScreen", "soundtrack failed", e)
                Toast.makeText(context, audioFailedMsg, Toast.LENGTH_LONG).show()
                null
            }
            val position = player.currentPosition
            seeker.reset()
            player.setMediaSource(mediaSource(context, file, soundtrack), position)
            player.prepare()
            audioReady = true
        }
    }

    var isPlaying by remember { mutableStateOf(false) }
    var speed by remember { mutableFloatStateOf(1f) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var aspect by remember { mutableFloatStateOf(9f / 16f) }
    var videoW by remember { mutableIntStateOf(0) }
    var videoH by remember { mutableIntStateOf(0) }
    val textureView = remember { arrayOfNulls<TextureView>(1) }
    var failed by remember { mutableStateOf(false) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                if (player.duration > 0) durationMs = player.duration
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    aspect = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
                    videoW = videoSize.width
                    videoH = videoSize.height
                }
            }
            override fun onRenderedFirstFrame() = seeker.onFrameShown()
            override fun onPlayerError(error: PlaybackException) { failed = true }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { player.pause() }

    // Follow the playhead every display frame (cheap: just reads a number).
    LaunchedEffect(player) {
        while (true) {
            withFrameNanos { }
            positionMs = if (seeker.busy && seeker.targetMs >= 0) seeker.targetMs else player.currentPosition
        }
    }

    val frameMs = 1000.0 / fps
    fun currentFrame(): Long {
        val base = if (seeker.busy && seeker.targetMs >= 0) seeker.targetMs else player.currentPosition
        return (base / frameMs).roundToLong()
    }
    fun stepFrames(n: Int) {
        player.pause()
        val lastFrame = (durationMs / frameMs).toLong().coerceAtLeast(0)
        val target = (currentFrame() + n).coerceIn(0, lastFrame)
        seeker.seekTo((target * frameMs).toLong())
    }
    fun play(newSpeed: Float = speed) {
        if (!audioReady) return
        speed = newSpeed
        // Pitch follows speed: slowed-down audio sounds deeper, like a slowed tape.
        player.playbackParameters = PlaybackParameters(newSpeed, newSpeed)
        seeker.reset()
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }
    fun togglePlay() { if (player.isPlaying) player.pause() else play() }

    // Writing to the gallery needs a permission only before Android 10.
    var pendingWrite by remember { mutableStateOf<(() -> Unit)?>(null) }
    val savedMsg = stringResource(R.string.saved)
    val failedMsg = stringResource(R.string.save_failed)
    val photoSavedMsg = stringResource(R.string.photo_saved)
    val photoFailedMsg = stringResource(R.string.photo_failed)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingWrite?.invoke() else Toast.makeText(context, failedMsg, Toast.LENGTH_SHORT).show()
        pendingWrite = null
    }
    fun withWritePermission(action: () -> Unit) {
        val perm = VideoFiles.legacyWritePermission
        if (perm != null && ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED) {
            pendingWrite = action
            permLauncher.launch(perm)
        } else {
            action()
        }
    }
    fun save() = withWritePermission {
        scope.launch {
            val ok = VideoFiles.saveToGallery(context, file)
            Toast.makeText(context, if (ok) savedMsg else failedMsg, Toast.LENGTH_SHORT).show()
        }
    }
    // The paths of the tops of this video, if they were followed: offered until saved or discarded.
    var trailsShown by remember(file) { mutableStateOf(true) }
    // Share: a copy at the size social networks want; the original if the phone cannot convert it.
    var shareJob by remember { mutableStateOf<Job?>(null) }
    var shareProgress by remember { mutableIntStateOf(0) }
    val shareFallbackMsg = stringResource(R.string.share_original)
    fun share() {
        if (shareJob != null || !audioReady) return
        player.pause()
        shareProgress = 0
        shareJob = scope.launch {
            try {
                val out = try {
                    // Social copies always keep the ambient audio, whatever is chosen for playback.
                    SocialExport.export(context, file, fps, null) { shareProgress = it }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PlayerScreen", "social export failed", e)
                    Toast.makeText(context, shareFallbackMsg, Toast.LENGTH_LONG).show()
                    file
                }
                VideoFiles.share(context, out)
            } finally {
                shareJob = null
            }
        }
    }
    shareJob?.let { job ->
        AlertDialog(
            onDismissRequest = { job.cancel() },
            title = { Text(stringResource(R.string.share_preparing)) },
            text = {
                LinearProgressIndicator(progress = { shareProgress / 100f }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { job.cancel() }) { Text(stringResource(R.string.update_cancel)) }
            },
        )
    }

    // Frame photo: the frame on screen, at the video's full resolution.
    fun savePhoto() = withWritePermission {
        player.pause()
        scope.launch {
            var waited = 0
            while (seeker.busy && waited < 1000) { delay(20); waited += 20 }
            delay(50) // let the last seek reach the screen
            val tv = textureView[0]
            val bitmap = if (tv != null && tv.isAvailable && videoW > 0 && videoH > 0) {
                runCatching { tv.getBitmap(videoW, videoH) }.getOrNull()
            } else null
            val name = "${file.nameWithoutExtension}_frame${currentFrame() + 1}.jpg"
            val ok = bitmap != null && VideoFiles.savePhoto(context, bitmap, name)
            bitmap?.recycle()
            Toast.makeText(context, if (ok) photoSavedMsg else photoFailedMsg, Toast.LENGTH_SHORT).show()
        }
    }

    fun selectAudio(index: Int) {
        audioChoice = AudioChoice.entries[index]
        RecordingSettings.setAudioChoice(context, audioChoice)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            // ---------------- top bar
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { player.pause(); onNewVideo() }) {
                    Icon(painterResource(R.drawable.ic_videocam), contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.new_video))
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { savePhoto() }) {
                    Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = stringResource(R.string.photo))
                }
                IconButton(onClick = { save() }) {
                    Icon(painterResource(R.drawable.ic_save), contentDescription = stringResource(R.string.save))
                }
                IconButton(onClick = { share() }) {
                    Icon(painterResource(R.drawable.ic_share), contentDescription = stringResource(R.string.share))
                }
                OverflowMenu(
                    onAbout = onAbout,
                    onOpen = { player.pause() },
                    settings = if (info == null) emptyList() else listOf(
                        MenuSetting(
                            title = stringResource(R.string.audio_title),
                            value = audioNames[audioChoice.ordinal],
                            options = audioNames,
                            selected = audioChoice.ordinal,
                            onSelect = { selectAudio(it) },
                        ),
                    ),
                )
            }

            // ---------------- video with pinch zoom
            Box(Modifier.weight(1f).fillMaxWidth()) {
                ZoomableVideo(
                    player = player,
                    aspect = aspect,
                    onTexture = { textureView[0] = it },
                    onTap = { togglePlay() },
                    modifier = Modifier.fillMaxSize(),
                )
                if (info != null) {
                    AudioChip(
                        names = audioNames,
                        selected = audioChoice.ordinal,
                        label = if (audioReady) audioNames[audioChoice.ordinal] else stringResource(R.string.audio_preparing),
                        onSelect = { selectAudio(it) },
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    )
                }
            }
            if (failed) {
                Text(
                    stringResource(R.string.video_error), color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(8.dp),
                )
            }

            // ---------------- time + slider
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
                Text(formatTime(positionMs), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    "#${(positionMs / frameMs).roundToLong()} · $fps fps",
                    fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Text(formatTime(durationMs), fontFamily = FontFamily.Monospace, fontSize = 14.sp)
            }
            info?.launch?.let { if (it.first < durationMs) LaunchBar(it, durationMs, positionMs) }
            if (info != null && info.bookmarks.isNotEmpty()) {
                BookmarkBar(info.bookmarks, durationMs, positionMs) {
                    player.pause()
                    seeker.seekTo(it.timeMs.coerceAtMost(durationMs))
                }
            }
            Slider(
                value = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                onValueChange = {
                    player.pause()
                    seeker.seekTo((it * durationMs).toLong())
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(32.dp)
                    .drawWithContent {
                        drawContent()
                        val launch = info?.launch
                        if (launch != null && durationMs > 0 && launch.first < durationMs) {
                            val left = 2.dp.toPx() // half the thumb: where the track begins
                            for (ms in listOf(launch.first, launch.last)) {
                                val x = left + (size.width - 2 * left) * ms.coerceIn(0, durationMs) / durationMs
                                drawLine(Color(0xFF2E9E44), Offset(x, 5.dp.toPx()), Offset(x, size.height - 5.dp.toPx()), 2.5.dp.toPx(), StrokeCap.Round)
                            }
                        }
                    },
            )

            // ---------------- speeds (tap = play at that speed)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                SPEEDS.forEach { s ->
                    FilterChip(
                        selected = speed == s,
                        onClick = { play(s) },
                        label = { Text(speedLabel(s), fontSize = 12.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(),
                        modifier = Modifier.padding(horizontal = 1.dp),
                    )
                }
            }

            // ---------------- jog wheel with frame buttons and play/pause in the middle
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(onClick = { stepFrames(-1) }, modifier = Modifier.size(56.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_left),
                        contentDescription = stringResource(R.string.prev_frame),
                        modifier = Modifier.size(40.dp),
                    )
                }
                JogWheel(
                    modifier = Modifier.size(200.dp),
                    onTouchStart = { player.pause() },
                    onStep = { stepFrames(it) },
                ) {
                    FilledIconButton(
                        onClick = { togglePlay() },
                        modifier = Modifier.size(72.dp),
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(),
                    ) {
                        Icon(
                            painterResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                            contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
                            modifier = Modifier.size(40.dp),
                        )
                    }
                }
                IconButton(onClick = { stepFrames(1) }, modifier = Modifier.size(56.dp)) {
                    Icon(
                        painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.next_frame),
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        TrailsCard(
            file, Modifier.align(Alignment.BottomEnd).systemBarsPadding().padding(end = 12.dp, bottom = 12.dp),
            onSave = { image, name ->
                withWritePermission {
                    scope.launch {
                        val ok = VideoFiles.savePhoto(context, image, name)
                        Toast.makeText(context, if (ok) photoSavedMsg else photoFailedMsg, Toast.LENGTH_SHORT).show()
                        PendingTrails.clear()
                        trailsShown = false
                    }
                }
            },
            onDiscard = { PendingTrails.clear(); trailsShown = false },
            shown = trailsShown,
        )
    }
}

/** The video as it is, or its picture with [soundtrack] as the only audio. */
@OptIn(UnstableApi::class)
private fun mediaSource(context: Context, video: File, soundtrack: File?): MediaSource {
    val factory = DefaultMediaSourceFactory(context)
    val original = factory.createMediaSource(MediaItem.fromUri(Uri.fromFile(video)))
    if (soundtrack == null) return original
    return MergingMediaSource(
        true, true,
        FilteringMediaSource(original, C.TRACK_TYPE_VIDEO),
        factory.createMediaSource(MediaItem.fromUri(Uri.fromFile(soundtrack))),
    )
}

@Composable
private fun AudioChip(names: List<String>, selected: Int, label: String, onSelect: (Int) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Text(
            "$label  ▾", color = Color.White, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f))
                .clickable { open = true }.padding(horizontal = 14.dp, vertical = 9.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            names.forEachIndexed { i, name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    leadingIcon = { RadioButton(selected = i == selected, onClick = null) },
                    onClick = { open = false; if (i != selected) onSelect(i) },
                )
            }
        }
    }
}

/** "LAUNCH" above the slider, over the stretch of video where the word is said. */
@Composable
private fun LaunchBar(launch: LongRange, durationMs: Long, positionMs: Long) {
    val label = stringResource(R.string.launch_label)
    val measurer = rememberTextMeasurer()
    val green = Color(0xFF2E9E44)
    val on = positionMs in launch
    Canvas(Modifier.fillMaxWidth().height(27.dp)) {
        if (durationMs <= 0) return@Canvas
        val left = 14.dp.toPx() // as in BookmarkBar, to line up with the slider's track
        val width = size.width - 2 * left
        val from = left + width * launch.first.coerceIn(0, durationMs) / durationMs
        val to = left + width * launch.last.coerceIn(0, durationMs) / durationMs
        val text = measurer.measure(
            label,
            TextStyle(color = if (on) Color.White else green, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp),
        )
        val pill = Size(text.size.width + 16.dp.toPx(), 19.dp.toPx())
        val x = ((from + to - pill.width) / 2).coerceIn(4.dp.toPx(), maxOf(4.dp.toPx(), size.width - pill.width - 4.dp.toPx()))
        val corner = CornerRadius(pill.height / 2)
        if (on) drawRoundRect(green, Offset(x, 0f), pill, corner)
        else drawRoundRect(green, Offset(x, 0f), pill, corner, style = Stroke(1.5.dp.toPx()))
        drawText(text, topLeft = Offset(x + (pill.width - text.size.width) / 2, (pill.height - text.size.height) / 2))
        drawRoundRect(green, Offset(from, size.height - 5.dp.toPx()), Size(maxOf(3.dp.toPx(), to - from), 5.dp.toPx()), CornerRadius(2.5.dp.toPx()))
    }
}

/** Pins above the slider, one per movement. A tap goes to the closest one. */
@Composable
private fun BookmarkBar(bookmarks: List<Bookmark>, durationMs: Long, positionMs: Long, onClick: (Bookmark) -> Unit) {
    val description = stringResource(R.string.bookmarks)
    val current by rememberUpdatedState(onClick)
    val measurer = rememberTextMeasurer()
    val leftName = stringResource(R.string.side_left)
    val rightName = stringResource(R.string.side_right)
    // Same horizontal extent as the slider's track: its padding plus half the thumb.
    val inset = 14.dp
    Canvas(
        Modifier.fillMaxWidth().height(30.dp).semantics { contentDescription = description }
            .pointerInput(bookmarks, durationMs) {
                detectTapGestures { tap ->
                    if (durationMs <= 0) return@detectTapGestures
                    val left = inset.toPx()
                    val width = size.width - 2 * left
                    fun x(b: Bookmark) = left + width * b.timeMs.coerceAtMost(durationMs) / durationMs
                    val nearest = bookmarks.minBy { abs(x(it) - tap.x) }
                    if (abs(x(nearest) - tap.x) <= 24.dp.toPx()) current(nearest)
                }
            },
    ) {
        if (durationMs <= 0) return@Canvas
        val left = inset.toPx()
        val width = size.width - 2 * left
        var labels = 0 // bookmarks of both sides can be at the same moment: stack their names
        for (b in bookmarks) {
            val x = left + width * b.timeMs.coerceAtMost(durationMs) / durationMs
            val color = when (b.kind) {
                BookmarkKind.EARLY, BookmarkKind.LATE -> Color(0xFFE53935)
                BookmarkKind.ON_TIME -> Color(0xFF2E9E44)
                BookmarkKind.MOTION -> Color(0xFFFFA000)
            }
            val active = abs(b.timeMs - positionMs) < 120
            val r = (if (active) 10.dp else 8.dp).toPx()
            val head = Offset(x, r + 2.dp.toPx())
            drawLine(color, head, Offset(x, size.height), 2.5.dp.toPx())
            drawCircle(color, r, head)
            drawCircle(Color.White, r * 0.38f, head)
            // The blader's side, next to the pin the video is on.
            val side = when (b.side) { Side.LEFT -> leftName; Side.RIGHT -> rightName; Side.ANY -> null }
            if (active && side != null) {
                val text = measurer.measure(side, TextStyle(color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                val at = if (x + r + 4.dp.toPx() + text.size.width > size.width) x - r - 4.dp.toPx() - text.size.width else x + r + 4.dp.toPx()
                drawText(text, topLeft = Offset(at, 1.dp.toPx() + labels++ * text.size.height))
            }
        }
    }
}

private fun speedLabel(s: Float): String = when (s) {
    0.1f -> "0.1×"
    0.25f -> "¼×"
    0.5f -> "½×"
    else -> "${s.toInt()}×"
}

/** Video surface with pinch-to-zoom, pan, double tap to reset and single tap for play/pause. */
@Composable
private fun ZoomableVideo(
    player: ExoPlayer,
    aspect: Float,
    onTexture: (TextureView?) -> Unit,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = box.width * (s - 1f) / 2f
        val maxY = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier
            .background(Color.Black)
            .clipToBounds()
            .onSizeChanged { box = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val s = (scale * zoom).coerceIn(1f, 8f)
                    scale = s
                    offset = clamp(offset + pan, s)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { scale = 1f; offset = Offset.Zero },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx -> TextureView(ctx).also { player.setVideoTextureView(it); onTexture(it) } },
            onRelease = { player.clearVideoTextureView(it); onTexture(null) },
            modifier = Modifier
                .aspectRatio(aspect)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}


/** The picture of the paths of the tops, small, over the bottom right of the player, with the choice to save it or not. */
@Composable
private fun TrailsCard(video: File, modifier: Modifier, onSave: (Bitmap, String) -> Unit, onDiscard: () -> Unit, shown: Boolean) {
    val image = PendingTrails.bitmap
    if (!shown || image == null || !PendingTrails.name.startsWith(video.nameWithoutExtension)) return
    Column(
        modifier.width(190.dp).clip(RoundedCornerShape(14.dp)).background(Color.Black.copy(alpha = 0.78f)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.trails_title), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        androidx.compose.foundation.Image(
            image.asImageBitmap(), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp).clip(RoundedCornerShape(8.dp)),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onDiscard) { Text(stringResource(R.string.trails_discard), color = Color.White, fontSize = 12.sp) }
            TextButton(onClick = { onSave(image, PendingTrails.name) }) { Text(stringResource(R.string.trails_save), color = Color(0xFF69F0AE), fontSize = 12.sp) }
        }
    }
}
