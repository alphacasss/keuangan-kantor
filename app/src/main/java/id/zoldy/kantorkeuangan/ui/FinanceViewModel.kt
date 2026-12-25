package id.zoldy.kantorkeuangan.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.zoldy.kantorkeuangan.data.AppDatabase
import id.zoldy.kantorkeuangan.data.FinanceRepository
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.util.ReceiptStore
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    fun observeById(id: Long): Flow<Transaction?> = repo.observeById(id)
}
