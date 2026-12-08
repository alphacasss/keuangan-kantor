package id.zoldy.kantorkeuangan.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import id.zoldy.kantorkeuangan.updater.ReleaseInfo

@Composable
fun UpdateDialog(
    info: ReleaseInfo,
    onDownload: () -> Unit,
    onSnooze: () -> Unit,
    onOpenBrowser: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onSnooze,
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
            TextButton(onClick = onDownload) { Text("Unduh & pasang") }
        },
        dismissButton = {
            TextButton(onClick = onOpenBrowser) { Text("Buka di GitHub") }
        }
    )
}
