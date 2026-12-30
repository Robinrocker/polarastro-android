package local.polarastro.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

/** 手机以哪个方向作为「指向」。 */
enum class AimMode {
    /** 平贴赤道仪或平端手机：顶部（+Y）指向极点。 */
    MOUNT,

    /** 竖屏手持：后置摄像头方向（-Z）指向极点。 */
    CAMERA
}

/**
 * @param magAzDeg 磁方位角 0..360
 * @param altDeg 仰角 -90..90
 * @param lowAccuracy 系统报告磁场精度低，需要校准
 */
data class Attitude(val magAzDeg: Double, val altDeg: Double, val lowAccuracy: Boolean)

/** 偏差 = 目标 - 当前；正值表示应向右转 / 抬高。 */
data class AimError(val azDiffDeg: Double, val altDiffDeg: Double) {
    val azAligned get() = abs(azDiffDeg) <= TOLERANCE_DEG
    val altAligned get() = abs(altDiffDeg) <= TOLERANCE_DEG

    companion object {
        const val TOLERANCE_DEG = 3.0

        fun of(attitude: Attitude, declinationDeg: Double, targetAzDeg: Double, targetAltDeg: Double) =
            AimError(
                azDiffDeg = (targetAzDeg - (attitude.magAzDeg + declinationDeg) + 180.0).mod(360.0) - 180.0,
                altDiffDeg = targetAltDeg - attitude.altDeg
            )
    }
}

/** 优先旋转矢量；缺失时回退加速度计 + 磁力计。 */
class CompassAssist(
    context: Context,
    private val mode: AimMode,
    private val onAttitude: (Attitude) -> Unit
) : SensorEventListener {
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotationVector = manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelerometer = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetometer = manager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val rotation = FloatArray(9)
    private val remapped = FloatArray(9)
    private var gravity: FloatArray? = null
    private var geomagnetic: FloatArray? = null
    private var accuracy = SensorManager.SENSOR_STATUS_ACCURACY_HIGH

    /** 指向向量（东, 北, 天）的低通结果；对向量平滑可避免 0°/360° 跳变。 */
    private var smoothed: DoubleArray? = null

    /** @return 设备没有可用的传感器组合时返回 false。 */
    fun start(): Boolean {
        val m = manager ?: return false
        stop()
        if (rotationVector != null && register(m, rotationVector)) return true
        if (accelerometer != null && magnetometer != null &&
            register(m, accelerometer) && register(m, magnetometer)
        ) return true
        stop()
        return false
    }

    fun stop() {
        manager?.unregisterListener(this)
        gravity = null
        geomagnetic = null
        smoothed = null
    }

    private fun register(m: SensorManager, sensor: Sensor) =
        m.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                accuracy = event.accuracy
                // 部分机型返回超过 4 个分量。
                val values = if (event.values.size > 4) event.values.copyOf(4) else event.values
                SensorManager.getRotationMatrixFromVector(rotation, values)
                publish()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                gravity = event.values.copyOf()
                publishFromPair()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                accuracy = event.accuracy
                geomagnetic = event.values.copyOf()
                publishFromPair()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, newAccuracy: Int) {
        if (sensor.type != Sensor.TYPE_ACCELEROMETER) accuracy = newAccuracy
    }

    private fun publishFromPair() {
        val g = gravity ?: return
        val field = geomagnetic ?: return
        if (SensorManager.getRotationMatrix(rotation, null, g, field)) publish()
    }

    private fun publish() {
        // 重映射后新的 +Y 轴即指向方向：CAMERA 模式下为设备 -Z。
        val axisY = if (mode == AimMode.CAMERA) SensorManager.AXIS_Z else SensorManager.AXIS_Y
        if (!SensorManager.remapCoordinateSystem(rotation, SensorManager.AXIS_X, axisY, remapped)) return

        val raw = doubleArrayOf(remapped[1].toDouble(), remapped[4].toDouble(), remapped[7].toDouble())
        if (raw.any { !it.isFinite() }) return
        val v = smoothed?.also { s -> for (i in 0..2) s[i] += ALPHA * (raw[i] - s[i]) }
            ?: raw.also { smoothed = it }
        val length = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
        if (length < 1e-6) return

        onAttitude(
            Attitude(
                magAzDeg = Math.toDegrees(atan2(v[0], v[1])).mod(360.0),
                altDeg = Math.toDegrees(asin((v[2] / length).coerceIn(-1.0, 1.0))),
                lowAccuracy = accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW
            )
        )
    }

    private companion object {
        const val ALPHA = 0.18
    }
}
