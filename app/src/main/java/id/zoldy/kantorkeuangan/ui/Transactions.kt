package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.util.bulan
import id.zoldy.kantorkeuangan.util.matchesQuery
import id.zoldy.kantorkeuangan.util.rupiahShort
import id.zoldy.kantorkeuangan.util.tanggal
import java.time.LocalDate

sealed interface TransactionListEntry {
    data class DateHeader(val date: LocalDate) : TransactionListEntry
    data class Item(val transaction: Transaction) : TransactionListEntry
}

private fun buildEntries(list: List<Transaction>): List<TransactionListEntry> {
    val entries = mutableListOf<TransactionListEntry>()
    list.groupBy { it.dateEpochDay }
        .toSortedMap(compareByDescending { it })
        .forEach { (day, items) ->
            entries += TransactionListEntry.DateHeader(LocalDate.ofEpochDay(day))
            items.forEach { entries += TransactionListEntry.Item(it) }
        }
    return entries
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    vm: FinanceViewModel,
    onAdd: () -> Unit,
    onOpen: (Transaction) -> Unit
) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.transactions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }

    val filtered = remember(txs, query, filter, categories) {
        txs.filter { tx ->
            val typeOk = when (filter) {
                1 -> tx.type > 0
                2 -> tx.type < 0
                else -> true
            }
            val label = categoryByKey(tx.category, categories).label
            typeOk && matchesQuery(tx, query, label)
        }
    }

    val entries = remember(filtered) { buildEntries(filtered) }
    val incomeCount = remember(txs) { txs.count { it.type > 0 } }
    val expenseCount = remember(txs) { txs.count { it.type < 0 } }

    Scaffold(
        floatingActionButton = {
            androidx.compose.material3.FloatingActionButton(
                onClick = onAdd,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah transaksi")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "Transaksi",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = "${txs.size} transaksi · ${bulan(month)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            MonthSelector(month = month, onShift = vm::shiftMonth)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                placeholder = { Text("Cari kategori, catatan, atau nominal") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Bersihkan")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == 0,
                    onClick = { filter = 0 },
                    label = { Text("Semua (${txs.size})") }
                )
                FilterChip(
                    selected = filter == 1,
                    onClick = { filter = 1 },
                    label = { Text("Masuk ($incomeCount)") }
                )
                FilterChip(
                    selected = filter == 2,
                    onClick = { filter = 2 },
                    label = { Text("Keluar ($expenseCount)") }
                )
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    title = if (txs.isEmpty()) "Belum ada transaksi" else "Tidak cocok dengan filter",
                    subtitle = if (txs.isEmpty()) {
                        "Ketuk tombol plus untuk mulai mencatat pemasukan atau pengeluaran."
                    } else {
                        "Coba kata kunci atau filter yang lain."
                    },
                    buttonText = if (txs.isEmpty()) "Tambah transaksi" else null,
                    onAdd = if (txs.isEmpty()) onAdd else null
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(items = entries, key = { entry ->
                        when (entry) {
                            is TransactionListEntry.DateHeader -> "h_${entry.date.toEpochDay()}"
                            is TransactionListEntry.Item -> "t_${entry.transaction.id}"
                        }
                    }) { entry ->
                        when (entry) {
                            is TransactionListEntry.DateHeader -> DateHeader(entry.date)
                            is TransactionListEntry.Item -> TransactionRow(
                                tx = entry.transaction,
                                category = categoryByKey(entry.transaction.category, categories),
                                onClick = { onOpen(entry.transaction) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DateHeader(date: LocalDate) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tanggal(date),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = date.dayOfWeek.name.take(3),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun TransactionRow(tx: Transaction, category: id.zoldy.kantorkeuangan.model.Category, onClick: () -> Unit) {
    val money = financeColors()
    val isIncome = tx.type > 0
    val contentColor = if (isIncome) money.income else money.expense

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(Color(category.colorArgb).copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = category.emoji, fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (tx.receiptFile != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(text = "🧾", fontSize = 12.sp)
                    }
                }
                Text(
                    text = if (tx.note.isNotBlank()) tx.note else "Tanpa catatan",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isIncome) "+" else "-",
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = rupiahShort(tx.amount),
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
