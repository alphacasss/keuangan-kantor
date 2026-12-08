package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

class UpdateCheckerTest {

    private class FakeConnection(
        private val code: Int,
        private val body: String
    ) : HttpURLConnection(URL("https://api.github.com/test")) {
        override fun getResponseCode(): Int = code
        override fun getInputStream(): InputStream = body.byteInputStream()
        override fun getErrorStream(): InputStream? = null
        override fun disconnect() {}
        override fun connect() {}
        override fun usingProxy(): Boolean = false
        override fun getLastModified(): Long = 0L
    }

    @Test
    fun `token kosong tidak menunggu kearah mana pun`() {
        var called = false
        val checker = UpdateChecker("") { called = true; FakeConnection(200, "{}") }
        assertNull(checker.checkLatest())
        assertNull(checker.checkLatest())
        assertFalse(called)
    }

    @Test
    fun `respons 401 menghasilkan null`() {
        val checker = UpdateChecker("bad") { FakeConnection(401, "unauthorized") }
        assertNull(checker.checkLatest())
    }

    @Test
    fun `respons 200 diparse menjadi rilis`() {
        val json = """
            {"tag_name":"v1.1.0","html_url":"https://example.test/tag",
             "assets":[{"name":"Keuangan-Kantor-v1.1.0.apk","browser_download_url":"https://example.test/a.apk"}]}
        """.trimIndent()
        val checker = UpdateChecker("token") { FakeConnection(200, json) }
        val info = checker.checkLatest()
        assertNotNull(info)
        assertEquals(10100, info!!.versionCode)
    }

    private fun assertEquals(expected: Int, actual: Int) {
        org.junit.Assert.assertEquals(expected, actual)
    }
}
