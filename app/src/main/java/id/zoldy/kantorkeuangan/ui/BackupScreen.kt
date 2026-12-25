package id.zoldy.kantorkeuangan.ui

import androidx.compose.runtime.Composable

@Composable
fun BackupScreen(vm: FinanceViewModel, onBack: () -> Unit) {
    PlaceholderScreen(title = "Backup & Restore", onBack = onBack)
}
