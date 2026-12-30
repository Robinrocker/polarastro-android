package local.polarastro.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import local.polarastro.astro.AstroEngine
import local.polarastro.ui.components.LocationBar
import local.polarastro.ui.components.PresetSites
import local.polarastro.ui.components.Site
import local.polarastro.ui.components.TabIcon
import local.polarastro.ui.screens.AstroCalcScreen
import local.polarastro.ui.screens.EphemerisScreen
import local.polarastro.ui.screens.PolarAlignScreen
import local.polarastro.ui.theme.PolarAstroTheme

private val Tabs = listOf("极轴校准", "日月银河", "星空计算")

@Composable
fun PolarAstroApp(onNightModeChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("polarastro", Context.MODE_PRIVATE) }

    var nightRed by remember { mutableStateOf(prefs.getBoolean("nightRed", true)) }
    var inverted by remember { mutableStateOf(prefs.getBoolean("inverted", true)) }
    var site by remember {
        val fallback = PresetSites.first()
        val name = prefs.getString("siteName", null)
        mutableStateOf(
            if (name == null) fallback
            else Site(
                name,
                Double.fromBits(prefs.getLong("siteLat", fallback.lat.toBits())),
                Double.fromBits(prefs.getLong("siteLon", fallback.lon.toBits()))
            )
        )
    }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(nightRed) { onNightModeChanged(nightRed) }

    // 每秒刷新；退到后台时暂停。
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000L - now % 1000L)
            }
        }
    }

    PolarAstroTheme(nightRed) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Column(
                    Modifier.fillMaxWidth().statusBarsPadding().displayCutoutPadding().padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "PolarAstro",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        EngineBadge()
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                nightRed = !nightRed
                                prefs.edit().putBoolean("nightRed", nightRed).apply()
                            }
                        ) { Text(if (nightRed) "暗夜红光" else "深空青金") }
                    }
                    LocationBar(site) {
                        site = it
                        prefs.edit()
                            .putString("siteName", it.name)
                            .putLong("siteLat", it.lat.toBits())
                            .putLong("siteLon", it.lon.toBits())
                            .apply()
                    }
                }
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Tabs.forEachIndexed { i, title ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = {
                                TabIcon(
                                    i,
                                    if (tab == i) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            label = { Text(title) }
                        )
                    }
                }
            }
        ) { padding ->
            val holder = rememberSaveableStateHolder()
            holder.SaveableStateProvider(tab) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    when (tab) {
                        0 -> PolarAlignScreen(now, site, inverted) {
                            inverted = it
                            prefs.edit().putBoolean("inverted", it).apply()
                        }
                        1 -> EphemerisScreen(now, site)
                        else -> AstroCalcScreen()
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineBadge() {
    val native = AstroEngine.isNative
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Text(
            if (native) "Native Astro" else "Demo Mode",
            Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}
