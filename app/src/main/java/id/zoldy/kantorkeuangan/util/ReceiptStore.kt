package id.zoldy.kantorkeuangan.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.roundToInt

/** Satu-satunya tempat I/O file struk. Semua foto disimpan di filesDir/receipts/. */
class ReceiptStore(appContext: Context) {

    private val context = appContext.applicationContext
    private val receiptsDir: File = File(context.filesDir, RECEIPTS_DIR).apply {
        if (!exists()) mkdirs()
    }

    /** File pending untuk hasil kamera; belum menjadi struk transaksi sampai di-promote. */
    fun createPendingFile(): File = File(receiptsDir, "pending_${UUID.randomUUID()}.jpg")

    /** Salin foto dari galeri ke file pending yang sudah dinormalisasi. */
    fun saveFromUri(uri: Uri): String? {
        val pending = createPendingFile()
        val bytes = try {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (e: Exception) {
            null
        }
        if (bytes == null || bytes.isEmpty()) return discard(pending)

        val bitmap = decodeSampled(bytes) ?: return discard(pending)
        val orientation = try {
            ExifInterface(ByteArrayInputStream(bytes))
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val normalized = normalize(bitmap, orientation) ?: return discard(pending)
        val saved = try {
            FileOutputStream(pending).use {
                normalized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
            }
        } catch (e: Exception) {
            false
        } finally {
            normalized.recycle()
        }
        return if (saved) pending.name else discard(pending)
    }

    /** Normalisasi foto hasil kamera di tempat; gagal → file dihapus. */
    fun normalizeInPlace(file: File): Boolean {
        if (!file.isFile) return false
        val bitmap = decodeSampled(file)
        if (bitmap == null) {
            file.delete()
            return false
        }
        val orientation = try {
            ExifInterface(file.path)
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val normalized = normalize(bitmap, orientation)
        if (normalized == null) {
            file.delete()
            return false
        }
        val saved = try {
            FileOutputStream(file).use {
                normalized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
            }
        } catch (e: Exception) {
            false
        } finally {
            normalized.recycle()
        }
        if (!saved) file.delete()
        return saved
    }

    /** Ubah pending_<uuid>.jpg menjadi receipt_<uuid>.jpg. */
    fun promotePending(pendingName: String): String? {
        if (!pendingName.startsWith("pending_") || !pendingName.endsWith(".jpg")) return null
        if (pendingName.contains('/') || pendingName.contains('\\')) return null
        val uuid = pendingName.removePrefix("pending_").removeSuffix(".jpg")
        if (uuid.isBlank()) return null
        val source = File(receiptsDir, pendingName)
        if (!source.isFile) return null
        val finalName = "receipt_$uuid.jpg"
        val target = File(receiptsDir, finalName)
        if (target.exists() && !target.delete()) return null
        return if (source.renameTo(target)) finalName else null
    }

    fun delete(name: String?) {
        fileFor(name)?.delete()
    }

    fun get(name: String): File? = fileFor(name)

    fun allFiles(): List<File> = receiptsDir.listFiles()?.filter { it.isFile } ?: emptyList()

    fun clearAll() {
        allFiles().forEach { it.delete() }
    }

    fun writeBytes(name: String, bytes: ByteArray): Boolean {
        if (!isSafeName(name)) return false
        return try {
            File(receiptsDir, name).writeBytes(bytes)
            true
        } catch (e: Exception) {
            false
        }
    }

    /** Folder sementara di luar receipts/ untuk menampung hasil ekstrak backup. */
    fun createStagingDir(): File? {
        val parent = receiptsDir.parentFile ?: return null
        val dir = File(parent, "receipts_staging_${UUID.randomUUID()}")
        if (dir.mkdirs()) return dir
        dir.deleteRecursively()
        return null
    }

    /** Tukar isi receipts/ dengan folder staging; folder lama dipulihkan bila rename gagal. */
    fun swapFromStaging(stagingDir: File): Boolean {
        if (!stagingDir.isDirectory) return false
        val parent = receiptsDir.parentFile ?: return false
        val backupDir = File(parent, "receipts_old_${UUID.randomUUID()}")
        val hadCurrent = receiptsDir.exists()
        if (hadCurrent && !receiptsDir.renameTo(backupDir)) return false
        if (!stagingDir.renameTo(receiptsDir)) {
            if (hadCurrent) backupDir.renameTo(receiptsDir) else receiptsDir.mkdirs()
            return false
        }
        if (hadCurrent) backupDir.deleteRecursively()
        return true
    }

    private fun isSafeName(name: String): Boolean =
        name.isNotBlank() &&
            name != "." &&
            name != ".." &&
            !name.contains('/') &&
            !name.contains('\\') &&
            !name.contains('\u0000')

    private fun fileFor(name: String?): File? {
        if (name == null || !isSafeName(name)) return null
        val file = File(receiptsDir, name)
        return if (file.isFile) file else null
    }

    private fun discard(file: File): String? {
        file.delete()
        return null
    }

    private fun decodeSampled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun decodeSampled(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)
        }
        return BitmapFactory.decodeFile(file.path, options)
    }

    /** Perbaiki orientasi EXIF lalu perkecil ke batas MAX_DIMENSION. */
    private fun normalize(bitmap: Bitmap, orientation: Int): Bitmap? {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
        }
        val oriented = try {
            if (matrix.isIdentity) bitmap
            else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            null
        }
        if (oriented == null) {
            bitmap.recycle()
            return null
        }
        if (oriented !== bitmap) bitmap.recycle()

        val (w, h) = scaledSize(oriented.width, oriented.height, MAX_DIMENSION)
        if (w <= 0 || h <= 0) {
            oriented.recycle()
            return null
        }
        return try {
            if (w == oriented.width && h == oriented.height) oriented
            else Bitmap.createScaledBitmap(oriented, w, h, true).also { oriented.recycle() }
        } catch (e: Exception) {
            oriented.recycle()
            null
        }
    }

    companion object {
        private const val RECEIPTS_DIR = "receipts"
        private const val MAX_DIMENSION = 1200
        private const val JPEG_QUALITY = 80

        /** Sisi terpanjang dibatasi maxDimension; gambar kecil tidak dibesarkan. */
        fun scaledSize(srcW: Int, srcH: Int, maxDimension: Int): Pair<Int, Int> {
            if (srcW <= 0 || srcH <= 0 || maxDimension <= 0) return 0 to 0
            val longest = maxOf(srcW, srcH)
            if (longest <= maxDimension) return srcW to srcH
            val scale = maxDimension.toDouble() / longest
            return (srcW * scale).roundToInt().coerceAtLeast(1) to
                (srcH * scale).roundToInt().coerceAtLeast(1)
        }

        /** Pending yang baru dipilih menang; hapus hanya berlaku bila tidak ada pending. */
        fun resolveFinalName(current: String?, pendingName: String?, removed: Boolean): String? =
            pendingName ?: if (removed) null else current

        /** Thumbnail JPEG untuk disematkan ke Excel. */
        fun thumbnailBytes(file: File, maxDimension: Int = 120): ByteArray? {
            if (!file.isFile || maxDimension <= 0) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            val (w, h) = scaledSize(bounds.outWidth, bounds.outHeight, maxDimension)
            if (w <= 0 || h <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxOf(w, h))
            }
            val decoded = BitmapFactory.decodeFile(file.path, options) ?: return null
            val thumb = try {
                if (decoded.width == w && decoded.height == h) decoded
                else Bitmap.createScaledBitmap(decoded, w, h, true)
            } catch (e: Exception) {
                decoded.recycle()
                return null
            }
            return try {
                ByteArrayOutputStream().use { out ->
                    if (thumb.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                        out.toByteArray()
                    } else {
                        null
                    }
                }
            } catch (e: Exception) {
                null
            } finally {
                if (thumb !== decoded) thumb.recycle()
                decoded.recycle()
            }
        }

        /** Power of two terbesar yang tidak mengecilkan gambar di bawah maxDimension. */
        private fun sampleSize(srcW: Int, srcH: Int, maxDimension: Int): Int {
            if (maxDimension <= 0) return 1
            var sample = 1
            while (srcW / (sample * 2) >= maxDimension && srcH / (sample * 2) >= maxDimension) {
                sample *= 2
            }
            return sample
        }
    }
}
