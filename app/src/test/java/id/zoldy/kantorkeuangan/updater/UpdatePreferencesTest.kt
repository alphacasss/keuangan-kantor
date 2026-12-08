package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePreferencesTest {

    private class MapStore : UpdatePrefsStore {
        val data = mutableMapOf<String, Long>()
        override fun lastCheck(): Long = data["last"] ?: -1L
        override fun setLastCheck(value: Long) { data["last"] = value }
        override fun snoozeUntil(versionCode: Int): Long = data["snooze_$versionCode"] ?: 0L
        override fun setSnooze(versionCode: Int, value: Long) { data["snooze_$versionCode"] = value }
    }

    @Test
    fun `selalu cek pada kali pertama`() {
        val prefs = UpdatePreferences(MapStore())
        assertTrue(prefs.shouldCheck(0L))
        assertTrue(prefs.shouldCheck(6 * 60 * 60 * 1000 + 1))
    }

    @Test
    fun `cache enam jam`() {
        val prefs = UpdatePreferences(MapStore())
        prefs.saveChecked(0L)
        assertFalse(prefs.shouldCheck(5 * 60 * 60 * 1000))
        assertTrue(prefs.shouldCheck(7 * 60 * 60 * 1000))
    }

    @Test
    fun `snooze per versi selama 24 jam`() {
        val prefs = UpdatePreferences(MapStore())
        prefs.snooze(10100, 0L)
        assertTrue(prefs.isSnoozed(10100, 23 * 60 * 60 * 1000))
        assertFalse(prefs.isSnoozed(10100, 25 * 60 * 60 * 1000))
        assertFalse(prefs.isSnoozed(10200, 23 * 60 * 60 * 1000))
    }
}
