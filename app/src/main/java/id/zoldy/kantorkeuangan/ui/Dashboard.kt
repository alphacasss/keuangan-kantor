package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import id.zoldy.kantorkeuangan.BuildConfig
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.Category
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.util.bulan
import id.zoldy.kantorkeuangan.util.rupiah
import id.zoldy.kantorkeuangan.util.rupiahShort
import id.zoldy.kantorkeuangan.util.tanggalSingkat
import id.zoldy.kantorkeuangan.util.waktu
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    vm: FinanceViewModel,
    onAdd: () -> Unit,
    onOpen: (Transaction) -> Unit,
    updateVm: UpdateViewModel
) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txs by vm.transactions.collectAsStateWithLifecycle()
    val summary = remember(txs) { summarize(txs) }
    val money = financeColors()

    var lastUpdated by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(txs) { lastUpdated = System.currentTimeMillis() }

    val chartDays = remember(txs, month) {
        val end = minOf(LocalDate.now(), month.atEndOfMonth())
        (6 downTo 0).map { end.minusDays(it.toLong()) }.map { day ->
            val dayItems = txs.filter { it.dateEpochDay == day.toEpochDay() }
            DayPoint(
                date = day,
                income = dayItems.filter { it.type > 0 }.sumOf { it.amount },
                expense = dayItems.filter { it.type < 0 }.sumOf { it.amount }
            )
        }
    }

    val categoryRows = remember(txs) {
        txs.groupBy { it.category to it.type }
            .map { (key, items) ->
                CategoryRow(
                    category = categoryByKey(key.first),
                    type = key.second,
                    total = items.sumOf { it.amount },
                    count = items.size
                )
            }
            .sortedByDescending { it.total }
    }

    val recent = remember(txs) { txs.take(5) }
    val maxCategory = remember(categoryRows) { categoryRows.maxOfOrNull { it.total } ?: 1L }
    val updatedText = remember(lastUpdated) { waktu(lastUpdated) }

    val updateInfo by updateVm.available.collectAsStateWithLifecycle()
    val updateMessage by updateVm.message.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { updateVm.checkIfNeeded() }
    val context = LocalContext.current
    LaunchedEffect(updateMessage) {
        val msg = updateMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        updateVm.clearMessage()
    }

    val updateAvailable = updateInfo
    if (updateAvailable != null) {
        UpdateDialog(
            info = updateAvailable,
            onDownload = { updateVm.download() },
            onSnooze = { updateVm.snooze() },
            onOpenBrowser = { updateVm.openInBrowser() },
            onDismiss = { updateVm.dismiss() }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 96.dp)
        ) {
            Text(
                text = "Keuangan Kantor",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Catat pemasukan dan pengeluaran kantor dalam sekali tap",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            MonthSelector(month = month, onShift = vm::shiftMonth)

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Versi ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { updateVm.checkIfNeeded(force = true) }) {
                    Text("Cek update", style = MaterialTheme.typography.labelMedium)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                AutoUpdatePill()
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Diperbarui $updatedText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            BalanceCard(summary = summary)

            SectionTitle(
                title = "Grafik 7 hari",
                subtitle = "Pemasukan vs pengeluaran"
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(14.dp)) {
                    MiniBarChart(days = chartDays)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(money.income, CircleShape)
                        )
                        Text("  Pemasukan", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(16.dp))
                        Box(
                            Modifier
                                .size(10.dp)
                                .background(money.expense, CircleShape)
                        )
                        Text("  Pengeluaran", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            SectionTitle(
                title = "Ringkasan kategori",
                subtitle = if (txs.isEmpty()) "Belum ada data" else "${txs.size} transaksi"
            )
            if (categoryRows.isEmpty()) {
                Text(
                    text = "Transaksi bulan ini akan muncul di sini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                categoryRows.take(5).forEach { row ->
                    CategoryRowCard(row = row, maxTotal = maxCategory)
                }
                if (categoryRows.size > 5) {
                    Text(
                        text = "Dan ${categoryRows.size - 5} kategori lainnya — lihat tab Transaksi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            SectionTitle(
                title = "Transaksi terakhir",
                subtitle = "${txs.size} di ${bulan(month)}"
            )
            if (recent.isEmpty()) {
                EmptyState(
                    title = "Belum ada transaksi",
                    subtitle = "Ketuk tombol plus untuk mencatat pemasukan atau pengeluaran pertama.",
                    buttonText = "Tambah transaksi",
                    onAdd = onAdd
                )
            } else {
                recent.forEach { tx ->
                    TransactionRow(tx = tx, onClick = { onOpen(tx) })
                }
                if (txs.size > recent.size) {
                    Text(
                        text = "Buka tab Transaksi untuk daftar lengkap.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
    }
}

data class CategoryRow(
    val category: Category,
    val type: Int,
    val total: Long,
    val count: Int
)

@Composable
fun CategoryRowCard(row: CategoryRow, maxTotal: Long) {
    val maxSafe = maxOf(maxTotal, 1L)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(row.category.colorArgb).copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = row.category.emoji, fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.category.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${row.count} transaksi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (row.total.toFloat() / maxSafe).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = Color(row.category.colorArgb),
                    trackColor = Color(row.category.colorArgb).copy(alpha = 0.12f)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = rupiah(row.total),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.widthIn(min = 84.dp),
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
fun BalanceCard(summary: Summary) {
    val money = financeColors()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = id.zoldy.kantorkeuangan.ui.theme.Teal700),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = "SALDO BERSIH",
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFCCFBF1),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = rupiah(summary.balance),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoPill(
                    label = "Pemasukan",
                    value = rupiahShort(summary.income),
                    modifier = Modifier.weight(1f)
                )
                InfoPill(
                    label = "Pengeluaran",
                    value = rupiahShort(summary.expense),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
            Spacer(Modifier.height(8.dp))
            DetailLine("Total masuk", rupiah(summary.income))
            DetailLine("Total keluar", rupiah(summary.expense))
            DetailLine(
                label = "Catatan",
                value = if (summary.balance >= 0) "Surplus" else "Defisit",
                valueColor = if (summary.balance >= 0) Color(0xFFBbf7d0) else Color(0xFFFca5a5)
            )
        }
    }
}

@Composable
private fun InfoPill(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String, valueColor: Color = Color.White) {
    Row(Modifier.padding(vertical = 2.dp)) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
        Spacer(Modifier.weight(1f))
        Text(text = value, style = MaterialTheme.typography.bodySmall, color = valueColor)
    }
}

@Composable
fun EmptyState(
    title: String,
    subtitle: String,
    buttonText: String? = null,
    onAdd: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "🗒️", fontSize = 34.sp)
        Spacer(Modifier.height(8.dp))
        Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (buttonText != null && onAdd != null) {
            Spacer(Modifier.height(12.dp))
            Button(onClick = onAdd) {
                Text(buttonText)
            }
        }
    }
}

@Composable
fun MiniBarChart(days: List<DayPoint>, modifier: Modifier = Modifier) {
    val money = financeColors()
    val maxValue = remember(days) {
        (days.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L).coerceAtLeast(1L)
    }
    Column(modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val slot = size.width / days.size.coerceAtLeast(1)
            val barWidth = slot * 0.20f
            days.forEachIndexed { index, day ->
                val center = slot * index + slot / 2f
                val incomeHeight = if (maxValue > 0) {
                    size.height * 0.78f * (day.income.toFloat() / maxValue)
                } else {
                    0f
                }
                val expenseHeight = if (maxValue > 0) {
                    size.height * 0.78f * (day.expense.toFloat() / maxValue)
                } else {
                    0f
                }
                val left = center - barWidth - slot * 0.04f
                val right = center + slot * 0.04f
                drawRoundRect(
                    color = money.income,
                    topLeft = Offset(left, size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(3f, 3f)
                )
                drawRoundRect(
                    color = money.expense,
                    topLeft = Offset(right, size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth()) {
            days.forEachIndexed { index, day ->
                val label = if (index == days.lastIndex) {
                    "Kini"
                } else {
                    day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale("id", "ID")).take(3)
                }
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

