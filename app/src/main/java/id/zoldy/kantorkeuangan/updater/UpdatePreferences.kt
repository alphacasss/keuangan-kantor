package id.zoldy.kantorkeuangan.updater

import android.content.Context

interface UpdatePrefsStore {
    fun lastCheck(): Long
    fun setLastCheck(value: Long)
    fun snoozeUntil(versionCode: Int): Long
    fun setSnooze(versionCode: Int, value: Long)
}

class UpdatePreferences(private val store: UpdatePrefsStore) {

    fun shouldCheck(now: Long): Boolean {
        val last = store.lastCheck()
        return last < 0L || now - last >= CACHE_MS
    }

    fun saveChecked(now: Long) {
        store.setLastCheck(now)
    }

    fun isSnoozed(versionCode: Int, now: Long): Boolean = now < store.snoozeUntil(versionCode)

    fun snooze(versionCode: Int, now: Long) {
        store.setSnooze(versionCode, now + SNOOZE_MS)
    }

    companion object {
        const val CACHE_MS = 6L * 60 * 60 * 1000
        const val SNOOZE_MS = 24L * 60 * 60 * 1000
    }
}

class SharedPreferencesUpdatePreferences(context: Context) : UpdatePrefsStore {

    private val prefs = context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE)

    override fun lastCheck(): Long = prefs.getLong(KEY_LAST_CHECK, -1L)

    override fun setLastCheck(value: Long) {
        prefs.edit().putLong(KEY_LAST_CHECK, value).apply()
    }

    override fun snoozeUntil(versionCode: Int): Long = prefs.getLong(snoozeKey(versionCode), 0L)

    override fun setSnooze(versionCode: Int, value: Long) {
        prefs.edit().putLong(snoozeKey(versionCode), value).apply()
    }

    private companion object {
        const val KEY_LAST_CHECK = "last_check"

        fun snoozeKey(versionCode: Int): String = "snooze_$versionCode"
    }
}
