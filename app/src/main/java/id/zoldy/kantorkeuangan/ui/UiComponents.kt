package id.zoldy.kantorkeuangan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.zoldy.kantorkeuangan.data.Transaction
import id.zoldy.kantorkeuangan.util.bulan
import java.time.YearMonth

data class DayPoint(
    val date: java.time.LocalDate,
    val income: Long,
    val expense: Long
)

data class Summary(
    val income: Long,
    val expense: Long
) {
    val balance: Long get() = income - expense
}

fun summarize(list: List<Transaction>): Summary {
    val income = list.filter { it.type > 0 }.sumOf { it.amount }
    val expense = list.filter { it.type < 0 }.sumOf { it.amount }
    return Summary(income, expense)
}

data class FinanceColors(val income: Color, val expense: Color)

@Composable
fun financeColors(): FinanceColors =
    if (isSystemInDarkTheme()) {
        FinanceColors(Color(0xFF4ADE80), Color(0xFFF87171))
    } else {
        FinanceColors(Color(0xFF15803D), Color(0xFFB91C1C))
    }

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 20.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Spacer(Modifier.weight(1f))
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun MonthSelector(month: YearMonth, onShift: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "‹",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.clickable { onShift(-1) }.padding(4.dp)
        )
        Text(
            text = bulan(month),
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = "›",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.clickable { onShift(1) }.padding(4.dp)
        )
    }
}

@Composable
fun AutoUpdatePill(modifier: Modifier = Modifier) {
    val container = MaterialTheme.colorScheme.primaryContainer
    val content = MaterialTheme.colorScheme.onPrimaryContainer
    Surface(
        color = container,
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(6.dp)
                    .background(content.copy(alpha = 0.9f), CircleShape)
            )
            Spacer(Modifier.width(6.dp))
            Text(text = "Auto-update", style = MaterialTheme.typography.labelMedium, color = content)
        }
    }
}
