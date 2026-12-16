package com.beyvideoassist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.beyvideoassist.R

/** Opens the user guide; provided by the activity. */
val LocalOpenGuide = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * The user guide, offline. The text is docs/app/guide/<language>.md, shared with the web app and
 * packaged as an asset. Only the Markdown used there is understood: headings, lists and bold.
 */
@Composable
fun GuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val file = stringResource(R.string.guide_file)
    val lines = remember(file) {
        context.assets.open(file).bufferedReader().use { it.readLines() }.filter { it.isNotBlank() }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back),
                        tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.guide), style = MaterialTheme.typography.titleLarge)
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (line in lines) when {
                    line.startsWith("# ") -> Unit // the title is in the top bar
                    line.startsWith("## ") -> Text(
                        line.drop(3), Modifier.padding(top = 18.dp),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    line.startsWith("- ") -> Row {
                        Text("•", Modifier.width(18.dp), style = MaterialTheme.typography.bodyLarge)
                        Text(bold(line.drop(2)), style = MaterialTheme.typography.bodyLarge)
                    }
                    else -> Text(bold(line), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
    }
}

private fun bold(text: String): AnnotatedString = buildAnnotatedString {
    text.split("**").forEachIndexed { i, part ->
        if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
    }
}
