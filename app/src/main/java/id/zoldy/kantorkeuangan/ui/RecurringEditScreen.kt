package id.zoldy.kantorkeuangan.ui

import androidx.compose.runtime.Composable

@Composable
fun RecurringEditScreen(vm: FinanceViewModel, templateId: Long?, onBack: () -> Unit) {
    PlaceholderScreen(title = if (templateId == null) "Template Baru" else "Edit Template", onBack = onBack)
}
