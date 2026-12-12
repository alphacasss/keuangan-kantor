package id.zoldy.kantorkeuangan.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptStoreTest {
    @Test fun `gambar besar diperkecil proporsional`() {
        assertEquals(1200 to 600, ReceiptStore.scaledSize(2400, 1200, 1200))
    }
    @Test fun `gambar kecil tidak dibesarkan`() {
        assertEquals(800 to 600, ReceiptStore.scaledSize(800, 600, 1200))
    }
    @Test fun `sisi pendek membatasi ukuran`() {
        assertEquals(30 to 120, ReceiptStore.scaledSize(100, 400, 120))
    }
    @Test fun `ukuran nol aman`() {
        assertEquals(0 to 0, ReceiptStore.scaledSize(0, 0, 120))
    }
    @Test fun `pending menang atas struk lama`() {
        assertEquals("pending_x.jpg", ReceiptStore.resolveFinalName("old.jpg", "pending_x.jpg", false))
    }
    @Test fun `hapus menang saat tidak ada pending`() {
        assertNull(ReceiptStore.resolveFinalName("old.jpg", null, true))
    }
    @Test fun `pending menang atas hapus`() {
        assertEquals("pending_x.jpg", ReceiptStore.resolveFinalName("old.jpg", "pending_x.jpg", true))
    }
    @Test fun `tanpa perubahan memakai struk lama`() {
        assertEquals("old.jpg", ReceiptStore.resolveFinalName("old.jpg", null, false))
    }
}
