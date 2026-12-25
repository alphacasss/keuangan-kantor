package id.zoldy.kantorkeuangan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.zoldy.kantorkeuangan.data.AppDatabase
import id.zoldy.kantorkeuangan.data.Budget
import id.zoldy.kantorkeuangan.data.CustomCategory
import id.zoldy.kantorkeuangan.data.FinanceRepository
import id.zoldy.kantorkeuangan.data.RecurringTransaction
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.Category
import id.zoldy.kantorkeuangan.model.mergeCategories
import id.zoldy.kantorkeuangan.recurring.dueMonths
import id.zoldy.kantorkeuangan.recurring.initialLastRunMonth
import id.zoldy.kantorkeuangan.util.ReceiptStore
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class FinanceViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.get(application)
    private val repo = FinanceRepository(db.financeDao(), db)
    private val receiptStore = ReceiptStore(application.applicationContext)

    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    val transactions: StateFlow<List<Transaction>> = _month
        .flatMapLatest { repo.observeMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val allTransactions: StateFlow<List<Transaction>> = repo.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<Category>> = repo.observeCustomCategories()
        .map { mergeCategories(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), mergeCategories(emptyList()))

    val budgets: StateFlow<List<Budget>> = repo.observeBudgets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurring: StateFlow<List<RecurringTransaction>> = repo.observeRecurring()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _pendingUndo = MutableStateFlow<Transaction?>(null)
    val pendingUndo: StateFlow<Transaction?> = _pendingUndo.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    private val recurringMutex = Mutex()

    @Volatile
    private var restoring = false

    fun clearNotice() {
        _notice.value = null
    }

    fun setMonth(yearMonth: YearMonth) {
        _month.value = yearMonth
    }

    fun shiftMonth(delta: Int) {
        _month.value = _month.value.plusMonths(delta.toLong())
    }

    fun add(transaction: Transaction): Deferred<Unit> = viewModelScope.async {
        repo.add(transaction)
    }

    fun update(transaction: Transaction): Deferred<Unit> = viewModelScope.async {
        repo.update(transaction)
    }

    fun delete(transaction: Transaction): Job = viewModelScope.launch {
        repo.delete(transaction)
        receiptStore.delete(transaction.receiptFile)
    }

    fun deleteWithUndo(transaction: Transaction) {
        viewModelScope.launch {
            commitPendingDelete()
            repo.delete(transaction)
            _pendingUndo.value = transaction
        }
    }

    fun undoDelete() {
        if (restoring) return
        val tx = _pendingUndo.value ?: return
        _pendingUndo.value = null
        viewModelScope.launch { repo.addWithId(tx) }
    }

    fun commitDelete() {
        viewModelScope.launch { commitPendingDelete() }
    }

    fun clearPendingUndo() {
        _pendingUndo.value = null
    }

    /** Dipanggil sebelum restore; batalkan undo tertunda dan hapus struk transaksi yang sudah terhapus. */
    fun beginRestore() {
        restoring = true
        val pending = _pendingUndo.value
        clearPendingUndo()
        receiptStore.delete(pending?.receiptFile)
    }

    fun endRestore() {
        restoring = false
    }

    private suspend fun commitPendingDelete() {
        val tx = _pendingUndo.value ?: return
        _pendingUndo.value = null
        receiptStore.delete(tx.receiptFile)
    }

    fun observeById(id: Long): Flow<Transaction?> = repo.observeById(id)

    // ------------------------------------------------------------- Recurring

    fun runDueRecurring() {
        viewModelScope.launch {
            val created = recurringMutex.withLock {
                withContext(Dispatchers.IO) {
                    val today = LocalDate.now()
                    var count = 0
                    repo.activeRecurring().forEach { template ->
                        val last = template.lastRunMonth?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                        val months = dueMonths(template.dayOfMonth, last, today)
                        if (months.isNotEmpty()) count += repo.applyRecurring(template, months)
                    }
                    count
                }
            }
            if (created > 0) _notice.value = "$created transaksi berulang dicatat"
        }
    }

    fun addRecurring(template: RecurringTransaction) {
        viewModelScope.launch { repo.addRecurring(template) }
    }

    fun updateRecurring(template: RecurringTransaction) {
        viewModelScope.launch { repo.updateRecurring(template) }
    }

    fun deleteRecurring(template: RecurringTransaction) {
        viewModelScope.launch { repo.deleteRecurring(template) }
    }

    fun setRecurringActive(template: RecurringTransaction, active: Boolean) {
        val updated = if (active && !template.active) {
            template.copy(
                active = true,
                lastRunMonth = initialLastRunMonth(template.dayOfMonth, LocalDate.now()).toString()
            )
        } else {
            template.copy(active = active)
        }
        viewModelScope.launch { repo.updateRecurring(updated) }
    }

    // ------------------------------------------------------------- Budgets

    fun saveBudget(budget: Budget) {
        viewModelScope.launch { repo.saveBudget(budget) }
    }

    fun deleteBudget(category: String) {
        viewModelScope.launch { repo.deleteBudget(category) }
    }

    // ---------------------------------------------------- Custom categories

    fun addCustomCategory(category: CustomCategory) {
        viewModelScope.launch { repo.addCustomCategory(category) }
    }

    fun updateCustomCategory(category: CustomCategory) {
        viewModelScope.launch { repo.updateCustomCategory(category) }
    }

    fun deleteCustomCategory(category: CustomCategory) {
        viewModelScope.launch {
            repo.deleteBudget(category.categoryKey)
            repo.deleteCustomCategory(category)
        }
    }

    suspend fun countTransactionsForCategory(key: String): Int = repo.countTransactionsForCategory(key)

    suspend fun countRecurringForCategory(key: String): Int = repo.countRecurringForCategory(key)
}
