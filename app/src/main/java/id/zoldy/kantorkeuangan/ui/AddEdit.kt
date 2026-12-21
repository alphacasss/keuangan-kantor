package id.zoldy.kantorkeuangan.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import id.zoldy.kantorkeuangan.BuildConfig
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.model.categoryByKey
import id.zoldy.kantorkeuangan.model.categoriesFor
import id.zoldy.kantorkeuangan.util.ReceiptStore
import id.zoldy.kantorkeuangan.util.rupiah
import id.zoldy.kantorkeuangan.util.tanggal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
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

    val context = LocalContext.current
    val receiptStore = remember { ReceiptStore(context.applicationContext) }

    var type by remember(transactionId) { mutableIntStateOf(1) }
    var amountText by remember(transactionId) { mutableStateOf("") }
    var categoryKey by remember(transactionId) { mutableStateOf("pendapatan") }
    var note by remember(transactionId) { mutableStateOf("") }
    var dateDay by remember(transactionId) { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var loadedId by remember(transactionId) { mutableStateOf<Long?>(null) }
    var showPicker by remember { mutableStateOf(false) }
    var error by remember(transactionId) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    var receiptFile by remember(transactionId) { mutableStateOf<String?>(null) }
    var pendingName by remember(transactionId) { mutableStateOf<String?>(null) }
    var receiptRemoved by remember(transactionId) { mutableStateOf(false) }

    // File pending yang ditinggalkan tanpa Simpan dibersihkan saat layar dibubarkan.
    // Tangkap nilainya saat efek didaftarkan: onDispose harus menghapus nama yang
    // dimiliki efek itu, bukan nama terbaru yang kebetulan dibaca saat pembubaran.
    DisposableEffect(pendingName) {
        val name = pendingName
        onDispose {
            if (!name.isNullOrBlank()) receiptStore.delete(name)
        }
    }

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
            receiptFile = tx.receiptFile
            pendingName = null
            receiptRemoved = false
            loadedId = tx.id
        }
    }

    val amount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val valid = amount > 0 && categoryKey.isNotEmpty()
    val scope = rememberCoroutineScope()

    var cameraFile by remember(transactionId) { mutableStateOf<File?>(null) }
    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = cameraFile ?: return@rememberLauncherForActivityResult
        if (!success) {
            receiptStore.delete(file.name)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val normalized = withContext(Dispatchers.IO) {
                receiptStore.normalizeInPlace(file)
            }
            if (normalized) {
                pendingName = file.name
                receiptRemoved = false
                error = null
            } else {
                receiptStore.delete(file.name)
                error = "Gagal menyimpan foto struk"
            }
        }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = withContext(Dispatchers.IO) { receiptStore.saveFromUri(uri) }
            if (name != null) {
                pendingName = name
                receiptRemoved = false
                error = null
            } else {
                error = "Gagal membaca foto struk"
            }
        }
    }

    val shownReceiptName = pendingName ?: receiptFile
    val receiptBitmap by produceState<Bitmap?>(initialValue = null, shownReceiptName, receiptRemoved) {
        value = if (!receiptRemoved && shownReceiptName != null) {
            withContext(Dispatchers.IO) {
                receiptStore.get(shownReceiptName)?.let { BitmapFactory.decodeFile(it.path) }
            }
        } else {
            null
        }
    }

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
        val chosen = ReceiptStore.resolveFinalName(receiptFile, pendingName, receiptRemoved)
        val finalName = if (chosen == pendingName && pendingName != null) {
            val promoted = receiptStore.promotePending(pendingName!!)
            if (promoted == null) {
                error = "Gagal menyimpan struk"
                saving = false
                return
            }
            promoted
        } else {
            chosen
        }
        val toSave = Transaction(
            id = original?.id ?: 0L,
            type = type,
            amount = amount,
            category = categoryKey,
            note = note.trim(),
            dateEpochDay = dateDay,
            createdAt = original?.createdAt ?: System.currentTimeMillis(),
            receiptFile = finalName
        )
        error = null
        saving = true
        scope.launch {
            try {
                val write = if (original == null) vm.add(toSave) else vm.update(toSave)
                write.await()
            } catch (e: Exception) {
                error = "Gagal menyimpan transaksi"
                saving = false
                return@launch
            }
            // Hapus berkas lama hanya setelah penulisan DB terkonfirmasi berhasil.
            if (finalName != original?.receiptFile) {
                receiptStore.delete(original?.receiptFile)
            }
            pendingName = null
            receiptFile = finalName
            receiptRemoved = false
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
                enabled = false,
                colors = OutlinedTextFieldDefaults.colors(
                    disabledTextColor = MaterialTheme.colorScheme.onSurface,
                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    disabledBorderColor = MaterialTheme.colorScheme.outline,
                    disabledContainerColor = MaterialTheme.colorScheme.surface
                ),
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

            FieldLabel("Struk (opsional)")
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    if (!receiptRemoved && shownReceiptName != null) {
                        receiptBitmap?.let { bitmap ->
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Pratinjau struk",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    } else if (receiptRemoved) {
                        Text(
                            text = "Struk akan dihapus saat disimpan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                val file = receiptStore.createPendingFile()
                                cameraFile = file
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${BuildConfig.APPLICATION_ID}.fileprovider",
                                    file
                                )
                                takePictureLauncher.launch(uri)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ambil Foto")
                        }
                        OutlinedButton(
                            onClick = {
                                pickMediaLauncher.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Pilih dari Galeri")
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            pendingName?.let { receiptStore.delete(it) }
                            pendingName = null
                            receiptRemoved = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hapus Struk")
                    }
                }
            }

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
