package com.beyvideoassist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import com.beyvideoassist.ui.LocalOpenVideo
import com.beyvideoassist.ui.LocalOpenGuide
import com.beyvideoassist.ui.GuideScreen
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.beyvideoassist.ui.AboutScreen
import com.beyvideoassist.ui.BeyTheme
import com.beyvideoassist.ui.CameraScreen
import com.beyvideoassist.ui.PlayerScreen
import com.beyvideoassist.ui.SplashScreen
import com.beyvideoassist.ui.UpdateDialog
import com.beyvideoassist.ui.WhatsNewDialog
import java.io.File

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            VideoFiles.clear(this)       // leftovers from a previous run
            UpdateInstaller.clear(this)  // an update downloaded earlier is installed (or obsolete) by now
        }
        enableEdgeToEdge()
        setContent {
            BeyTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    App()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // The video is never kept after the app is closed (unless saved to the gallery).
        if (isFinishing) VideoFiles.clear(this)
    }
}

@Composable
private fun App() {
    val context = LocalContext.current

    // Splash screen once per launch, while checking GitHub for a newer version.
    var splashDone by rememberSaveable { mutableStateOf(false) }
    var update by remember { mutableStateOf<UpdateChecker.Update?>(null) }
    if (!splashDone) {
        SplashScreen(onDone = { update = it; splashDone = true })
        return
    }
    // After an update: what changed. It waits for the update dialog, if there is one.
    var news by remember { mutableStateOf(WhatsNew.pending(context)) }
    val available = update
    if (available != null) {
        UpdateDialog(available, onDismiss = { update = null })
    } else if (news.isNotEmpty()) {
        WhatsNewDialog(news, onDismiss = { WhatsNew.markSeen(context); news = emptyList() })
    }

    val required = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
    fun granted() = required.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    var hasPermissions by rememberSaveable { mutableStateOf(granted()) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermissions = granted()
        askedOnce = true
    }

    // Re-check when coming back from the system settings.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        hasPermissions = granted()
        onPauseOrDispose { }
    }

    if (!hasPermissions) {
        PermissionScreen(
            showSettings = askedOnce,
            onGrant = { launcher.launch(required) },
            onSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            },
        )
        androidx.compose.runtime.LaunchedEffect(Unit) { if (!askedOnce) launcher.launch(required) }
        return
    }

    // Current video (path + its fps), or null while on the camera screen.
    var videoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var videoFps by rememberSaveable { mutableStateOf(30) }

    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null || opening) return@rememberLauncherForActivityResult
        opening = true
        scope.launch {
            val opened = VideoFiles.import(context, uri)
            opening = false
            if (opened == null) {
                Toast.makeText(context, R.string.open_video_error, Toast.LENGTH_LONG).show()
            } else {
                videoFps = opened.second
                videoPath = opened.first.absolutePath
            }
        }
    }
    if (opening) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = { Text(stringResource(R.string.opening_video)) },
        )
    }

    // The About page is drawn on top, so the player keeps its position underneath.
    val openVideo = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    val openGuide = { showGuide = true }
    CompositionLocalProvider(LocalOpenVideo provides openVideo, LocalOpenGuide provides openGuide) { Box(Modifier.fillMaxSize()) {
        val path = videoPath
        if (path == null || !File(path).exists()) {
            CameraScreen(
                onRecorded = { file, fps ->
                    videoFps = fps
                    videoPath = file.absolutePath
                },
                onAbout = { showAbout = true },
            )
        } else {
            BackHandler(enabled = !showAbout && !showGuide) { videoPath = null; VideoFiles.clear(context) }
            key(path) {
                PlayerScreen(
                    file = File(path),
                    fps = videoFps,
                    onNewVideo = { videoPath = null; VideoFiles.clear(context) },
                    onAbout = { showAbout = true },
                )
            }
        }
        if (showAbout) {
            BackHandler { showAbout = false }
            AboutScreen(onBack = { showAbout = false })
        }
        if (showGuide) {
            BackHandler { showGuide = false }
            GuideScreen(onBack = { showGuide = false })
        }
    } }
}

@Composable
private fun PermissionScreen(showSettings: Boolean, onGrant: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.permission_text), textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onGrant) { Text(stringResource(R.string.permission_grant)) }
        if (showSettings) {
            TextButton(onClick = onSettings) { Text(stringResource(R.string.permission_settings)) }
        }
    }
}
