package local.polarastro.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import local.polarastro.astro.AstroEngine
import local.polarastro.ui.components.AstroCard
import local.polarastro.ui.components.CompassAssistCard
import local.polarastro.ui.components.MetricRow
import local.polarastro.ui.components.PolarScope
import local.polarastro.ui.components.Site
import local.polarastro.ui.components.fmt
import local.polarastro.ui.components.formatClock
import local.polarastro.ui.components.formatDuration
import local.polarastro.ui.components.formatHms

@Composable
fun PolarAlignScreen(now: Long, site: Site, inverted: Boolean, onInverted: (Boolean) -> Unit) {
    val data = AstroEngine.polarAlign(now, site.lat, site.lon, inverted)
    val starName = if (data.isSouthern) "南极星 σ Oct" else "北极星 Polaris"

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PolarScope(
            angleDeg = data.reticleAngleDeg,
            distanceArcmin = data.polarDistanceArcmin,
            southern = data.isSouthern,
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
        )

        AstroCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$starName · 表盘钟点", style = MaterialTheme.typography.labelLarge)
                Text(
                    formatClock(data.clockHours),
                    fontSize = 56.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            MetricRow(
                "时角 HA" to formatHms(data.haHours),
                "当地恒星时 LST" to formatHms(data.lstHours)
            )
            MetricRow(
                "极距" to fmt("%.1f′", data.polarDistanceArcmin),
                "距上中天" to formatDuration(data.nextTransitMinutes)
            )
            MetricRow(
                "高度角" to fmt("%.2f°", data.altDeg),
                "方位角" to fmt("%.2f°", data.azDeg)
            )
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (inverted) "倒像极轴镜" else "正像极轴镜")
                    Text(
                        "开启为倒像（多数天文极轴镜）",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = inverted, onCheckedChange = onInverted)
            }
            Text(
                fmt("JD %.5f", data.julianDay),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        CompassAssistCard(
            now = now,
            site = site,
            starName = starName,
            targetAzDeg = data.azDeg,
            targetAltDeg = data.altDeg
        )
    }
}
