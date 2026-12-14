package com.beyvideoassist.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.beyvideoassist.R
import com.beyvideoassist.ResourceCheck
import com.beyvideoassist.Shortage

/** Tells the user what to free, and roughly how much, before recording is possible. */
@Composable
fun ResourceDialog(shortage: Shortage, onRecheck: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.resources_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (shortage.storageBytes > 0) {
                    Text(stringResource(R.string.resources_storage, ResourceCheck.roughly(shortage.storageBytes)))
                }
                if (shortage.ramBytes > 0) {
                    Text(stringResource(R.string.resources_ram, ResourceCheck.roughly(shortage.ramBytes)))
                }
            }
        },
        confirmButton = { TextButton(onClick = onRecheck) { Text(stringResource(R.string.resources_recheck)) } },
        dismissButton = {
            if (shortage.storageBytes > 0) {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
                }) { Text(stringResource(R.string.resources_manage)) }
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.resources_close)) }
        },
    )
}
