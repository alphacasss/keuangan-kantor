package android.graphics

import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** JVM stand-in for BitmapFactory; decodes files with ImageIO for unit tests. */
object BitmapFactory {

    class Options {
        @JvmField var inJustDecodeBounds: Boolean = false
        @JvmField var inSampleSize: Int = 1
        @JvmField var outWidth: Int = 0
        @JvmField var outHeight: Int = 0
    }

    @JvmStatic
    fun decodeFile(pathName: String, opts: Options): Bitmap? {
        val file = File(pathName)
        if (!file.isFile) return null
        val image = try {
            ImageIO.read(file)
        } catch (e: Exception) {
            return null
        } ?: return null

        opts.outWidth = image.width
        opts.outHeight = image.height
        if (opts.inJustDecodeBounds) return null

        val sample = opts.inSampleSize.coerceAtLeast(1)
        val width = (image.width / sample).coerceAtLeast(1)
        val height = (image.height / sample).coerceAtLeast(1)
        val decoded = if (width == image.width && height == image.height) {
            image
        } else {
            BufferedImage(width, height, BufferedImage.TYPE_INT_RGB).apply {
                val g = createGraphics()
                try {
                    g.drawImage(image, 0, 0, width, height, null)
                } finally {
                    g.dispose()
                }
            }
        }
        return Bitmap(decoded)
    }
}
