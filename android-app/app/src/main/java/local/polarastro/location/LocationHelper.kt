package local.polarastro.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper

/** 原生 LocationManager 单次定位（不依赖 GMS）。回调均在主线程。 */
object LocationHelper {
    private const val TIMEOUT_MS = 20_000L

    val permissions = arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION
    )

    private fun granted(context: Context, permission: String) =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    fun hasPermission(context: Context) = permissions.any { granted(context, it) }

    /**
     * @param onResult location 为 null 表示失败；cached=true 表示使用了系统缓存位置。
     * @return 取消函数。
     */
    @SuppressLint("MissingPermission")
    fun requestOnce(context: Context, onResult: (location: Location?, cached: Boolean) -> Unit): () -> Unit {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (manager == null || !hasPermission(context)) {
            onResult(null, false)
            return {}
        }
        // Android 12 以下，仅有粗略权限时访问 GPS provider 会抛 SecurityException。
        val gpsAllowed = Build.VERSION.SDK_INT >= 31 ||
            granted(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val providers = manager.getProviders(true).filter {
            it != LocationManager.PASSIVE_PROVIDER && (it != LocationManager.GPS_PROVIDER || gpsAllowed)
        }

        val handler = Handler(Looper.getMainLooper())
        val cancellers = mutableListOf<() -> Unit>()
        var done = false
        var pending = providers.size

        fun stop() {
            done = true
            handler.removeCallbacksAndMessages(null)
            cancellers.forEach { it() }
            cancellers.clear()
        }

        fun lastKnown(): Location? = manager.getProviders(true).mapNotNull {
            try {
                manager.getLastKnownLocation(it)
            } catch (e: SecurityException) {
                null
            }
        }.maxByOrNull { it.time }

        fun deliver(location: Location?) {
            if (done) return
            if (location != null) {
                stop()
                onResult(location, false)
            } else if (--pending <= 0) {
                stop()
                val cached = lastKnown()
                onResult(cached, cached != null)
            }
        }

        fun request(provider: String) {
            if (Build.VERSION.SDK_INT >= 30) {
                val signal = CancellationSignal()
                cancellers.add { signal.cancel() }
                manager.getCurrentLocation(provider, signal, context.mainExecutor) { deliver(it) }
            } else {
                val listener = object : LocationListener {
                    override fun onLocationChanged(location: Location) = deliver(location)
                    // API 29 上以下方法没有默认实现，必须覆写。
                    override fun onProviderEnabled(provider: String) = Unit
                    override fun onProviderDisabled(provider: String) = Unit

                    @Deprecated("Deprecated in Java")
                    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
                }
                cancellers.add { manager.removeUpdates(listener) }
                @Suppress("DEPRECATION")
                manager.requestSingleUpdate(provider, listener, Looper.getMainLooper())
            }
        }

        if (providers.isEmpty()) {
            val cached = lastKnown()
            onResult(cached, cached != null)
            return {}
        }
        handler.postDelayed({
            if (!done) {
                stop()
                val cached = lastKnown()
                onResult(cached, cached != null)
            }
        }, TIMEOUT_MS)
        for (provider in providers) {
            if (done) break
            try {
                request(provider)
            } catch (e: SecurityException) {
                deliver(null)
            } catch (e: IllegalArgumentException) {
                deliver(null)
            }
        }
        return { stop() }
    }
}
