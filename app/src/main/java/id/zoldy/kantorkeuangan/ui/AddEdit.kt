package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.model.categoriesFor
import id.zoldy.kantorkeuangan.util.rupiah
import id.zoldy.kantorkeuangan.util.tanggal
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AddEditScreen(
    vm: FinanceViewModel,
    transactionId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var loaded by remember(transactionId) { mutableStateOf(transactionId == null) }
    val editTx by produceState<Transaction?>(initialValue = null, transactionId) {
        if (transactionId != null) {
            vm.observeById(transactionId).collect {
                value = it
                loaded = true
            }
        }
    }

    var type by remember(transactionId) { mutableIntStateOf(1) }
    var amountText by remember(transactionId) { mutableStateOf("") }
    var categoryKey by remember(transactionId) { mutableStateOf("pendapatan") }
    var note by remember(transactionId) { mutableStateOf("") }
    var dateDay by remember(transactionId) { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var loadedId by remember(transactionId) { mutableStateOf<Long?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var error by remember(transactionId) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val current = editTx
    val isEdit = current != null

    LaunchedEffect(editTx?.id) {
        val tx = editTx ?: return@LaunchedEffect
        if (loadedId != tx.id) {
            type = tx.type
            amountText = tx.amount.toString()
            categoryKey = tx.category
            note = tx.note
            dateDay = tx.dateEpochDay
            loadedId = tx.id
        }
    }

    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val valid = amount > 0 && categoryKey.isNotEmpty()
    val scope = rememberCoroutineScope()

    val amountBringIntoView = remember { BringIntoViewRequester() }
    val amountInteraction = remember { MutableInteractionSource() }
    val amountFocused by amountInteraction.collectIsFocusedAsState()
    LaunchedEffect(amountFocused) {
        if (amountFocused) {
            delay(100)
            amountBringIntoView.bringIntoView()
        }
    }

    val noteBringIntoView = remember { BringIntoViewRequester() }
    val noteInteraction = remember { MutableInteractionSource() }
    val noteFocused by noteInteraction.collectIsFocusedAsState()
    LaunchedEffect(noteFocused) {
        if (noteFocused) {
            delay(100)
            noteBringIntoView.bringIntoView()
        }
    }

    val datePickerState = key(dateDay) {
        rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(dateDay)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )
    }

    if (showPicker) {
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateDay = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toEpochDay()
                        }
                        showPicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text("Batal")
                }
            }
        ) {
            DatePicker(state = datePickerState, showModeToggle = false)
        }
    }

    fun performSave() {
        if (!valid) {
            error = "Nominal harus lebih dari 0"
            return
        }
        val original = editTx
        val toSave = Transaction(
            id = original?.id ?: 0L,
            type = type,
            amount = amount,
            category = categoryKey,
            note = note.trim(),
            dateEpochDay = dateDay,
            createdAt = original?.createdAt ?: System.currentTimeMillis()
        )
        error = null
        saving = true
        scope.launch {
            if (original == null) {
                vm.add(toSave)
            } else {
                vm.update(toSave)
            }
            saving = false
            onSaved()
        }
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text(if (isEdit) "Edit Transaksi" else "Transaksi Baru") },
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
                    if (isEdit) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    current?.let { vm.delete(it) }
                                    onSaved()
                                }
                            },
                            modifier = Modifier.weight(0.35f)
                        ) {
                            Text("Hapus")
                        }
                    }
                    Button(
                        onClick = { performSave() },
                        enabled = !saving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text(if (saving) "Menyimpan..." else if (isEdit) "Simpan Perubahan" else "Simpan")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 24.dp)
        ) {
            if (transactionId != null && loaded && current == null) {
                Text("Transaksi tidak ditemukan.", color = MaterialTheme.colorScheme.error)
                return@Column
            }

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
                        categoryKey = "pendapatan"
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
                        categoryKey = "sewa"
                    }
                )
            }

            FieldLabel("Nominal")
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() }.take(15) },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(amountBringIntoView),
                interactionSource = amountInteraction,
                label = { Text("Nominal (Rp)") },
                placeholder = { Text("0") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
            )
            Text(
                text = rupiah(amount),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp)
            )

            FieldLabel("Kategori")
            categoriesFor(type).chunked(2).forEach { rowItems ->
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

            FieldLabel("Tanggal")
            OutlinedTextField(
                value = tanggal(LocalDate.ofEpochDay(dateDay)),
                onValueChange = {},
                readOnly = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPicker = true },
                label = { Text("Tanggal transaksi") },
                leadingIcon = {
                    Text(text = "📅", modifier = Modifier.padding(start = 4.dp))
                }
            )

            FieldLabel("Keterangan")
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                modifier = Modifier
                    .fillMaxWidth()
                    .bringIntoViewRequester(noteBringIntoView),
                interactionSource = noteInteraction,
                label = { Text("Catatan (opsional)") },
                placeholder = { Text("Keterangan singkat") },
                minLines = 2,
                maxLines = 4
            )

            if (error != null) {
                Text(
                    text = error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Data tersimpan otomatis ke perangkat dan langsung mengupdate ringkasan.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun TypeCard(
    selected: Boolean,
    emoji: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = if (selected) color else MaterialTheme.colorScheme.surfaceVariant
    val content = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .height(72.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = container)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(text = emoji, fontSize = 18.sp)
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = content,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CategoryCard(
    category: id.zoldy.kantorkeuangan.model.Category,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = Color(category.colorArgb)
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, color) else null
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = category.emoji, fontSize = 20.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                text = category.label,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}
