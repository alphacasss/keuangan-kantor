package id.zoldy.kantorkeuangan.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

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
        return ApkDownload.downloadTo(
            apkUrl = info.apkUrl,
            token = token,
            target = target,
            onProgress = onProgress
        )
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
