package local.polarastro.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import local.polarastro.astro.AstroEngine
import local.polarastro.astro.Ephemeris
import local.polarastro.ui.components.AstroCard
import local.polarastro.ui.components.CompassArrow
import local.polarastro.ui.components.MetricRow
import local.polarastro.ui.components.MoonDisc
import local.polarastro.ui.components.Site
import local.polarastro.ui.components.fmt
import local.polarastro.ui.components.formatDuration

private val SkyNames = listOf("白天", "民用昏影", "航海昏影", "天文昏影", "全暗天文夜")
private val MoonNames = listOf("新月", "蛾眉月", "上弦月", "盈凸月", "满月", "亏凸月", "下弦月", "残月")
private val Directions = listOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
private const val SYNODIC_DAYS = 29.530589

private fun darknessCountdown(e: Ephemeris): String = when {
    e.skyDarknessCode == 4 ->
        if (e.nextAstroDawnOffsetMin >= 0) "距天文晨光 ${formatDuration(e.nextAstroDawnOffsetMin)}"
        else "近期无天文晨光"
    e.nextAstroDarkOffsetMin >= 0 -> "距下次天文夜 ${formatDuration(e.nextAstroDarkOffsetMin)}"
    else -> "当前地区近期没有全暗天文夜"
}

@Composable
fun EphemerisScreen(now: Long, site: Site) {
    val e = AstroEngine.ephemeris(now, site.lat, site.lon)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AstroCard {
            Text(
                SkyNames.getOrElse(e.skyDarknessCode) { "未知" },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(darknessCountdown(e), style = MaterialTheme.typography.titleMedium)
            Text(
                fmt("当日太阳最高仰角 %.1f°", e.sunTransitAltDeg),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AstroCard {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                MoonDisc(
                    illumPct = e.moonIllumPct,
                    waxing = e.moonAgeDays < SYNODIC_DAYS / 2,
                    southern = site.lat < 0,
                    diameter = 116.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(MoonNames.getOrElse(e.moonPhaseCode) { "未知" }, style = MaterialTheme.typography.titleLarge)
                    Text(fmt("照度 %.1f%%", e.moonIllumPct))
                    Text(fmt("月龄 %.1f 天", e.moonAgeDays))
                    Text(fmt("地月距离 %,.0f km", e.moonDistanceKm))
                }
            }
        }

        BodyCard("太阳", e.sunAltDeg, e.sunAzDeg)
        BodyCard("月亮", e.moonAltDeg, e.moonAzDeg)
        BodyCard("银河银心 Sgr A*", e.galacticAltDeg, e.galacticAzDeg)
    }
}

@Composable
private fun BodyCard(name: String, altDeg: Double, azDeg: Double) {
    val direction = Directions[((azDeg + 22.5) / 45.0).toInt().mod(8)]
    AstroCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "$name · ${if (altDeg > 0) "地平线上" else "地平线下"}",
                    style = MaterialTheme.typography.titleMedium
                )
                MetricRow(
                    "仰角" to fmt("%.1f°", altDeg),
                    "方位 $direction" to fmt("%.1f°", azDeg)
                )
            }
            CompassArrow(azimuthDeg = azDeg, aboveHorizon = altDeg > 0)
        }
    }
}
