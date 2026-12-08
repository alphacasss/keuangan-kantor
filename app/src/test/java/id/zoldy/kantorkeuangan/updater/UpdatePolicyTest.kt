package id.zoldy.kantorkeuangan.updater

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {

    @Test
    fun `dialog update punya tiga aksi termasuk Nanti`() {
        assertEquals(
            listOf("Unduh & pasang", "Nanti", "Buka di GitHub"),
            UpdatePolicy.dialogActions()
        )
        assertFalse(UpdatePolicy.dismissSnoozes())
    }

    @Test
    fun `fallback browser dipakai saat izin install tidak ada`() {
        assertFalse(UpdatePolicy.canInstall(false))
        assertTrue(UpdatePolicy.shouldFallbackToBrowser(canRequestInstalls = false, intentDispatched = true))
        assertFalse(UpdatePolicy.shouldFallbackToBrowser(canRequestInstalls = true, intentDispatched = true))
    }

    @Test
    fun `download terpotong tidak dianggap selesai`() {
        assertTrue(UpdatePolicy.downloadComplete(expectedBytes = 1000, actualBytes = 1000))
        assertFalse(UpdatePolicy.downloadComplete(expectedBytes = 1000, actualBytes = 500))
        assertTrue(UpdatePolicy.downloadComplete(expectedBytes = -1, actualBytes = 10))
    }

    @Test
    fun `timeout unduh lebih dari nol`() {
        assertTrue(UpdatePolicy.CONNECT_TIMEOUT_MS > 0)
        assertTrue(UpdatePolicy.READ_TIMEOUT_MS > 0)
    }
}
