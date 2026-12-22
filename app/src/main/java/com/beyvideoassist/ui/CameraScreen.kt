package com.beyvideoassist.ui

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.os.SystemClock
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.beyvideoassist.assist.Countdown
import com.beyvideoassist.assist.CountdownAudio
import com.beyvideoassist.assist.Arena
import com.beyvideoassist.assist.ArenaDetector
import com.beyvideoassist.assist.Framing
import com.beyvideoassist.assist.AreaChoice
import com.beyvideoassist.assist.AssistLog
import com.beyvideoassist.assist.AudioChoice
import com.beyvideoassist.assist.Everywhere
import com.beyvideoassist.assist.PendingTrails
import com.beyvideoassist.assist.TrailImage
import com.beyvideoassist.assist.TrailTracker
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.beyvideoassist.assist.LaunchArea
import com.beyvideoassist.assist.Sensitivity
import com.beyvideoassist.assist.ToleranceChoice
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.beyvideoassist.R
import com.beyvideoassist.RecordingSettings
import com.beyvideoassist.ResourceCheck
import com.beyvideoassist.Shortage
import com.beyvideoassist.VideoFiles
import com.beyvideoassist.recorder.CaptureConfig
import com.beyvideoassist.recorder.CaptureConfigChooser
import com.beyvideoassist.recorder.VideoRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Shorter recordings may not contain a single playable frame. */
private const val MIN_DURATION_MS = 500L
private const val READY_TIMEOUT_MS = 6_000L

@Composable
fun CameraScreen(onRecorded: (File, Int) -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val options = remember {
        CaptureConfigChooser.options(context.getSystemService(CameraManager::class.java))
    }
    var fps by remember { mutableIntStateOf(RecordingSettings.fps(context)) }
    var maxSeconds by remember { mutableIntStateOf(RecordingSettings.maxSeconds(context)) }
    val config = options.firstOrNull { it.fps == fps } ?: options.firstOrNull()
    if (config == null) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.camera_unavailable), color = Color.White, modifier = Modifier.padding(32.dp))
        }
        return
    }
    // A different mode needs a new preview surface and a new camera session.
    key(config) {
        CameraContent(
            config = config,
            options = options,
            maxSeconds = maxSeconds,
            onFps = { fps = it; RecordingSettings.setFps(context, it) },
            onMaxSeconds = { maxSeconds = it; RecordingSettings.setMaxSeconds(context, it) },
            onRecorded = onRecorded,
            onAbout = onAbout,
        )
    }
}

@Composable
private fun CameraContent(
    config: CaptureConfig,
    options: List<CaptureConfig>,
    maxSeconds: Int,
    onFps: (Int) -> Unit,
    onMaxSeconds: (Int) -> Unit,
    onRecorded: (File, Int) -> Unit,
    onAbout: () -> Unit,
) {
    val context = LocalContext.current
    val maxDurationMs = maxSeconds * 1000L
    var assisted by remember { mutableStateOf(RecordingSettings.assisted(context)) }
    var countdown by remember { mutableStateOf<Countdown?>(null) }
    val assistLog = remember { AssistLog() }
    var audioChoice by remember { mutableStateOf(RecordingSettings.audioChoice(context)) }
    val audioNames = stringArrayResource(R.array.audio_options).toList()
    var preview by remember { mutableStateOf<SurfaceView?>(null) }
    val words = stringArrayResource(R.array.countdown_words).toList()
    var areaChoice by remember { mutableStateOf(RecordingSettings.areaChoice(context)) }
    var customArea by remember { mutableStateOf(RecordingSettings.customArea(context)) }
    // Not null while the user is setting the custom area; nothing is kept until they confirm.
    var editing by remember { mutableStateOf<LaunchArea?>(null) }
    // The rail found in the frame. While it is set, the inside of the rail is watched instead of the rectangle.
    var arena by remember { mutableStateOf<Arena?>(null) }
    // 0 = nothing to say, 1 = looking, 2 = nothing found.
    var arenaSearch by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val area = when (areaChoice) {
        AreaChoice.LOW -> LaunchArea.LOW
        AreaChoice.MEDIUM -> LaunchArea.MEDIUM
        AreaChoice.HIGH -> LaunchArea.HIGH
        AreaChoice.CUSTOM -> customArea
    }
    fun findArena() {
        val view = preview ?: return
        if (arenaSearch == 1) return
        arenaSearch = 1
        scope.launch {
            val luma = snapshotLuma(view, ARENA_SNAPSHOT)
            val found = luma?.let { withContext(Dispatchers.Default) { ArenaDetector.find(it.luma, ARENA_SNAPSHOT, it.green) } }
            arena = found
            arenaSearch = if (found == null) 2 else 0
        }
    }
    // The voice is prepared as soon as the mode is on, so recording starts without waiting.
    LaunchedEffect(assisted) {
        if (assisted && countdown == null) countdown = CountdownAudio.create(context, words)
    }
    var toleranceChoice by remember { mutableStateOf(RecordingSettings.toleranceChoice(context)) }
    var customSensitivity by remember { mutableIntStateOf(RecordingSettings.customSensitivity(context)) }
    var showSensitivity by remember { mutableStateOf(false) }
    val sensitivity = toleranceChoice.sensitivity ?: customSensitivity

    // Shared by the buttons on screen and by the settings in the menu.
    val areaNames = stringArrayResource(R.array.area_options).toList()
    val toleranceNames = stringArrayResource(R.array.tolerance_options).toList()
    val toleranceValue = if (toleranceChoice == ToleranceChoice.CUSTOM) {
        stringResource(R.string.tolerance_custom_value, customSensitivity)
    } else {
        toleranceNames[toleranceChoice.ordinal]
    }
    fun selectArea(index: Int) {
        val choice = AreaChoice.entries[index]
        if (choice == AreaChoice.CUSTOM) {
            editing = customArea
        } else {
            areaChoice = choice
            RecordingSettings.setAreaChoice(context, choice)
        }
    }
    fun selectTolerance(index: Int) {
        val choice = ToleranceChoice.entries[index]
        if (choice == ToleranceChoice.CUSTOM) {
            showSensitivity = true
        } else {
            toleranceChoice = choice
            RecordingSettings.setToleranceChoice(context, choice)
        }
    }
    fun changeAssisted(on: Boolean) {
        assisted = on
        RecordingSettings.setAssisted(context, on)
    }
    if (showSensitivity) {
        SensitivityDialog(
            initial = customSensitivity,
            onConfirm = {
                customSensitivity = it
                toleranceChoice = ToleranceChoice.CUSTOM
                RecordingSettings.setCustomSensitivity(context, it)
                RecordingSettings.setToleranceChoice(context, ToleranceChoice.CUSTOM)
                showSensitivity = false
            },
            onDismiss = { showSensitivity = false },
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE -> resumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var surface by remember { mutableStateOf<Surface?>(null) }
    var recorder by remember { mutableStateOf<VideoRecorder?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    var ready by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var sessionKey by remember { mutableIntStateOf(0) }
    // The paths of the tops, followed while recording; the picture of the arena they are drawn on.
    var tracker by remember { mutableStateOf<TrailTracker?>(null) }
    var trailBackground by remember { mutableStateOf<Bitmap?>(null) }
    var askTrails by remember { mutableStateOf(false) }
    val errorFormat = stringResource(R.string.camera_error)
    val stuckMsg = stringResource(R.string.camera_stuck)
    val recordFailedMsg = stringResource(R.string.record_failed)

    // Enough storage and RAM? Checked at start, on every return to the app and before recording.
    var shortage by remember { mutableStateOf<Shortage?>(null) }
    var showShortage by remember { mutableStateOf(false) }
    fun checkResources(): Boolean {
        shortage = ResourceCheck.check(context, config.videoBitrate, maxSeconds.toLong())
        showShortage = shortage != null
        return shortage == null
    }
    // A longer video needs more free space: check again.
    fun selectSeconds(seconds: Int) {
        onMaxSeconds(seconds)
        shortage = ResourceCheck.check(context, config.videoBitrate, seconds.toLong())
        showShortage = shortage != null
    }
    val listener = remember {
        object : VideoRecorder.Listener {
            override fun onReady() { ready = true; error = null }
            override fun onError(message: String) {
                ready = false
                error = errorFormat.format(message)
            }
        }
    }

    fun finish(r: VideoRecorder, f: File) {
        finishing = true
        r.stopRecording { ok ->
            finishing = false
            recording = false
            if (ok) {
                val active = countdown
                val videoStart = r.videoStartedAt()
                if (assisted && active != null && videoStart != null) assistLog.save(f, videoStart, active)
                // The picture of the paths is kept until the next recording, when the user is asked about it.
                val followed = tracker
                val base = trailBackground
                if (followed != null && base != null) {
                    val trails = followed.trails()
                    if (trails.isNotEmpty()) {
                        runCatching { PendingTrails.set(TrailImage.render(base, trails, arena), "${f.nameWithoutExtension}_trails.jpg") }
                    }
                }
                onRecorded(f, config.fps)
            } else {
                Toast.makeText(context, recordFailedMsg, Toast.LENGTH_LONG).show()
                sessionKey++ // reopen the camera
            }
        }
    }

    // Camera open while the screen is visible and the preview surface exists.
    DisposableEffect(surface, resumed, sessionKey) {
        val s = surface
        if (s == null || !resumed) return@DisposableEffect onDispose { }
        val f = VideoFiles.newVideoFile(context) // also removes the previous video
        checkResources()
        error = null
        val audio = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val r = VideoRecorder(context, config, f, audio)
        recorder = r
        file = f
        ready = false
        r.open(s, listener)
        onDispose {
            // Leaving while recording (e.g. a phone call): keep what was recorded.
            if (r.isRecording) finish(r, f)
            r.close()
            recorder = null
            ready = false
        }
    }

    // The camera never became ready (busy, or the phone is out of resources).
    LaunchedEffect(recorder, ready) {
        if (recorder != null && !ready) {
            delay(READY_TIMEOUT_MS)
            if (error == null) error = stuckMsg
        }
    }

    fun stop() {
        val r = recorder ?: return
        val f = file ?: return
        if (!finishing && SystemClock.elapsedRealtime() - startedAt >= MIN_DURATION_MS) finish(r, f)
    }

    fun start() {
        val r = recorder ?: return
        // Record only when everything is in order.
        if (!ready || !resumed || recording || finishing || surface?.isValid != true) return
        if (editing != null || (assisted && countdown == null)) return
        if (PendingTrails.bitmap != null) { askTrails = true; return } // save the last video's paths first, or not
        if (!checkResources()) return
        startedAt = SystemClock.elapsedRealtime()
        assistLog.reset()
        elapsedMs = 0
        recording = true
        r.startRecording(listener)
    }

    // Follows the tops while recording, in every mode.
    LaunchedEffect(recording) {
        if (!recording) return@LaunchedEffect
        val follower = TrailTracker(TRAIL_SNAPSHOT, arena ?: if (assisted) area else Everywhere)
        tracker = follower
        trailBackground = null
        val begin = SystemClock.elapsedRealtime()
        val small = Bitmap.createBitmap(TRAIL_SNAPSHOT, TRAIL_SNAPSHOT, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(TRAIL_SNAPSHOT * TRAIL_SNAPSHOT)
        while (true) {
            delay(TRAIL_EVERY_MS)
            val view = preview
            val now = SystemClock.elapsedRealtime() - begin
            if (view == null || !view.holder.surface.isValid || now < TRAIL_SETTLE_MS) continue
            if (trailBackground == null && view.width > 0) {
                val picture = Bitmap.createBitmap(TRAIL_PICTURE_WIDTH, TRAIL_PICTURE_WIDTH * view.height / view.width, Bitmap.Config.ARGB_8888)
                if (copy(view, picture)) trailBackground = picture
            }
            if (copy(view, small)) {
                small.getPixels(pixels, 0, TRAIL_SNAPSHOT, 0, 0, TRAIL_SNAPSHOT, TRAIL_SNAPSHOT)
                for (i in pixels.indices) {
                    val p = pixels[i]
                    pixels[i] = (((p shr 16) and 255) * 3 + ((p shr 8) and 255) * 6 + (p and 255)) / 10
                }
                follower.add(pixels, now)
            }
        }
    }

    // Writing to the gallery needs a permission only before Android 10.
    var pendingWrite by remember { mutableStateOf<(() -> Unit)?>(null) }
    val trailsSavedMsg = stringResource(R.string.photo_saved)
    val trailsFailedMsg = stringResource(R.string.photo_failed)
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) pendingWrite?.invoke() else Toast.makeText(context, trailsFailedMsg, Toast.LENGTH_SHORT).show()
        pendingWrite = null
    }
    fun saveTrails() {
        val image = PendingTrails.bitmap ?: return
        val name = PendingTrails.name
        val save = {
            scope.launch {
                val ok = VideoFiles.savePhoto(context, image, name)
                Toast.makeText(context, if (ok) trailsSavedMsg else trailsFailedMsg, Toast.LENGTH_SHORT).show()
                PendingTrails.clear()
                askTrails = false
                start()
            }
            Unit
        }
        val perm = VideoFiles.legacyWritePermission
        if (perm != null && ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED) {
            pendingWrite = { save() }
            permLauncher.launch(perm)
        } else save()
    }
    if (askTrails) {
        PendingTrails.bitmap?.let { image ->
            AlertDialog(
                onDismissRequest = { askTrails = false },
                title = { Text(stringResource(R.string.trails_title)) },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            image.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.heightIn(max = 340.dp),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.trails_text))
                    }
                },
                confirmButton = { TextButton(onClick = { saveTrails() }) { Text(stringResource(R.string.trails_save)) } },
                dismissButton = {
                    TextButton(onClick = { PendingTrails.clear(); askTrails = false; start() }) {
                        Text(stringResource(R.string.trails_discard))
                    }
                },
            )
        }
    }

    // Back while recording stops it; while the file is being written it does nothing.
    BackHandler(enabled = recording || finishing) { stop() }
    BackHandler(enabled = editing != null) { editing = null }

    if (showShortage) {
        shortage?.let {
            ResourceDialog(it, onRecheck = { checkResources() }, onDismiss = { showShortage = false })
        }
    }

    // Timer + automatic stop at the maximum duration.
    LaunchedEffect(recording) {
        while (recording) {
            elapsedMs = SystemClock.elapsedRealtime() - startedAt
            if (elapsedMs >= maxDurationMs && !finishing) {
                val r = recorder
                val f = file
                if (r != null && f != null) finish(r, f)
            }
            delay(50)
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val w = config.size.width.toFloat()
        val h = config.size.height.toFloat()
        val aspect = if (config.sensorOrientation % 180 == 90) h / w else w / h
        AndroidView(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(aspect),
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    preview = this
                    holder.setFixedSize(config.size.width, config.size.height)
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = Unit
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            if (width == config.size.width && height == config.size.height) {
                                surface = holder.surface
                            }
                        }
                        override fun surfaceDestroyed(holder: SurfaceHolder) { surface = null }
                    })
                }
            },
        )

        if (assisted) {
            val active = countdown
            if (recording && !finishing && active != null) {
                AssistedRecording(active, preview, words, arena ?: area, sensitivity, assistLog)
            }
            if (editing == null && !finishing) {
                ArenaGuide(arena ?: area, Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(aspect))
            }
        }
        // From the menu the area can be set also while assisted mode is off.
        editing?.let {
            AreaEditor(it, { a -> editing = a }, Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(aspect))
        }

        val edited = editing
        if (edited != null) {
            Column(
                Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    stringResource(R.string.area_edit_hint),
                    color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 32.dp)
                        .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EditorButton(stringResource(R.string.area_cancel), Color.Black.copy(alpha = 0.65f)) { editing = null }
                    EditorButton(stringResource(R.string.area_confirm), Color(0xFF2E7D32)) {
                        customArea = edited
                        areaChoice = AreaChoice.CUSTOM
                        RecordingSettings.setCustomArea(context, edited)
                        RecordingSettings.setAreaChoice(context, AreaChoice.CUSTOM)
                        editing = null
                    }
                }
            }
            return@Box
        }

        // Top: capture mode, or timer while recording.
        Row(
            Modifier.align(Alignment.TopCenter).systemBarsPadding().padding(top = 12.dp)
                .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (recording) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Color.Red))
                Spacer(Modifier.width(8.dp))
                Text(formatTime(elapsedMs), color = Color.White, fontWeight = FontWeight.Bold)
                Text("  / ${maxSeconds}s", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
            } else {
                Text(
                    stringResource(R.string.capture_info, config.fps, config.size.width, config.size.height),
                    color = Color.White,
                )
            }
        }

        // Top right: menu (hidden while recording).
        if (!recording) {
            Box(
                Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(top = 4.dp, end = 4.dp)
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
            ) {
                OverflowMenu(
                    onAbout = onAbout,
                    tint = Color.White,
                    settings = if (finishing) emptyList() else listOf(
                        MenuSetting(
                            title = stringResource(R.string.assisted_title),
                            value = stringResource(if (assisted) R.string.yes else R.string.no),
                            options = listOf(stringResource(R.string.no), stringResource(R.string.yes)),
                            selected = if (assisted) 1 else 0,
                            onSelect = { changeAssisted(it == 1) },
                        ),
                        MenuSetting(
                            title = stringResource(R.string.area_title),
                            value = areaNames[areaChoice.ordinal],
                            options = areaNames,
                            selected = areaChoice.ordinal,
                            reselect = AreaChoice.CUSTOM.ordinal,
                            onSelect = { selectArea(it) },
                        ),
                        MenuSetting(
                            title = stringResource(R.string.tolerance_title),
                            value = toleranceValue,
                            options = toleranceNames,
                            selected = toleranceChoice.ordinal,
                            reselect = ToleranceChoice.CUSTOM.ordinal,
                            onSelect = { selectTolerance(it) },
                        ),
                        MenuSetting(
                            title = stringResource(R.string.audio_title),
                            value = audioNames[audioChoice.ordinal],
                            options = audioNames,
                            selected = audioChoice.ordinal,
                            onSelect = {
                                audioChoice = AudioChoice.entries[it]
                                RecordingSettings.setAudioChoice(context, audioChoice)
                            },
                        ),
                        MenuSetting(
                            title = stringResource(R.string.fps_title),
                            value = stringResource(R.string.capture_info, config.fps, config.size.width, config.size.height),
                            options = options.map { stringResource(R.string.capture_info, it.fps, it.size.width, it.size.height) },
                            selected = options.indexOfFirst { it.fps == config.fps },
                            onSelect = { onFps(options[it].fps) },
                        ),
                        MenuSetting(
                            title = stringResource(R.string.duration_title),
                            value = durationLabel(maxSeconds),
                            options = RecordingSettings.DURATIONS.map { durationLabel(it) },
                            selected = RecordingSettings.DURATIONS.indexOf(maxSeconds),
                            onSelect = { selectSeconds(RecordingSettings.DURATIONS[it]) },
                        ),
                    ),
                )
            }
        }

        error?.let {
            Text(
                it, color = Color.White,
                modifier = Modifier.align(Alignment.Center).padding(32.dp)
                    .background(Color.Black.copy(alpha = 0.7f)).padding(12.dp),
            )
        }

        // Bottom: record / stop button.
        Column(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!recording && !finishing) {
                if (assisted) {
                    Text(
                        stringResource(
                            when {
                                countdown == null -> R.string.assisted_preparing
                                arenaSearch == 1 -> R.string.arena_searching
                                arenaSearch == 2 -> R.string.arena_not_found
                                arena != null -> when (arena?.framing(aspect)) {
                                    Framing.CUT_OFF -> R.string.framing_cut_off
                                    Framing.TOO_SMALL -> R.string.framing_too_small
                                    Framing.OFF_CENTRE -> R.string.framing_off_centre
                                    Framing.TILTED -> R.string.framing_tilted
                                    Framing.TOO_FLAT -> R.string.framing_too_flat
                                    else -> R.string.framing_good
                                }
                                else -> R.string.assisted_hint
                            },
                        ),
                        color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 32.dp)
                            .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                Text(
                    stringResource(if (assisted) R.string.assisted_on else R.string.assisted_off),
                    color = Color.White, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(if (assisted) Color(0xFF2E7D32) else Color.Black.copy(alpha = 0.55f))
                        .clickable { changeAssisted(!assisted) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                )
                if (assisted) {
                    Text(
                        stringResource(if (arena != null) R.string.arena_remove else R.string.arena_find), color = Color.White, fontSize = 14.sp,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (arena != null) Color(0xFF2E7D32) else Color.Black.copy(alpha = 0.55f))
                            .clickable { if (arena != null) arena = null else findArena() }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    OptionChip(
                        label = stringResource(R.string.area_chip, areaNames[areaChoice.ordinal]),
                        title = stringResource(R.string.area_title),
                        options = AreaChoice.entries.map { it.ordinal },
                        selected = areaChoice.ordinal,
                        text = { areaNames[it] },
                        // "Custom" always opens the editor, also to change an area already set.
                        reselect = AreaChoice.CUSTOM.ordinal,
                        onSelect = { selectArea(it) },
                    )
                    OptionChip(
                        label = stringResource(R.string.tolerance_chip, toleranceValue),
                        title = stringResource(R.string.tolerance_title),
                        options = ToleranceChoice.entries.map { it.ordinal },
                        selected = toleranceChoice.ordinal,
                        text = { toleranceNames[it] },
                        reselect = ToleranceChoice.CUSTOM.ordinal,
                        onSelect = { selectTolerance(it) },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OptionChip(
                        label = stringResource(R.string.fps_value, config.fps),
                        title = stringResource(R.string.fps_title),
                        options = options.map { it.fps },
                        selected = config.fps,
                        text = { fps ->
                            val o = options.first { it.fps == fps }
                            stringResource(R.string.capture_info, fps, o.size.width, o.size.height)
                        },
                        onSelect = onFps,
                    )
                    OptionChip(
                        label = durationLabel(maxSeconds),
                        title = stringResource(R.string.duration_title),
                        options = RecordingSettings.DURATIONS,
                        selected = maxSeconds,
                        text = { durationLabel(it) },
                        onSelect = { selectSeconds(it) },
                    )
                }
            }
            if (finishing) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(80.dp))
                Text(stringResource(R.string.finishing), color = Color.White)
            } else {
                val label = stringResource(if (recording) R.string.stop else R.string.record)
                Box(
                    Modifier.size(84.dp).clip(CircleShape).border(5.dp, Color.White, CircleShape)
                        .semantics { contentDescription = label }
                        .clickable(enabled = ready || error != null) {
                            when {
                                recording -> stop()
                                ready -> start()
                                else -> sessionKey++ // retry after an error
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val inner = if (recording) Modifier.size(32.dp).clip(RoundedCornerShape(6.dp))
                    else Modifier.size(64.dp).clip(CircleShape)
                    Box(inner.background(if (ready && (recording || (shortage == null && (!assisted || countdown != null)))) Color(0xFFE53935) else Color.Gray))
                }
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

private const val ARENA_SNAPSHOT = 128
private const val TRAIL_SNAPSHOT = 128
private const val TRAIL_EVERY_MS = 60L
private const val TRAIL_SETTLE_MS = 500L
private const val TRAIL_PICTURE_WIDTH = 540

internal fun formatTime(ms: Long): String {
    val total = ms.coerceAtLeast(0)
    val min = total / 60_000
    val sec = (total / 1000) % 60
    val milli = total % 1000
    return "%02d:%02d.%03d".format(min, sec, milli)
}

@Composable
private fun EditorButton(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 16.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(color)
            .clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp),
    )
}

@Composable
private fun durationLabel(seconds: Int): String =
    if (seconds < 120) "$seconds s" else "${seconds / 60} min"

@Composable
private fun OptionChip(
    label: String,
    title: String,
    options: List<Int>,
    selected: Int,
    text: @Composable (Int) -> String,
    reselect: Int? = null,
    onSelect: (Int) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "$label  ▾", color = Color.White, fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClickLabel = title) { open = true }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Text(
                title, style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text(option)) },
                    leadingIcon = { RadioButton(selected = option == selected, onClick = null) },
                    onClick = { open = false; if (option != selected || option == reselect) onSelect(option) },
                )
            }
        }
    }
}
