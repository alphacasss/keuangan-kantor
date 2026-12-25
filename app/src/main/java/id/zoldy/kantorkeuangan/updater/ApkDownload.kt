package id.zoldy.kantorkeuangan.updater

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Logika unduhan APK yang bisa diuji tanpa Android. */
object ApkDownload {

    fun downloadTo(
        apkUrl: String,
        token: String,
        target: File,
        openConnection: (String) -> HttpURLConnection = { URL(it).openConnection() as HttpURLConnection },
        onProgress: (Int) -> Unit = {}
    ): File {
        var connection: HttpURLConnection = openConnection(apkUrl)
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = UpdatePolicy.CONNECT_TIMEOUT_MS
            connection.readTimeout = UpdatePolicy.READ_TIMEOUT_MS
            var redirects = 0
            while (true) {
                connection.requestMethod = "GET"
                if (redirects == 0) {
                    connection.setRequestProperty("Authorization", "Bearer $token")
                    // Endpoint aset API mengembalikan JSON metadata bila Accept tidak octet-stream.
                    connection.setRequestProperty("Accept", "application/octet-stream")
                    connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
                connection.connect()
                val code = connection.responseCode
                when {
                    code in 300..399 -> {
                        val location = connection.getHeaderField("Location")
                        connection.disconnect()
                        if (location.isNullOrBlank()) throw IOException("redirect tanpa Location")
                        connection = openConnection(location).apply {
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
            if (!hasApkMagic(target)) {
                target.delete()
                throw IOException("respons bukan file APK")
            }
            return target
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun hasApkMagic(file: File): Boolean {
        if (!file.isFile || file.length() < 2) return false
        return file.inputStream().use { input ->
            val magic = ByteArray(2)
            input.read(magic) == 2 &&
                magic[0] == 0x50.toByte() &&
                magic[1] == 0x4B.toByte()
        }
    }
}
