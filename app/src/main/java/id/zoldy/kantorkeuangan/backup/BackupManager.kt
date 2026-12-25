package id.zoldy.kantorkeuangan.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import id.zoldy.kantorkeuangan.data.AppDatabase
import id.zoldy.kantorkeuangan.recurring.initialLastRunMonth
import id.zoldy.kantorkeuangan.util.ReceiptStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
                    zip.write(file.readBytes())
                    zip.closeEntry()
                }
            }
            true
        }.getOrDefault(false)
    }

    suspend fun importFrom(uri: Uri): RestoreResult? = withContext(Dispatchers.IO) {
        runCatching {
            val entries = mutableMapOf<String, ByteArray>()
            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                        entry = zip.nextEntry
                    }
                }
            } ?: error("stream")
            val json = entries["backup.json"]?.toString(Charsets.UTF_8) ?: return@runCatching null
            val data = BackupCodec.decode(json) ?: return@runCatching null
            val receiptEntries = entries.filterKeys { it.startsWith("receipts/") }
                .mapKeys { it.key.removePrefix("receipts/") }
                .filterKeys { it.isNotBlank() && !it.contains('/') && !it.contains('\\') }
            var missing = 0
            val restoredTx = data.transactions.map { tx ->
                val name = tx.receiptFile
                if (name != null && !receiptEntries.containsKey(name)) {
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
            receiptStore.clearAll()
            receiptEntries.forEach { (name, bytes) -> receiptStore.writeBytes(name, bytes) }
            RestoreResult(restoredTx.size, missing)
        }.getOrNull()
    }
}
