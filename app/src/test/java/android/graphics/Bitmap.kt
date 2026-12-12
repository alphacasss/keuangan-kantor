package android.graphics

import java.awt.image.BufferedImage
import java.io.OutputStream
import javax.imageio.ImageIO

/**
 * Minimal JVM stand-in for the Android Bitmap API used by ReceiptStore.thumbnailBytes.
 * Only present on the unit-test classpath so image-export tests can exercise the
 * real thumbnail code path without Robolectric.
 */
class Bitmap internal constructor(private val image: BufferedImage) {

    val width: Int get() = image.width
    val height: Int get() = image.height

    fun compress(format: CompressFormat, quality: Int, out: OutputStream): Boolean = try {
        ImageIO.write(image, format.name.lowercase(), out)
    } catch (e: Exception) {
        false
    }

    fun recycle() {
        // No-op on the JVM; the BufferedImage is garbage collected.
    }

    enum class CompressFormat { JPEG, PNG, WEBP }

    companion object {
        @JvmStatic
        fun createScaledBitmap(src: Bitmap, dstWidth: Int, dstHeight: Int, filter: Boolean): Bitmap {
            val scaled = BufferedImage(dstWidth, dstHeight, BufferedImage.TYPE_INT_RGB)
            val g = scaled.createGraphics()
            try {
                g.drawImage(src.image, 0, 0, dstWidth, dstHeight, null)
            } finally {
                g.dispose()
            }
            return Bitmap(scaled)
        }
    }
}
