package com.beyvideoassist.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.beyvideoassist.R

const val REPO_URL = "https://github.com/giovannidad/BeyVideoAssist"

/** Opens a web page in the browser. The app itself never connects to the internet. */
fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_browser, Toast.LENGTH_SHORT).show()
    }
}

/** Opens the system's video picker; provided by the activity. */
val LocalOpenVideo = staticCompositionLocalOf<() -> Unit> { {} }

/** A setting shown in the ⋮ menu. [reselect] is an option that reacts also when already selected. */
class MenuSetting(
    val title: String,
    val value: String,
    val options: List<String>,
    val selected: Int,
    val reselect: Int? = null,
    val onSelect: (Int) -> Unit,
)

/** ⋮ button with the given [settings], "About" and "Source code on GitHub". */
@Composable
fun OverflowMenu(
    onAbout: () -> Unit,
    tint: Color = Color.Unspecified,
    onOpen: () -> Unit = {},
    settings: List<MenuSetting> = emptyList(),
) {
    val context = LocalContext.current
    val openVideo = LocalOpenVideo.current
    val openGuide = LocalOpenGuide.current
    var open by remember { mutableStateOf(false) }
    // Index of the setting whose options are shown, or -1 for the main list.
    var page by remember { mutableIntStateOf(-1) }
    Box {
        IconButton(onClick = { onOpen(); page = -1; open = true }) {
            Icon(
                painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.menu),
                tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val current = settings.getOrNull(page)
            if (current != null) {
                DropdownMenuItem(
                    text = { Text(current.title, fontWeight = FontWeight.Bold) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back)) },
                    onClick = { page = -1 },
                )
                HorizontalDivider()
                current.options.forEachIndexed { i, option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        leadingIcon = { RadioButton(selected = i == current.selected, onClick = null) },
                        onClick = {
                            open = false
                            if (i != current.selected || i == current.reselect) current.onSelect(i)
                        },
                    )
                }
                return@DropdownMenu
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.open_video)) },
                onClick = { open = false; openVideo() },
            )
            HorizontalDivider()
            settings.forEachIndexed { i, setting ->
                DropdownMenuItem(
                    text = {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(setting.title)
                            Text(setting.value, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    },
                    onClick = { page = i },
                )
            }
            if (settings.isNotEmpty()) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.guide)) },
                onClick = { open = false; openGuide() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.about)) },
                onClick = { open = false; onAbout() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.source_code)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_github), contentDescription = null) },
                onClick = { open = false; openUrl(context, REPO_URL) },
            )
        }
    }
}

/** About page: version, license and a button that opens the GitHub repository. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.about), style = MaterialTheme.typography.titleLarge)
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(112.dp).clip(RoundedCornerShape(26.dp)).background(Color(0xFF0D1B4A)),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null,
                        modifier = Modifier.size(168.dp))
                }
                Text("BeyVideoAssist", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.version, version), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.about_text), textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Button(onClick = { openUrl(context, REPO_URL) }) {
                    Icon(painterResource(R.drawable.ic_github), contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_repo))
                }
                Text("github.com/giovannidad/BeyVideoAssist", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.license), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
