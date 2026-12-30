package local.polarastro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.floor

@Composable
fun AstroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun Metric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun MetricRow(vararg items: Pair<String, String>) {
    Row(Modifier.fillMaxWidth()) {
        items.forEach { (label, value) -> Metric(label, value, Modifier.weight(1f)) }
    }
}

fun fmt(pattern: String, vararg args: Any): String = String.format(Locale.US, pattern, *args)

/** 小时数 → HH:MM:SS。 */
fun formatHms(hours: Double): String {
    val total = floor(hours * 3600).toLong().mod(86_400L)
    return fmt("%02d:%02d:%02d", total / 3600, total / 60 % 60, total % 60)
}

/** 表盘位置 0..12 → 钟点读数，0 点记作 12。 */
fun formatClock(clockHours: Double): String {
    val total = floor(clockHours * 60).toInt().mod(720)
    val h = total / 60
    return fmt("%02d:%02d", if (h == 0) 12 else h, total % 60)
}

fun formatDuration(minutes: Double): String {
    val total = minutes.toInt().coerceAtLeast(0)
    return if (total >= 60) "${total / 60} 小时 ${total % 60} 分" else "$total 分钟"
}
