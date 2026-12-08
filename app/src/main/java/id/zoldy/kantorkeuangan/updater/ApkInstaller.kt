package id.zoldy.kantorkeuangan.updater

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

class ApkInstaller(private val context: Context) {

    fun download(info: ReleaseInfo, onResult: (Boolean) -> Unit) {
        val fileName = "Keuangan-Kantor-v${info.tagName.removePrefix("v")}.apk"
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

        val request = DownloadManager.Request(Uri.parse(info.apkUrl)).apply {
            setTitle("Keuangan Kantor ${info.tagName}")
            setDescription("Memperbarui aplikasi Keuangan Kantor")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }

        val downloadId = try {
            manager.enqueue(request)
        } catch (e: Exception) {
            onResult(false)
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false
        var receiver: BroadcastReceiver? = null

        val timeout = Runnable {
            if (finished) return@Runnable
            finished = true
            receiver?.let { runCatching { context.unregisterReceiver(it) } }
            receiver = null
            onResult(false)
        }

        receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (finished) return
                if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != downloadId) return
                finished = true
                mainHandler.removeCallbacks(timeout)
                val ok = try {
                    installDownloaded(manager, downloadId)
                } catch (e: Exception) {
                    false
                }
                runCatching { context.unregisterReceiver(this) }
                receiver = null
                onResult(ok)
            }
        }

        ContextCompat.registerReceiver(
            context,
            receiver!!,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        mainHandler.postDelayed(timeout, 15 * 60 * 1000L)
    }

    private fun installDownloaded(manager: DownloadManager, downloadId: Long): Boolean {
        val cursor = manager.query(DownloadManager.Query()) ?: return false
        cursor.use { c ->
            val idIndex = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val statusIndex = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val fileIndex = c.getColumnIndex(DownloadManager.COLUMN_LOCAL_FILENAME)
            if (idIndex < 0 || statusIndex < 0 || fileIndex < 0) return false
            while (c.moveToNext()) {
                if (c.getLong(idIndex) != downloadId) continue
                if (c.getInt(statusIndex) != DownloadManager.STATUS_SUCCESSFUL) return false
                val path = c.getString(fileIndex) ?: return false
                val file = File(path)
                if (!file.exists() || file.length() <= 0) return false
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_ACTIVITY_NEW_TASK
                    )
                }
                return try {
                    context.startActivity(intent)
                    true
                } catch (e: Exception) {
                    false
                }
            }
        }
        return false
    }
}
