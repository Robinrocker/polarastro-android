package local.polarastro.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import local.polarastro.astro.AstroEngine
import local.polarastro.ui.components.AstroCard
import local.polarastro.ui.components.MetricRow
import local.polarastro.ui.components.fmt
import kotlin.math.roundToInt

private data class Body(val name: String, val width: Double, val height: Double, val pitch: Double)

private val Bodies = listOf(
    Body("全画幅 45MP", 36.0, 24.0, 4.35),
    Body("全画幅 24MP", 36.0, 24.0, 5.95),
    Body("APS-C 24MP", 23.5, 15.7, 3.92),
    Body("M43 20MP", 17.3, 13.0, 3.33)
)

private val FocalPresets = listOf(14, 20, 24, 35, 50, 85, 135)
private val Apertures = listOf(1.2, 1.4, 1.8, 2.0, 2.8, 3.5, 4.0, 5.6, 8.0)

@Composable
fun AstroCalcScreen() {
    var bodyIndex by rememberSaveable { mutableIntStateOf(1) }
    var focal by rememberSaveable { mutableFloatStateOf(24f) }
    var apertureIndex by rememberSaveable { mutableIntStateOf(2) }
    var decl by rememberSaveable { mutableFloatStateOf(0f) }

    val body = Bodies[bodyIndex]
    val focalMm = focal.roundToInt()
    val aperture = Apertures[apertureIndex]
    val declDeg = decl.roundToInt()
    val result = AstroEngine.astroPhoto(
        focalMm.toDouble(), aperture, body.width, body.height, body.pitch, declDeg.toDouble()
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AstroCard {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("NPF 最长曝光", style = MaterialTheme.typography.labelLarge)
                Text(
                    fmt("%.1f s", result.npfSeconds),
                    fontSize = 56.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            MetricRow(
                "500 法则" to fmt("%.1f s", result.rule500Seconds),
                "300 法则" to fmt("%.1f s", result.rule300Seconds)
            )
            MetricRow(
                "超焦距" to fmt("%.2f m", result.hyperfocalMeters),
                "像元解析度" to fmt("%.2f″/px", result.imageScaleArcsecPx)
            )
            MetricRow(
                "视场角 水平×垂直" to fmt("%.1f°×%.1f°", result.fovHorizDeg, result.fovVertDeg),
                "裁切系数" to fmt("%.2f×", result.cropFactor)
            )
        }

        AstroCard {
            Text("机身画幅", style = MaterialTheme.typography.titleSmall)
            ChipRow {
                Bodies.forEachIndexed { i, item ->
                    FilterChip(selected = i == bodyIndex, onClick = { bodyIndex = i }, label = { Text(item.name) })
                }
            }

            Text("焦距 $focalMm mm", style = MaterialTheme.typography.titleSmall)
            Slider(value = focal, onValueChange = { focal = it }, valueRange = 8f..200f)
            ChipRow {
                FocalPresets.forEach { preset ->
                    FilterChip(
                        selected = focalMm == preset,
                        onClick = { focal = preset.toFloat() },
                        label = { Text("$preset") }
                    )
                }
            }

            Text("光圈 f/$aperture", style = MaterialTheme.typography.titleSmall)
            Slider(
                value = apertureIndex.toFloat(),
                onValueChange = { apertureIndex = it.roundToInt() },
                valueRange = 0f..(Apertures.size - 1).toFloat(),
                steps = Apertures.size - 2
            )

            Text("拍摄天区赤纬 $declDeg°（0° 最严格）", style = MaterialTheme.typography.titleSmall)
            Slider(value = decl, onValueChange = { decl = it }, valueRange = -90f..90f)
        }
    }
}

@Composable
private fun ChipRow(content: @Composable () -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}
