package local.polarastro.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import local.polarastro.ui.theme.LocalAstroPalette
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** 0° = 正上方，顺时针。 */
private fun polar(center: Offset, radius: Float, angleDeg: Double): Offset {
    val a = Math.toRadians(angleDeg)
    return Offset(center.x + radius * sin(a).toFloat(), center.y - radius * cos(a).toFloat())
}

private fun DrawScope.centeredText(measurer: TextMeasurer, text: String, at: Offset, style: TextStyle) {
    val layout = measurer.measure(text, style)
    drawText(layout, topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f))
}

/** 极轴镜刻度盘；星点半径按角距在三个参考圈上等比换算。 */
@Composable
fun PolarScope(
    angleDeg: Double,
    distanceArcmin: Double,
    southern: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAstroPalette.current
    val measurer = rememberTextMeasurer()
    Canvas(modifier.aspectRatio(1f)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = min(size.width, size.height) / 2f
        val dial = r * 0.82f
        val thin = 1.dp.toPx()

        drawCircle(palette.line, dial, center, style = Stroke(2.dp.toPx()))

        val rings = if (southern) listOf(60, 65, 70) else listOf(36, 40, 44)
        val outerRing = dial * 0.78f
        val maxArcmin = rings.last().toFloat()
        rings.forEach { arcmin ->
            drawCircle(palette.lineDim, outerRing * arcmin / maxArcmin, center, style = Stroke(thin))
            centeredText(
                measurer,
                "$arcmin′",
                polar(center, outerRing * arcmin / maxArcmin, 135.0),
                TextStyle(color = palette.line, fontSize = 9.sp)
            )
        }

        // 12 小时刻度，每 10 分钟一小格
        for (i in 0 until 72) {
            val angle = i * 5.0
            val hour = i % 6 == 0
            drawLine(
                if (hour) palette.line else palette.lineDim,
                polar(center, dial - (if (hour) 12.dp else 6.dp).toPx(), angle),
                polar(center, dial, angle),
                if (hour) 2.dp.toPx() else thin
            )
        }
        for (h in 1..12) {
            centeredText(
                measurer,
                h.toString(),
                polar(center, r * 0.91f, h * 30.0),
                TextStyle(color = palette.text, fontSize = 14.sp)
            )
        }

        drawLine(palette.lineDim, Offset(center.x - dial, center.y), Offset(center.x + dial, center.y), thin)
        drawLine(palette.lineDim, Offset(center.x, center.y - dial), Offset(center.x, center.y + dial), thin)
        drawCircle(palette.line, 3.dp.toPx(), center)

        val starRadius = outerRing * (distanceArcmin.toFloat() / maxArcmin).coerceIn(0f, 1.05f)
        val star = polar(center, starRadius, angleDeg)
        drawLine(palette.accent, center, polar(center, dial, angleDeg), thin)
        drawLine(palette.accent, center, star, 2.5.dp.toPx(), StrokeCap.Round)
        drawCircle(palette.accent.copy(alpha = 0.25f), 14.dp.toPx(), star)
        drawCircle(palette.accent, 10.dp.toPx(), star, style = Stroke(1.5.dp.toPx()))
        drawCircle(palette.accent, 4.dp.toPx(), star)
    }
}

/** 月相圆盘。北半球盈月亮面在右，南半球左右相反。 */
@Composable
fun MoonDisc(illumPct: Double, waxing: Boolean, southern: Boolean, diameter: Dp) {
    val palette = LocalAstroPalette.current
    Canvas(Modifier.size(diameter)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f - 2.dp.toPx()
        val k = (illumPct / 100.0).coerceIn(0.0, 1.0).toFloat()
        val disc = Rect(center = center, radius = r)
        val half = (r * abs(1f - 2f * k)).coerceAtLeast(0.01f)
        val terminator = Rect(center.x - half, center.y - r, center.x + half, center.y + r)
        val lit = Path().apply {
            arcTo(disc, -90f, 180f, true)
            arcTo(terminator, 90f, if (k < 0.5f) -180f else 180f, false)
            close()
        }
        drawCircle(palette.moonDark, r, center)
        scale(scaleX = if (waxing != southern) 1f else -1f, scaleY = 1f, pivot = center) {
            drawPath(lit, palette.moonLit)
        }
        drawCircle(palette.line, r, center, style = Stroke(1.dp.toPx()))
    }
}

/** 罗盘：上北右东，箭头指向方位角。 */
@Composable
fun CompassArrow(azimuthDeg: Double, aboveHorizon: Boolean, diameter: Dp = 76.dp) {
    val palette = LocalAstroPalette.current
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.size(diameter)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f - 1.dp.toPx()
        drawCircle(palette.lineDim, r, center, style = Stroke(1.dp.toPx()))
        val label = TextStyle(color = palette.text, fontSize = 9.sp)
        listOf("北", "东", "南", "西").forEachIndexed { i, name ->
            centeredText(measurer, name, polar(center, r * 0.78f, i * 90.0), label)
        }
        val color: Color = if (aboveHorizon) palette.accent else palette.lineDim
        rotate(azimuthDeg.toFloat(), center) {
            val arrow = Path().apply {
                moveTo(center.x, center.y - r * 0.6f)
                lineTo(center.x + r * 0.18f, center.y + r * 0.25f)
                lineTo(center.x, center.y + r * 0.1f)
                lineTo(center.x - r * 0.18f, center.y + r * 0.25f)
                close()
            }
            drawPath(arrow, color)
        }
    }
}

/** 底部导航图标（0=准星，1=月牙，2=光圈）。 */
@Composable
fun TabIcon(index: Int, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f - 2.dp.toPx()
        val stroke = Stroke(1.8.dp.toPx())
        when (index) {
            0 -> {
                drawCircle(color, r * 0.7f, c, style = stroke)
                drawLine(color, Offset(c.x - r, c.y), Offset(c.x + r, c.y), stroke.width)
                drawLine(color, Offset(c.x, c.y - r), Offset(c.x, c.y + r), stroke.width)
            }
            1 -> {
                val moon = Path().apply {
                    arcTo(Rect(center = c, radius = r), -90f, 180f, true)
                    arcTo(Rect(c.x - r * 0.4f, c.y - r, c.x + r * 0.4f, c.y + r), 90f, -180f, false)
                    close()
                }
                drawPath(moon, color)
            }
            else -> {
                drawCircle(color, r, c, style = stroke)
                for (i in 0 until 6) {
                    drawLine(color, polar(c, r, i * 60.0), polar(c, r * 0.45f, i * 60.0 + 70.0), stroke.width)
                }
            }
        }
    }
}
