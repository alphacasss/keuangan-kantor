package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.data.CustomCategory
import id.zoldy.kantorkeuangan.model.Category
import id.zoldy.kantorkeuangan.model.expenseCategories
import id.zoldy.kantorkeuangan.model.incomeCategories
import kotlinx.coroutines.launch
import java.util.UUID

private val EMOJI_PRESETS = listOf(
    "📁", "🛒", "🍽️", "☕", "🏠", "🚗", "📱", "💻",
    "🧾", "🎓", "🏥", "🎉", "🔧", "✈️", "📦", "💡"
)

private val COLOR_PRESETS = listOf(
    0xFF0F766E, 0xFF1D4ED8, 0xFF6D28D9, 0xFFC2410C,
    0xFFB45309, 0xFFBE123C, 0xFF0E7490, 0xFF475569
).map { it.toInt() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(vm: FinanceViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var tab by rememberSaveable { mutableIntStateOf(1) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CustomCategory?>(null) }
    var label by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf(EMOJI_PRESETS.first()) }
    var color by remember { mutableStateOf(COLOR_PRESETS.first()) }
    var dialogType by remember { mutableIntStateOf(-1) }

    fun openAdd() {
        editing = null
        label = ""
        emoji = EMOJI_PRESETS.first()
        color = COLOR_PRESETS.first()
        dialogType = tab
        showDialog = true
    }

    fun openEdit(category: CustomCategory) {
        editing = category
        label = category.label
        emoji = category.emoji
        color = category.colorArgb
        dialogType = category.type
        showDialog = true
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) "Kategori Baru" else "Edit Kategori") },
            text = {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                ) {
                    if (editing == null) {
                        Text(
                            text = "Jenis",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = dialogType == 1,
                                onClick = { dialogType = 1 },
                                label = { Text("Pemasukan") }
                            )
                            FilterChip(
                                selected = dialogType == -1,
                                onClick = { dialogType = -1 },
                                label = { Text("Pengeluaran") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it.take(30) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        label = { Text("Nama kategori") },
                        placeholder = { Text("Mis. Parkir, Konsumsi") },
                        singleLine = true
                    )

                    Text(
                        text = "Ikon",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                    EMOJI_PRESETS.chunked(4).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { option ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 3.dp)
                                        .background(
                                            if (emoji == option) MaterialTheme.colorScheme.primaryContainer
                                            else MaterialTheme.colorScheme.surfaceVariant,
                                            RoundedCornerShape(12.dp)
                                        )
                                        .clickable { emoji = option }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = option, fontSize = 20.sp)
                                }
                            }
                        }
                    }

                    Text(
                        text = "Warna",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        COLOR_PRESETS.chunked(4).forEach { rowColors ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                rowColors.forEach { option ->
                                    val selected = color == option
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .background(Color(option), CircleShape)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        3.dp,
                                                        MaterialTheme.colorScheme.onSurface,
                                                        CircleShape
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { color = option }
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = label.trim().isNotEmpty(),
                    onClick = {
                        val currentEditing = editing
                        if (currentEditing == null) {
                            vm.addCustomCategory(
                                CustomCategory(
                                    categoryKey = "custom_" + UUID.randomUUID(),
                                    label = label.trim(),
                                    emoji = emoji,
                                    colorArgb = color,
                                    type = dialogType,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        } else {
                            vm.updateCustomCategory(
                                currentEditing.copy(
                                    label = label.trim(),
                                    emoji = emoji,
                                    colorArgb = color
                                )
                            )
                        }
                        showDialog = false
                    }
                ) {
                    Text("Simpan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kategori") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { openAdd() },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Default.Add, contentDescription = "Tambah kategori")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 96.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("Pemasukan") }
                )
                FilterChip(
                    selected = tab == -1,
                    onClick = { tab = -1 },
                    label = { Text("Pengeluaran") }
                )
            }

            val builtIn = if (tab > 0) incomeCategories else expenseCategories
            val custom = remember(categories, tab) {
                categories.filter { it.type == tab && it.key.startsWith("custom_") }
            }

            SectionTitle(title = "Bawaan", subtitle = "${builtIn.size} kategori")
            builtIn.forEach { category ->
                CategoryListCard(
                    category = category,
                    badge = "Bawaan",
                    onEdit = null,
                    onDelete = null
                )
            }

            SectionTitle(title = "Kustom", subtitle = "${custom.size} kategori")
            if (custom.isEmpty()) {
                Text(
                    text = "Belum ada kategori kustom. Ketuk tombol plus untuk menambah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                custom.forEach { category ->
                    val entity = CustomCategory(
                        categoryKey = category.key,
                        label = category.label,
                        emoji = category.emoji,
                        colorArgb = category.colorArgb,
                        type = category.type,
                        createdAt = category.createdAt
                    )
                    CategoryListCard(
                        category = category,
                        badge = null,
                        onEdit = { openEdit(entity) },
                        onDelete = {
                            scope.launch {
                                val txCount = vm.countTransactionsForCategory(entity.categoryKey)
                                if (txCount > 0) {
                                    snackbarHostState.showSnackbar("Kategori masih dipakai $txCount transaksi")
                                } else {
                                    val recCount = vm.countRecurringForCategory(entity.categoryKey)
                                    if (recCount > 0) {
                                        snackbarHostState.showSnackbar("Kategori masih dipakai transaksi berulang")
                                    } else {
                                        vm.deleteCustomCategory(entity)
                                        snackbarHostState.showSnackbar("Kategori dihapus")
                                    }
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryListCard(
    category: Category,
    badge: String?,
    onEdit: (() -> Unit)?,
    onDelete: (() -> Unit)?
) {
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
                    .background(Color(category.colorArgb).copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(text = category.emoji, fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                if (badge != null) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit ${category.label}")
                }
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Hapus ${category.label}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
