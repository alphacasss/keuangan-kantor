package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ReleaseParserTest {

    private val sample = """
        {
          "tag_name": "v1.1.0",
          "html_url": "https://github.com/alphacasss/keuangan-kantor/releases/tag/v1.1.0",
          "body": "Ikon baru dan splash.",
          "assets": [
            {"name": "notes.txt", "url": "https://api.github.com/assets/1", "browser_download_url": "https://example.test/notes.txt"},
            {"name": "Keuangan-Kantor-v1.1.0.apk", "url": "https://api.github.com/assets/2", "browser_download_url": "https://example.test/Keuangan-Kantor-v1.1.0.apk"}
          ]
        }
    """.trimIndent()

    @Test
    fun `mengurai informasi rilis dan memilih aset apk`() {
        val info = ReleaseParser.parse(sample) ?: return
        assertEquals("v1.1.0", info.tagName)
        assertEquals(10100, info.versionCode)
        assertEquals("https://api.github.com/assets/2", info.apkUrl)
        assertEquals("https://github.com/alphacasss/keuangan-kantor/releases/tag/v1.1.0", info.releaseUrl)
        assertEquals("Ikon baru dan splash.", info.notes)
    }

    @Test
    fun `fallback ke browser_download_url saat url api tidak ada`() {
        val json = """{"tag_name":"v1.1.0","assets":[{"name":"Keuangan-Kantor-v1.1.0.apk","browser_download_url":"https://example.test/a.apk"}]}"""
        val info = ReleaseParser.parse(json)
        assertNotNull(info)
        assertEquals("https://example.test/a.apk", info!!.apkUrl)
    }

    @Test
    fun `tanpa aset apk menghasilkan null`() {
        val json = """{"tag_name":"v1.1.0","assets":[{"name":"notes.txt","browser_download_url":"https://example.test/n"}]}"""
        assertNull(ReleaseParser.parse(json))
    }

    @Test
    fun `tag tidak valid menghasilkan null`() {
        val json = """{"tag_name":"v1.1","assets":[{"name":"Keuangan-Kantor-v1.1.apk","browser_download_url":"https://example.test/a.apk"}]}"""
        assertNull(ReleaseParser.parse(json))
    }

    @Test
    fun `json rusak menghasilkan null`() {
        assertNull(ReleaseParser.parse("{bukan json"))
    }
}
