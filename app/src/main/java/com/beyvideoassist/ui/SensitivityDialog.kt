package com.beyvideoassist.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.beyvideoassist.R
import com.beyvideoassist.assist.Sensitivity
import kotlin.math.roundToInt

private val MARKS = listOf(Sensitivity.MIN, Sensitivity.DEFAULT, Sensitivity.MAX)

/** Lets the user pick a sensitivity on a scale with three marks that say what 1, 50 and 100 mean. */
@Composable
fun SensitivityDialog(initial: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    var value by remember { mutableIntStateOf(initial) }
    val meanings = stringArrayResource(R.array.sensitivity_marks)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sensitivity_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    value.toString(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Slider(
                    value = value.toFloat(),
                    onValueChange = { value = it.roundToInt() },
                    valueRange = Sensitivity.MIN.toFloat()..Sensitivity.MAX.toFloat(),
                )
                val tick = MaterialTheme.colorScheme.onSurfaceVariant
                Canvas(Modifier.fillMaxWidth().height(10.dp)) {
                    // The slider's track is inset by half its thumb.
                    val inset = 2.dp.toPx()
                    for (mark in MARKS) {
                        val x = inset + (size.width - 2 * inset) * (mark - Sensitivity.MIN) / (Sensitivity.MAX - Sensitivity.MIN)
                        drawLine(tick, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MARKS.forEach { Text(it.toString(), style = MaterialTheme.typography.labelMedium) }
                }
                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MARKS.forEachIndexed { i, mark ->
                        Row {
                            Text(mark.toString(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.width(32.dp))
                            Text(meanings[i], style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text(stringResource(R.string.area_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.area_cancel)) } },
    )
}
