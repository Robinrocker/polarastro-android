package local.polarastro.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import local.polarastro.location.LocationHelper

data class Site(val name: String, val lat: Double, val lon: Double)

val PresetSites = listOf(
    Site("北京", 39.9042, 116.4074),
    Site("上海", 31.2304, 121.4737),
    Site("青岛", 36.0671, 120.3826),
    Site("拉萨", 29.6520, 91.1721)
)

const val SITE_MANUAL = "手动"
const val SITE_GPS = "GPS"
const val SITE_GPS_CACHED = "GPS缓存"

@Composable
fun LocationBar(site: Site, onSite: (Site) -> Unit) {
    val context = LocalContext.current
    val currentOnSite by rememberUpdatedState(onSite)
    var status by remember { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var showManual by rememberSaveable { mutableStateOf(false) }
    val cancel = remember { mutableStateOf({}) }

    fun abortLocating() {
        cancel.value()
        locating = false
        status = null
    }

    fun locate() {
        cancel.value()
        locating = true
        status = "定位中…（最长 20 秒）"
        cancel.value = LocationHelper.requestOnce(context) { location, cached ->
            locating = false
            if (location == null) {
                status = "定位失败，请检查系统定位开关，或使用手动经纬度"
            } else {
                status = if (cached) "使用系统缓存位置，可能已过时" else null
                currentOnSite(
                    Site(if (cached) SITE_GPS_CACHED else SITE_GPS, location.latitude, location.longitude)
                )
            }
        }
    }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) locate() else status = "未授予定位权限，可继续使用预设城市或手动经纬度"
    }

    DisposableEffect(Unit) { onDispose { cancel.value() } }

    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PresetSites.forEach { preset ->
                FilterChip(
                    selected = site.name == preset.name,
                    onClick = {
                        abortLocating()
                        onSite(preset)
                    },
                    label = { Text(preset.name) }
                )
            }
            FilterChip(
                selected = site.name == SITE_MANUAL,
                onClick = {
                    abortLocating()
                    showManual = true
                },
                label = { Text(SITE_MANUAL) }
            )
            FilterChip(
                selected = site.name == SITE_GPS || site.name == SITE_GPS_CACHED,
                onClick = {
                    if (!locating) {
                        if (LocationHelper.hasPermission(context)) locate()
                        else launcher.launch(LocationHelper.permissions)
                    }
                },
                label = { Text("定位") }
            )
        }
        val coords = fmt(
            "%s  %.4f°%s  %.4f°%s",
            site.name,
            kotlin.math.abs(site.lat), if (site.lat >= 0) "N" else "S",
            kotlin.math.abs(site.lon), if (site.lon >= 0) "E" else "W"
        )
        Text(
            status ?: coords,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showManual) {
        ManualDialog(
            site = site,
            onDismiss = { showManual = false },
            onConfirm = { lat, lon ->
                showManual = false
                onSite(Site(SITE_MANUAL, lat, lon))
            }
        )
    }
}

@Composable
private fun ManualDialog(site: Site, onDismiss: () -> Unit, onConfirm: (Double, Double) -> Unit) {
    var latText by rememberSaveable { mutableStateOf(fmt("%.4f", site.lat)) }
    var lonText by rememberSaveable { mutableStateOf(fmt("%.4f", site.lon)) }
    val lat = latText.trim().toDoubleOrNull()?.takeIf { it in -90.0..90.0 }
    val lon = lonText.trim().toDoubleOrNull()?.takeIf { it in -180.0..180.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动经纬度") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 使用文本键盘：部分数字键盘没有负号。
                val keyboard = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("纬度（北正南负，-90..90）") },
                    isError = lat == null,
                    singleLine = true,
                    keyboardOptions = keyboard
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text("经度（东正西负，-180..180）") },
                    isError = lon == null,
                    singleLine = true,
                    keyboardOptions = keyboard
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = lat != null && lon != null,
                onClick = { if (lat != null && lon != null) onConfirm(lat, lon) }
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
