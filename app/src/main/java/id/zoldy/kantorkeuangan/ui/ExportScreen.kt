package id.zoldy.kantorkeuangan.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.zoldy.kantorkeuangan.export.ExcelExporter
import id.zoldy.kantorkeuangan.util.bulan
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(vm: FinanceViewModel) {
    val month by vm.month.collectAsStateWithLifecycle()
    val all by vm.allTransactions.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    var savedName by remember { mutableStateOf<String?>(null) }
    var pendingName by remember { mutableStateOf("Rekap_Keuangan_${vm.month.value}.xlsx") }

    LaunchedEffect(month) {
        pendingName = "Rekap_Keuangan_${month}.xlsx"
    }

    val monthTxs = remember(all, month) {
        val from = month.atDay(1).toEpochDay()
        val to = month.atEndOfMonth().toEpochDay()
        all.count { it.dateEpochDay in from..to }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(XLSX_MIME)
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = pendingName
        val monthSnapshot = vm.month.value
        val allSnapshot = vm.allTransactions.value
        val categoriesSnapshot = vm.categories.value
        scope.launch {
            busy = true
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: error("Tidak dapat membuka lokasi file")
                    stream.use {
                        ExcelExporter.write(
                            it,
                            monthSnapshot,
                            allSnapshot,
                            File(context.filesDir, "receipts"),
                            categoriesSnapshot
                        )
                    }
                    true
                }.getOrDefault(false)
            }
            busy = false
            if (ok) {
                savedName = name
                snackbarHostState.showSnackbar("File siap: $name")
            } else {
                snackbarHostState.showSnackbar("Gagal mengekspor. Coba lagi.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Ekspor Sheet") })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 32.dp)
        ) {
            Text(
                text = "Simpan rekap ke file Excel",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Pilih lokasi penyimpanan. " +
                    "File punya 3 lembar: Rekap, Kategori, Transaksi. Sheet Transaksi punya kolom Struk berisi foto struk yang ditanam di baris.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(Modifier.height(16.dp))
            MonthSelector(month = month, onShift = vm::shiftMonth)

            Spacer(Modifier.height(8.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Isi file",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    ExportLine("Periode", bulan(month))
                    ExportLine("Transaksi periode", "$monthTxs transaksi")
                    ExportLine("Semua data", "${all.size} transaksi")
                    ExportLine("Kategori", "${categories.size} kategori")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Rekap: ringkasan, detail per tanggal, saldo kumulatif, total.\n" +
                            "Kategori: porsi tiap kategori.\n" +
                            "Transaksi: daftar seluruh data dengan saldo berjalan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { launcher.launch(pendingName) },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(if (busy) "Menyiapkan file..." else "Ekspor ke Excel (.xlsx)")
            }

            savedName?.let { name ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "✅ File siap",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = name,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Buka dengan Excel, LibreOffice, atau Google Sheets. " +
                    "File disimpan di pilihan lokasi kamu, tidak dikirim ke server apa pun.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExportLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}
