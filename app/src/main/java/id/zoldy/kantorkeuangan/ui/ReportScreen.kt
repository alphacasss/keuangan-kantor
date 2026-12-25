package id.zoldy.kantorkeuangan.ui

import androidx.compose.runtime.Composable

@Composable
fun ReportScreen(vm: FinanceViewModel, onBack: () -> Unit) {
    PlaceholderScreen(title = "Laporan Tahunan", onBack = onBack)
}
