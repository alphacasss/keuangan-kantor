package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.zoldy.kantorkeuangan.BuildConfig
import id.zoldy.kantorkeuangan.ui.theme.ThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    vm: FinanceViewModel,
    settingsVm: SettingsViewModel,
    updateVm: UpdateViewModel,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenReport: () -> Unit
) {
    val themeMode by settingsVm.themeMode.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { TopAppBar(title = { Text("Pengaturan") }) },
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
            SectionTitle(title = "Tampilan", subtitle = "Tema aplikasi")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = themeMode == ThemeMode.SYSTEM,
                    onClick = { settingsVm.setThemeMode(ThemeMode.SYSTEM) },
                    label = { Text("Ikuti sistem") }
                )
                FilterChip(
                    selected = themeMode == ThemeMode.LIGHT,
                    onClick = { settingsVm.setThemeMode(ThemeMode.LIGHT) },
                    label = { Text("Terang") }
                )
                FilterChip(
                    selected = themeMode == ThemeMode.DARK,
                    onClick = { settingsVm.setThemeMode(ThemeMode.DARK) },
                    label = { Text("Gelap") }
                )
            }

            SectionTitle(title = "Keuangan")
            SettingsRow(emoji = "💰", title = "Anggaran Bulanan", subtitle = "Batas pengeluaran per kategori", onClick = onOpenBudgets)
            SettingsRow(emoji = "🔁", title = "Transaksi Berulang", subtitle = "Sewa, gaji, dan tagihan otomatis", onClick = onOpenRecurring)
            SettingsRow(emoji = "🏷️", title = "Kategori", subtitle = "Tambah kategori kustom sendiri", onClick = onOpenCategories)
            SettingsRow(emoji = "📊", title = "Laporan Tahunan", subtitle = "Rekap 12 bulan dan per kategori", onClick = onOpenReport)

            SectionTitle(title = "Data")
            SettingsRow(emoji = "💾", title = "Backup & Restore", subtitle = "Simpan atau pulihkan semua data + struk", onClick = onOpenBackup)

            SectionTitle(title = "Aplikasi")
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Versi ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Pembaruan diperiksa otomatis saat aplikasi dibuka",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = { updateVm.checkIfNeeded(force = true) }) {
                    Text("Cek update")
                }
            }
            Spacer(Modifier.height(6.dp))
            AutoUpdatePill()
        }
    }
}

@Composable
private fun SettingsRow(
    emoji: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = emoji, fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "›",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
