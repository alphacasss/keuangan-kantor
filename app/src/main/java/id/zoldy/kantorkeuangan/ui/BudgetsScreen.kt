package id.zoldy.kantorkeuangan.ui

import androidx.compose.runtime.Composable

@Composable
fun BudgetsScreen(vm: FinanceViewModel, onBack: () -> Unit) {
    PlaceholderScreen(title = "Anggaran Bulanan", onBack = onBack)
}
