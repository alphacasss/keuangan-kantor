package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.data.RecurringTransaction
import id.zoldy.kantorkeuangan.model.categoriesFor
import id.zoldy.kantorkeuangan.recurring.initialLastRunMonth
import id.zoldy.kantorkeuangan.util.rupiah
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringEditScreen(vm: FinanceViewModel, templateId: Long?, onBack: () -> Unit) {
    val recurring by vm.recurring.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()

    var type by remember { mutableIntStateOf(-1) }
    var amountText by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("1") }
    var active by remember { mutableStateOf(true) }
    var loaded by remember(templateId) { mutableStateOf(templateId == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(categories) {
        if (templateId == null && categoryKey.isEmpty()) {
            categoryKey = categoriesFor(type, categories).firstOrNull()?.key ?: "sewa"
        }
    }

    LaunchedEffect(recurring, templateId) {
        if (templateId != null && !loaded) {
            val template = recurring.firstOrNull { it.id == templateId } ?: return@LaunchedEffect
            type = template.type
            amountText = template.amount.toString()
            categoryKey = template.category
            note = template.note
            dayText = template.dayOfMonth.toString()
            active = template.active
            loaded = true
        }
    }

    val template = if (templateId != null) recurring.firstOrNull { it.id == templateId } else null
    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val day = dayText.filter { it.isDigit() }.toIntOrNull() ?: 0

    fun save() {
        when {
            amount <= 0 -> error = "Nominal harus lebih dari 0"
            categoryKey.isEmpty() -> error = "Pilih kategori"
            day !in 1..31 -> error = "Tanggal harus 1 sampai 31"
            else -> {
                error = null
                if (templateId == null) {
                    vm.addRecurring(
                        RecurringTransaction(
                            type = type,
                            amount = amount,
                            category = categoryKey,
                            note = note.trim(),
                            dayOfMonth = day,
                            lastRunMonth = initialLastRunMonth(day, LocalDate.now()).toString(),
                            active = active,
                            createdAt = System.currentTimeMillis()
                        )
                    )
                } else {
                    val existing = template ?: run {
                        error = "Template tidak ditemukan"
                        return
                    }
                    val resetLast = active && !existing.active
                    vm.updateRecurring(
                        existing.copy(
                            type = type,
                            amount = amount,
                            category = categoryKey,
                            note = note.trim(),
                            dayOfMonth = day,
                            active = active,
                            lastRunMonth = if (resetLast) {
                                initialLastRunMonth(day, LocalDate.now()).toString()
                            } else {
                                existing.lastRunMonth
                            }
                        )
                    )
                }
                onBack()
            }
        }
    }

    if (showDeleteConfirm && template != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus template ini?") },
            text = { Text("Transaksi yang sudah tercatat tidak ikut terhapus. Template ini tidak akan dibuat lagi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        vm.deleteRecurring(template)
                        onBack()
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(if (templateId == null) "Template Baru" else "Edit Template") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (templateId != null) {
                        OutlinedButton(
                            onClick = { showDeleteConfirm = true },
                            enabled = template != null,
                            modifier = Modifier.weight(0.35f)
                        ) {
                            Text("Hapus")
                        }
                    }
                    Button(
                        onClick = { save() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Simpan Template")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            FieldLabel("Jenis")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TypeCard(
                    selected = type > 0,
                    emoji = "📈",
                    label = "Pemasukan",
                    color = Color(0xFF15803D),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        type = 1
                        categoryKey = categoriesFor(1, categories).firstOrNull()?.key ?: "pendapatan"
                    }
                )
                TypeCard(
                    selected = type < 0,
                    emoji = "📉",
                    label = "Pengeluaran",
                    color = Color(0xFFB91C1C),
                    modifier = Modifier.weight(1f),
                    onClick = {
                        type = -1
                        categoryKey = categoriesFor(-1, categories).firstOrNull()?.key ?: "sewa"
                    }
                )
            }

            FieldLabel("Nominal")
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(15) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nominal (Rp)") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Text(
                text = rupiah(amount),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )

            FieldLabel("Kategori")
            categoriesFor(type, categories).chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowItems.forEach { category ->
                        CategoryCard(
                            category = category,
                            selected = category.key == categoryKey,
                            onClick = { categoryKey = category.key },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            FieldLabel("Keterangan")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Catatan (opsional)") },
                placeholder = { Text("Keterangan singkat") },
                singleLine = true
            )

            FieldLabel("Tanggal setiap bulan")
            OutlinedTextField(
                value = dayText,
                onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tanggal (1-31)") },
                placeholder = { Text("1") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Text(
                text = "Bila bulan lebih pendek, transaksi dicatat di hari terakhir bulan itu.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Aktif",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Template aktif dicatat otomatis setiap bulan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = active, onCheckedChange = { active = it })
            }

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }

            if (templateId != null && loaded && template == null) {
                Text(
                    text = "Template tidak ditemukan.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
