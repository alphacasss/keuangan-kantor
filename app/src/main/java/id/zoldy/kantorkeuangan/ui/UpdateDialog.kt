package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import id.zoldy.kantorkeuangan.updater.ReleaseInfo
import id.zoldy.kantorkeuangan.updater.UpdatePolicy

@Composable
fun UpdateDialog(
    info: ReleaseInfo,
    onDownload: () -> Unit,
    onSnooze: () -> Unit,
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Versi baru tersedia") },
        text = {
            Text(
                text = buildString {
                    appendLine("${info.tagName} tersedia untuk Anda.")
                    if (info.notes.isNotBlank()) {
                        appendLine()
                        append(info.notes)
                    }
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onDownload) { Text(UpdatePolicy.DOWNLOAD) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onOpenBrowser) { Text(UpdatePolicy.OPEN_BROWSER) }
                TextButton(onClick = onSnooze) { Text(UpdatePolicy.SNOOZE) }
            }
        }
    )
}
