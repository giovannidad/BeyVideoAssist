package com.beyvideoassist.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.beyvideoassist.R
import com.beyvideoassist.UpdateChecker
import com.beyvideoassist.UpdateInstaller
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private enum class Step { ASK, DOWNLOADING, ALLOW_INSTALL, FAILED }

/**
 * "Update available" → download inside the app (with progress) → system installer.
 * The user confirms the installation in Android's own screen.
 */
@Composable
fun UpdateDialog(update: UpdateChecker.Update, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val current = remember { appVersion(context) }
    var step by remember { mutableStateOf(Step.ASK) }
    var progress by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var apk by remember { mutableStateOf<File?>(null) }

    // Back from "Install unknown apps": install if the user turned the switch on.
    val allowLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val file = apk
        if (file != null && UpdateInstaller.canInstall(context)) {
            UpdateInstaller.install(context, file)
            onDismiss()
        }
    }

    fun installOrAsk(file: File) {
        apk = file
        if (UpdateInstaller.canInstall(context)) {
            UpdateInstaller.install(context, file)
            onDismiss()
        } else {
            step = Step.ALLOW_INSTALL
        }
    }

    fun start() {
        val url = update.apkUrl
        if (url == null) { openUrl(context, update.pageUrl); onDismiss(); return }
        step = Step.DOWNLOADING
        progress = 0f
        job = scope.launch {
            var shown = -2
            val file = UpdateInstaller.download(context, url, update.version) { p ->
                val pct = if (p < 0) -1 else (p * 100).roundToInt()
                if (pct != shown) { shown = pct; progress = p }
            }
            if (file != null) installOrAsk(file) else step = Step.FAILED
        }
    }

    when (step) {
        Step.ASK -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_title)) },
            text = { Text(stringResource(R.string.update_text, update.version, current)) },
            confirmButton = { TextButton(onClick = { start() }) { Text(stringResource(R.string.update_install)) } },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
        )

        Step.DOWNLOADING -> AlertDialog(
            onDismissRequest = { }, // only "Cancel" stops the download
            title = { Text(stringResource(R.string.update_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.update_downloading, update.version))
                    Spacer(Modifier.height(16.dp))
                    if (progress >= 0f) {
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        Text("${(progress * 100).roundToInt()}%")
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { },
            dismissButton = {
                TextButton(onClick = { job?.cancel(); onDismiss() }) { Text(stringResource(R.string.update_cancel)) }
            },
        )

        Step.ALLOW_INSTALL -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_allow_title)) },
            text = { Text(stringResource(R.string.update_allow_text)) },
            confirmButton = {
                TextButton(onClick = { allowLauncher.launch(UpdateInstaller.allowInstallIntent(context)) }) {
                    Text(stringResource(R.string.update_allow_go))
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
        )

        Step.FAILED -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(R.string.update_title)) },
            text = { Text(stringResource(R.string.update_failed)) },
            confirmButton = { TextButton(onClick = { start() }) { Text(stringResource(R.string.update_retry)) } },
            dismissButton = {
                TextButton(onClick = { openUrl(context, update.apkUrl ?: update.pageUrl); onDismiss() }) {
                    Text(stringResource(R.string.update_browser))
                }
            },
        )
    }
}
