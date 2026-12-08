package id.zoldy.kantorkeuangan.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.zoldy.kantorkeuangan.BuildConfig
import id.zoldy.kantorkeuangan.updater.ApkInstaller
import id.zoldy.kantorkeuangan.updater.ReleaseInfo
import id.zoldy.kantorkeuangan.updater.UpdateChecker
import id.zoldy.kantorkeuangan.updater.UpdatePreferences
import id.zoldy.kantorkeuangan.updater.Version
import id.zoldy.kantorkeuangan.updater.SharedPreferencesUpdatePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = UpdatePreferences(SharedPreferencesUpdatePreferences(application))
    private val checker = UpdateChecker(BuildConfig.GITHUB_TOKEN)
    private val installer = ApkInstaller(application)

    private val _available = MutableStateFlow<ReleaseInfo?>(null)
    val available: StateFlow<ReleaseInfo?> = _available.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var checked = false

    fun checkIfNeeded(force: Boolean = false) {
        if (BuildConfig.GITHUB_TOKEN.isBlank()) {
            if (force) _message.value = "Update belum aktif: isi github.token di local.properties"
            return
        }
        if (!force && checked) return
        val now = System.currentTimeMillis()
        if (!force && !prefs.shouldCheck(now)) return
        checked = true

        viewModelScope.launch(Dispatchers.IO) {
            val info = try {
                checker.checkLatest()
            } catch (e: Exception) {
                Log.w("Update", "cek gagal", e)
                null
            }
            prefs.saveChecked(now)
            if (info != null &&
                Version.isNewer(info.versionCode, BuildConfig.VERSION_CODE) &&
                !prefs.isSnoozed(info.versionCode, now)
            ) {
                _available.value = info
            }
        }
    }

    fun snooze() {
        _available.value?.let {
            prefs.snooze(it.versionCode, System.currentTimeMillis())
            _available.value = null
        }
    }

    fun download() {
        val info = _available.value ?: return
        installer.download(info) { ok ->
            if (!ok) openInBrowser()
        }
    }

    fun openInBrowser() {
        val url = _available.value?.releaseUrl ?: return
        runCatching {
            getApplication<Application>().startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun clearMessage() {
        _message.value = null
    }
}
