package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class ApkDownloadTest {

    private class FakeConnection(
        url: String,
        private val code: Int,
        private val body: ByteArray = ByteArray(0),
        private val location: String? = null
    ) : HttpURLConnection(URL(url)) {
        val headers = mutableMapOf<String, String>()

        override fun setRequestProperty(key: String, value: String) {
            headers[key] = value
        }

        override fun getResponseCode(): Int = code
        override fun getInputStream(): InputStream = ByteArrayInputStream(body)
        override fun getErrorStream(): InputStream? = null
        override fun getHeaderField(name: String?): String? =
            if (name.equals("Location", ignoreCase = true)) location else null
        override fun getContentLengthLong(): Long = body.size.toLong()
        override fun disconnect() {}
        override fun connect() {}
        override fun usingProxy(): Boolean = false
        override fun getLastModified(): Long = 0L
    }

    @Test fun `unduh meminta octet-stream lalu ikuti redirect tanpa token`() {
        val apiUrl = "https://api.github.com/repos/o/r/releases/assets/1"
        val cdnUrl = "https://release-assets.githubusercontent.com/asset"
        val apkBytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 10, 20, 30)
        val first = FakeConnection(apiUrl, 302, location = cdnUrl)
        val second = FakeConnection(cdnUrl, 200, body = apkBytes)
        val calls = ArrayDeque(listOf(first, second))
        val requestedUrls = mutableListOf<String>()
        val target = File.createTempFile("update", ".apk").apply { delete() }

        try {
            val result = ApkDownload.downloadTo(
                apkUrl = apiUrl,
                token = "rahasia",
                target = target,
                openConnection = { url ->
                    requestedUrls += url
                    calls.removeFirst()
                }
            )

            assertArrayEquals(apkBytes, result.readBytes())
            assertEquals("application/octet-stream", first.headers["Accept"])
            assertEquals("Bearer rahasia", first.headers["Authorization"])
            assertNull(second.headers["Authorization"])
            assertEquals(listOf(apiUrl, cdnUrl), requestedUrls)
        } finally {
            target.delete()
        }
    }

    @Test fun `respons json metadata bukan apk ditolak`() {
        val apiUrl = "https://api.github.com/repos/o/r/releases/assets/1"
        val conn = FakeConnection(apiUrl, 200, body = """{"message":"metadata"}""".toByteArray())
        val target = File.createTempFile("update", ".apk").apply { delete() }

        try {
            ApkDownload.downloadTo(
                apkUrl = apiUrl,
                token = "rahasia",
                target = target,
                openConnection = { conn }
            )
            fail("JSON metadata seharusnya ditolak")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("bukan file APK"))
        } finally {
            assertFalse(target.exists())
        }
    }
}
