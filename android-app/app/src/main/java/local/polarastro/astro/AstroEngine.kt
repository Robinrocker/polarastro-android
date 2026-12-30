package local.polarastro.astro

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import local.polarastro.nativebridge.PolarAstroNative

/**
 * 原生优先；库缺失、符号缺失或返回长度不符时整体降级为 Kotlin 演示计算。
 * 启动时对三个方法各探测一次，避免不同页面混用两套结果。
 */
object AstroEngine {
    var isNative by mutableStateOf(probe())
        private set

    private fun probe(): Boolean = PolarAstroNative.isLibraryLoaded && try {
        PolarAstroNative.computePolarAlign(0L, 0.0, 0.0, true).size == PolarAlign.SIZE &&
            PolarAstroNative.computeEphemeris(0L, 0.0, 0.0).size == Ephemeris.SIZE &&
            PolarAstroNative.computeAstroPhoto(24.0, 1.8, 36.0, 24.0, 5.95, 0.0).size == AstroPhoto.SIZE
    } catch (e: UnsatisfiedLinkError) {
        false
    } catch (e: RuntimeException) {
        false
    }

    private inline fun call(size: Int, native: () -> DoubleArray, mock: () -> DoubleArray): DoubleArray {
        if (isNative) {
            try {
                val result = native()
                if (result.size == size) return result
            } catch (e: UnsatisfiedLinkError) {
                // 降级
            } catch (e: RuntimeException) {
                // 降级
            }
            isNative = false
        }
        return mock()
    }

    fun polarAlign(epochMillis: Long, lat: Double, lon: Double, inverted: Boolean): PolarAlign =
        PolarAlign.from(
            call(
                PolarAlign.SIZE,
                { PolarAstroNative.computePolarAlign(epochMillis, lat, lon, inverted) },
                { MockAstro.polarAlign(epochMillis, lat, lon, inverted) }
            )
        )

    fun ephemeris(epochMillis: Long, lat: Double, lon: Double): Ephemeris =
        Ephemeris.from(
            call(
                Ephemeris.SIZE,
                { PolarAstroNative.computeEphemeris(epochMillis, lat, lon) },
                { MockAstro.ephemeris(epochMillis, lat, lon) }
            )
        )

    fun astroPhoto(
        focal: Double,
        aperture: Double,
        width: Double,
        height: Double,
        pitch: Double,
        decl: Double
    ): AstroPhoto =
        AstroPhoto.from(
            call(
                AstroPhoto.SIZE,
                { PolarAstroNative.computeAstroPhoto(focal, aperture, width, height, pitch, decl) },
                { MockAstro.astroPhoto(focal, aperture, width, height, pitch, decl) }
            )
        )
}
