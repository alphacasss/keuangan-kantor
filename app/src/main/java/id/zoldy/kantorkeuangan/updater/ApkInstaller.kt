package id.zoldy.kantorkeuangan.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class ApkInstaller(private val context: Context) {

    /**
     * Mengunduh APK dengan header Authorization (perlu untuk repo private).
     * Redirect ditangani manual agar token tidak dikirim ke host CDN.
     * Blocking — panggil di Dispatchers.IO.
     */
    fun downloadAuthenticated(
        info: ReleaseInfo,
        token: String,
        onProgress: (Int) -> Unit = {}
    ): File {
        val target = File(context.cacheDir, "update.apk")
        var connection: HttpURLConnection = (URL(info.apkUrl).openConnection() as HttpURLConnection)
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = UpdatePolicy.CONNECT_TIMEOUT_MS
            connection.readTimeout = UpdatePolicy.READ_TIMEOUT_MS
            var redirects = 0
            while (true) {
                connection.requestMethod = "GET"
                if (redirects == 0) {
                    connection.setRequestProperty("Authorization", "Bearer $token")
                }
                connection.connect()
                val code = connection.responseCode
                when {
                    code in 300..399 -> {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        if (location.isNullOrBlank()) throw IOException("redirect tanpa Location")
                        connection = (URL(location).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = false
                            connectTimeout = UpdatePolicy.CONNECT_TIMEOUT_MS
                            readTimeout = UpdatePolicy.READ_TIMEOUT_MS
                        }
                        redirects++
                        check(redirects <= 5) { "redirect berlebihan" }
                    }
                    code == 200 -> break
                    else -> throw IOException("HTTP $code")
                }
            }
            val total = connection.contentLengthLong
            var done = 0L
            target.outputStream().use { out ->
                connection.inputStream.use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                        done += read
                        if (total > 0) onProgress(((done * 100) / total).toInt().coerceIn(0, 100))
                    }
                }
            }
            check(target.length() > 0) { "file kosong" }
            check(UpdatePolicy.downloadComplete(total, done)) { "unduhan terpotong" }
            return target
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    /** Buka Pengaturan izin install unknown-source untuk aplikasi ini. */
    fun requestInstallPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun installFile(file: File): Boolean {
        val canRequestInstalls = context.packageManager.canRequestPackageInstalls()
        if (!UpdatePolicy.canInstall(canRequestInstalls)) return false
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val dispatched = try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            false
        }
        return !UpdatePolicy.shouldFallbackToBrowser(
            canRequestInstalls = canRequestInstalls,
            intentDispatched = dispatched
        )
    }
}
