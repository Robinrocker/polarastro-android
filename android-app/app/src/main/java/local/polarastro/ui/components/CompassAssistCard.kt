package local.polarastro.ui.components

import android.hardware.GeomagneticField
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import local.polarastro.sensor.AimError
import local.polarastro.sensor.AimMode
import local.polarastro.sensor.Attitude
import local.polarastro.sensor.CompassAssist
import local.polarastro.ui.theme.LocalAstroPalette
import kotlin.math.abs

private const val BAR_RANGE_DEG = 30.0

/** 超过此仰角时方位角失去意义。 */
private const val AZ_UNRELIABLE_ALT_DEG = 85.0

private const val MILLIS_PER_DAY = 86_400_000L

/** 实景粗对极轴辅助。传感器仅在卡片存在、开关打开且页面处于前台时工作。 */
@Composable
fun CompassAssistCard(
    now: Long,
    site: Site,
    starName: String,
    targetAzDeg: Double,
    targetAltDeg: Double
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by rememberSaveable { mutableStateOf(true) }
    var mode by rememberSaveable { mutableStateOf(AimMode.MOUNT) }
    var attitude by remember { mutableStateOf<Attitude?>(null) }
    var available by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner, enabled, mode) {
        val assist = CompassAssist(context, mode) { attitude = it }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && enabled) {
                available = assist.start()
            } else if (event == Lifecycle.Event.ON_PAUSE) {
                assist.stop()
                attitude = null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            assist.stop()
            attitude = null
        }
    }

    // 磁偏角随时间变化极慢，按天重算。
    val declination = remember(site.lat, site.lon, now / MILLIS_PER_DAY) {
        GeomagneticField(site.lat.toFloat(), site.lon.toFloat(), 0f, now).declination.toDouble()
    }

    AstroCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("实景粗对极轴辅助", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "罗盘 & 仰角 · 目标 $starName",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        if (!available) {
            Hint("本机缺少姿态传感器（旋转矢量或加速度计 + 磁力计），无法使用实景辅助。")
            return@AstroCard
        }
        if (!enabled) {
            Hint("传感器已暂停。")
            return@AstroCard
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == AimMode.MOUNT,
                onClick = { mode = AimMode.MOUNT },
                label = { Text("平贴赤道仪") }
            )
            FilterChip(
                selected = mode == AimMode.CAMERA,
                onClick = { mode = AimMode.CAMERA },
                label = { Text("竖屏瞄准") }
            )
        }
        Hint(
            if (mode == AimMode.MOUNT) "手机平贴极轴，顶部朝向极轴前端。"
            else "竖持手机，让后置摄像头对准极点方向。"
        )

        val current = attitude
        if (current == null) {
            Hint("等待传感器读数…")
            return@AstroCard
        }

        val error = AimError.of(current, declination, targetAzDeg, targetAltDeg)
        val azUsable = abs(current.altDeg) < AZ_UNRELIABLE_ALT_DEG

        DeviationBar(
            title = "方位",
            status = when {
                !azUsable -> "指向接近竖直，方位不可用"
                error.azAligned -> "方位已对准 ✓"
                error.azDiffDeg > 0 -> fmt("向右转 %.1f°", error.azDiffDeg)
                else -> fmt("向左转 %.1f°", -error.azDiffDeg)
            },
            diffDeg = if (azUsable) error.azDiffDeg else null,
            aligned = azUsable && error.azAligned,
            startLabel = "左",
            endLabel = "右"
        )
        DeviationBar(
            title = "仰角",
            status = when {
                error.altAligned -> "仰角已对准 ✓"
                error.altDiffDeg > 0 -> fmt("抬高 %.1f°", error.altDiffDeg)
                else -> fmt("压低 %.1f°", -error.altDiffDeg)
            },
            diffDeg = error.altDiffDeg,
            aligned = error.altAligned,
            startLabel = "压低",
            endLabel = "抬高"
        )

        MetricRow(
            "当前方位(真)" to fmt("%.1f°", (current.magAzDeg + declination).mod(360.0)),
            "当前仰角" to fmt("%.1f°", current.altDeg),
            "磁偏角" to fmt("%+.1f°", declination)
        )
        if (current.lowAccuracy) {
            Text(
                "磁场精度低：请远离金属，手持手机画「8」字校准。",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        Hint("仅作粗对（±3°）。磁偏角按所选地点计算；赤道仪的钢件与电机会干扰罗盘。")
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** 中心为目标；游标偏向哪一侧就向哪一侧调整。[diffDeg] 为 null 时不画游标。 */
@Composable
private fun DeviationBar(
    title: String,
    status: String,
    diffDeg: Double?,
    aligned: Boolean,
    startLabel: String,
    endLabel: String
) {
    val palette = LocalAstroPalette.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(
                status,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (aligned) palette.accent else MaterialTheme.colorScheme.onSurface
            )
        }
        Canvas(Modifier.fillMaxWidth().height(28.dp)) {
            val midX = size.width / 2f
            val midY = size.height / 2f
            val marker = 8.dp.toPx()
            val half = midX - marker
            val thin = 1.dp.toPx()
            val zone = half * (AimError.TOLERANCE_DEG / BAR_RANGE_DEG).toFloat()

            drawRoundRect(
                palette.lineDim,
                topLeft = Offset(0f, midY - 7.dp.toPx()),
                size = Size(size.width, 14.dp.toPx()),
                cornerRadius = CornerRadius(7.dp.toPx()),
                style = Stroke(thin)
            )
            drawRect(
                palette.accent.copy(alpha = if (aligned) 0.45f else 0.18f),
                topLeft = Offset(midX - zone, midY - 7.dp.toPx()),
                size = Size(zone * 2f, 14.dp.toPx())
            )
            for (i in -2..2) {
                val x = midX + half * i / 3f
                drawLine(palette.lineDim, Offset(x, midY - 4.dp.toPx()), Offset(x, midY + 4.dp.toPx()), thin)
            }
            drawLine(palette.line, Offset(midX, 0f), Offset(midX, size.height), 2.dp.toPx())

            if (diffDeg != null) {
                val x = midX + half * (diffDeg / BAR_RANGE_DEG).coerceIn(-1.0, 1.0).toFloat()
                val color = if (aligned) palette.accent else palette.line
                drawCircle(color, marker, Offset(x, midY), style = Stroke(2.dp.toPx()))
                drawLine(color, Offset(x, midY - marker), Offset(x, midY + marker), 2.dp.toPx(), StrokeCap.Round)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(
                "← $startLabel",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "$endLabel →",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
