package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {

    @Test
    fun `mengurai tag v1_1_0 menjadi 10100`() {
        assertEquals(10100, Version.parseVersionCode("v1.1.0"))
        assertEquals(10100, Version.parseVersionCode("1.1.0"))
    }

    @Test
    fun `mengurai versi besar`() {
        assertEquals(102030, Version.parseVersionCode("v10.20.30"))
    }

    @Test
    fun `tag tidak konvensional ditolak`() {
        assertEquals(-1, Version.parseVersionCode("v1.1"))
        assertEquals(-1, Version.parseVersionCode("release-1.1.0"))
        assertEquals(-1, Version.parseVersionCode(""))
    }

    @Test
    fun `membandingkan versi`() {
        assertTrue(Version.isNewer(10100, 10000))
        assertFalse(Version.isNewer(10100, 10100))
        assertFalse(Version.isNewer(10000, 10100))
        assertFalse(Version.isNewer(-1, 10100))
    }
}
