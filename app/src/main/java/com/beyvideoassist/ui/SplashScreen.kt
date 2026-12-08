package com.beyvideoassist.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.beyvideoassist.R
import com.beyvideoassist.UpdateChecker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private val SplashTop = Color(0xFF1A2B6B)
private val SplashBottom = Color(0xFF0D1B4A)
private const val MIN_SPLASH_MS = 1400L
private const val MAX_CHECK_MS = 3500L

fun appVersion(context: android.content.Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

/**
 * Launch screen: app name, logo and version, centred in this order, while it asks GitHub
 * whether a newer version exists. Never waits more than a few seconds (works offline too).
 */
@Composable
fun SplashScreen(onDone: (UpdateChecker.Update?) -> Unit) {
    val context = LocalContext.current
    val version = remember { appVersion(context) }

    val appear = remember { Animatable(0f) }
    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "angle",
    )

    LaunchedEffect(Unit) {
        launch { appear.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        val start = SystemClock.elapsedRealtime()
        val update = withTimeoutOrNull(MAX_CHECK_MS) { UpdateChecker.check(version) }
        val left = MIN_SPLASH_MS - (SystemClock.elapsedRealtime() - start)
        if (left > 0) delay(left)
        onDone(update)
    }

    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(SplashTop, SplashBottom))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.alpha(appear.value).scale(0.9f + 0.1f * appear.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "BeyVideoAssist", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
            )
            Spacer(Modifier.height(28.dp))
            // The logo turns slowly, like a top spinning in its arena.
            Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                Image(
                    painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                    modifier = Modifier.size(300.dp).graphicsLayer { rotationZ = angle },
                )
            }
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.version, version),
                color = Color.White.copy(alpha = 0.8f), fontSize = 16.sp,
            )
        }
        Row(
            Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 40.dp).alpha(appear.value),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.checking_updates), color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
        }
    }
}

@Composable
fun UpdateDialog(update: UpdateChecker.Update, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val current = remember { appVersion(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_title)) },
        text = { Text(stringResource(R.string.update_text, update.version, current)) },
        confirmButton = {
            TextButton(onClick = { openUrl(context, update.url); onDismiss() }) {
                Text(stringResource(R.string.update_download))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) } },
    )
}
