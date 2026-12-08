package id.zoldy.kantorkeuangan.updater

/** Aturan perilaku dialog dan unduhan pembaruan yang bisa diuji tanpa Android. */
object UpdatePolicy {

    const val CONNECT_TIMEOUT_MS = 15_000
    const val READ_TIMEOUT_MS = 30_000

    const val DOWNLOAD = "Unduh & pasang"
    const val SNOOZE = "Nanti"
    const val OPEN_BROWSER = "Buka di GitHub"

    fun dialogActions(): List<String> = listOf(DOWNLOAD, SNOOZE, OPEN_BROWSER)

    /** Menutup dialog bukan berarti menunda update. */
    fun dismissSnoozes(): Boolean = false

    /** API 26+: install dari sumber unknown harus diizinkan pengguna. */
    fun canInstall(canRequestInstalls: Boolean): Boolean = canRequestInstalls

    fun shouldFallbackToBrowser(canRequestInstalls: Boolean, intentDispatched: Boolean): Boolean =
        !canRequestInstalls || !intentDispatched

    /** `expectedBytes <= 0` berarti server tidak mengirim Content-Length. */
    fun downloadComplete(expectedBytes: Long, actualBytes: Long): Boolean =
        expectedBytes <= 0 || actualBytes >= expectedBytes
}
