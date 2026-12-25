package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.report.MonthPoint
import id.zoldy.kantorkeuangan.report.yearMonths
import id.zoldy.kantorkeuangan.report.yearSummary
import id.zoldy.kantorkeuangan.util.rupiah
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private fun namaBulanPendek(point: MonthPoint): String =
    point.month.month.getDisplayName(TextStyle.SHORT, Locale("id", "ID")).take(3)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(vm: FinanceViewModel, onBack: () -> Unit) {
    val all by vm.allTransactions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val money = financeColors()

    var year by rememberSaveable { mutableIntStateOf(LocalDate.now().year) }

    val summary = remember(all, year) { yearSummary(all, year) }
    val months = remember(all, year) { yearMonths(all, year) }
    val categoryRows = remember(all, year, categories) {
        all.filter { LocalDate.ofEpochDay(it.dateEpochDay).year == year }
            .groupBy { it.category to it.type }
            .map { (key, items) ->
                CategoryRow(
                    category = categoryByKey(key.first, categories),
                    type = key.second,
                    total = items.sumOf { it.amount },
                    count = items.size
                )
            }
            .sortedByDescending { it.total }
    }
    val maxCategory = remember(categoryRows) { categoryRows.maxOfOrNull { it.total } ?: 1L }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Laporan Tahunan") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { year -= 1 }) {
                    Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Tahun sebelumnya")
                }
                Text(
                    text = year.toString(),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { year += 1 }) {
                    Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Tahun berikutnya")
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "RINGKASAN $year",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = rupiah(summary.balance),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (summary.balance >= 0) money.income else money.expense
                    )
                    Text(
                        text = "Saldo bersih",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Pemasukan",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = rupiah(summary.income),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = money.income
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Pengeluaran",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = rupiah(summary.expense),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = money.expense
                            )
                        }
                    }
                }
            }

            SectionTitle(title = "Grafik 12 bulan", subtitle = "Pemasukan vs pengeluaran")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.padding(14.dp)) {
                    YearBarChart(points = months)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(money.income, CircleShape))
                        Text("  Pemasukan", style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.width(16.dp))
                        Box(Modifier.size(10.dp).background(money.expense, CircleShape))
                        Text("  Pengeluaran", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            SectionTitle(title = "Rincian bulanan")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    months.forEachIndexed { index, point ->
                        val balance = point.income - point.expense
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = namaBulanPendek(point),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(42.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Masuk ${rupiah(point.income)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = money.income
                                )
                                Text(
                                    text = "Keluar ${rupiah(point.expense)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = money.expense
                                )
                            }
                            Text(
                                text = rupiah(balance),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (balance >= 0) money.income else money.expense,
                                textAlign = TextAlign.End
                            )
                        }
                        if (index != months.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                }
            }

            SectionTitle(title = "Ringkasan kategori", subtitle = "$year")
            if (categoryRows.isEmpty()) {
                Text(
                    text = "Belum ada transaksi di tahun $year.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                categoryRows.forEach { row ->
                    CategoryRowCard(row = row, maxTotal = maxCategory)
                }
            }
        }
    }
}

@Composable
private fun YearBarChart(points: List<MonthPoint>, modifier: Modifier = Modifier) {
    val money = financeColors()
    val maxValue = remember(points) {
        (points.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0L).coerceAtLeast(1L)
    }
    Column(modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val slot = size.width / points.size.coerceAtLeast(1)
            val barWidth = slot * 0.22f
            points.forEachIndexed { index, point ->
                val center = slot * index + slot / 2f
                val incomeHeight = size.height * 0.82f * (point.income.toFloat() / maxValue)
                val expenseHeight = size.height * 0.82f * (point.expense.toFloat() / maxValue)
                val left = center - barWidth - slot * 0.03f
                val right = center + slot * 0.03f
                drawRoundRect(
                    color = money.income,
                    topLeft = Offset(left, size.height - incomeHeight),
                    size = Size(barWidth, incomeHeight),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                drawRoundRect(
                    color = money.expense,
                    topLeft = Offset(right, size.height - expenseHeight),
                    size = Size(barWidth, expenseHeight),
                    cornerRadius = CornerRadius(2f, 2f)
                )
            }
        }
        Spacer(Modifier.height(2.dp))
        Row(Modifier.fillMaxWidth()) {
            points.forEach { point ->
                Text(
                    text = namaBulanPendek(point).take(1),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
