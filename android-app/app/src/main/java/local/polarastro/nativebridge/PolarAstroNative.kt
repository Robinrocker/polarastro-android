package local.polarastro.nativebridge

/** JNI 桥接，签名与数组布局见 ../../CONTRACT.md。 */
object PolarAstroNative {
    /** 库缺失时为 false；此处吞掉异常，避免类初始化失败导致崩溃。 */
    val isLibraryLoaded: Boolean = try {
        System.loadLibrary("polarastro_core")
        true
    } catch (e: UnsatisfiedLinkError) {
        false
    } catch (e: SecurityException) {
        false
    }

    external fun computePolarAlign(
        epochMillis: Long,
        latDeg: Double,
        lonDeg: Double,
        invertedView: Boolean
    ): DoubleArray

    external fun computeEphemeris(
        epochMillis: Long,
        latDeg: Double,
        lonDeg: Double
    ): DoubleArray

    external fun computeAstroPhoto(
        focalMm: Double,
        apertureF: Double,
        sensorWidthMm: Double,
        sensorHeightMm: Double,
        pixelPitchUm: Double,
        declDeg: Double
    ): DoubleArray
}
