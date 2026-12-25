package id.zoldy.kantorkeuangan.ui

import androidx.compose.runtime.Composable

@Composable
fun RecurringScreen(vm: FinanceViewModel, onBack: () -> Unit, onEdit: (Long?) -> Unit) {
    PlaceholderScreen(title = "Transaksi Berulang", onBack = onBack)
}
