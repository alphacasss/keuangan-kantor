package id.zoldy.kantorkeuangan.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import id.zoldy.kantorkeuangan.data.AppDatabase
import id.zoldy.kantorkeuangan.recurring.initialLastRunMonth
import id.zoldy.kantorkeuangan.util.ReceiptStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val receiptStore: ReceiptStore
) {
    data class RestoreResult(val transactions: Int, val missingReceipts: Int)

    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dao = db.financeDao()
            val data = BackupData(
                exportedAt = System.currentTimeMillis(),
                transactions = dao.getAllTransactionsOnce(),
                budgets = dao.getAllBudgetsOnce(),
                recurring = dao.getAllRecurringOnce(),
                customCategories = dao.getAllCustomCategoriesOnce()
            )
            val out = context.contentResolver.openOutputStream(uri) ?: error("stream")
            ZipOutputStream(out).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(BackupCodec.encode(data).toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                data.transactions.mapNotNull { it.receiptFile }.distinct().forEach { name ->
                    val file = receiptStore.get(name) ?: return@forEach
                    zip.putNextEntry(ZipEntry("receipts/$name"))
                    file.inputStream().use { input -> input.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importFrom(uri: Uri): RestoreResult? = withContext(Dispatchers.IO) {
        var staging: File? = null
        var swapped = false
        try {
            val stage = receiptStore.createStagingDir() ?: return@withContext null
            staging = stage
            var json: String? = null
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            val name = entry.name
                            when {
                                name == "backup.json" -> {
                                    json = zip.readBytes().toString(Charsets.UTF_8)
                                }
                                name.startsWith("receipts/") -> {
                                    val receiptName = name.removePrefix("receipts/")
                                    if (BackupCodec.isSafeReceiptName(receiptName)) {
                                        val target = File(stage, receiptName)
                                        FileOutputStream(target).use { out -> zip.copyTo(out) }
                                    }
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: return@withContext null
            val data = json?.let { BackupCodec.decode(it) } ?: return@withContext null
            var missing = 0
            val restoredTx = data.transactions.map { tx ->
                val name = tx.receiptFile
                val staged = name
                    ?.takeIf { BackupCodec.isSafeReceiptName(it) }
                    ?.let { File(stage, it) }
                    ?.takeIf { it.isFile && it.length() > 0L }
                if (name != null && staged == null) {
                    missing++
                    tx.copy(receiptFile = null)
                } else tx
            }
            val today = LocalDate.now()
            val restoredRecurring = data.recurring.map {
                it.copy(lastRunMonth = initialLastRunMonth(it.dayOfMonth, today).toString())
            }
            val dao = db.financeDao()
            db.withTransaction {
                dao.deleteAllTransactions()
                dao.deleteAllBudgets()
                dao.deleteAllRecurring()
                dao.deleteAllCustomCategories()
                dao.insertAllTransactions(restoredTx)
                dao.insertAllBudgets(data.budgets)
                dao.insertAllRecurring(restoredRecurring)
                dao.insertAllCustomCategories(data.customCategories)
            }
            if (!receiptStore.swapFromStaging(stage)) return@withContext null
            swapped = true
            RestoreResult(restoredTx.size, missing)
        } catch (e: Exception) {
            null
        } finally {
            if (!swapped) staging?.deleteRecursively()
        }
    }
}
