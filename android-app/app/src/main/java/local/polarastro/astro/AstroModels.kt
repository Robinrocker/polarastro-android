package local.polarastro.astro

/** 以下 from() 中的下标即 CONTRACT.md 定义的数组布局。 */
data class PolarAlign(
    val lstHours: Double,
    val haHours: Double,
    val clockHours: Double,
    val reticleAngleDeg: Double,
    val altDeg: Double,
    val azDeg: Double,
    val polarDistanceArcmin: Double,
    val nextTransitMinutes: Double,
    val isSouthern: Boolean,
    val julianDay: Double
) {
    companion object {
        const val SIZE = 10
        fun from(a: DoubleArray) = PolarAlign(
            a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8] >= 0.5, a[9]
        )
    }
}

data class Ephemeris(
    val sunAltDeg: Double,
    val sunAzDeg: Double,
    val moonAltDeg: Double,
    val moonAzDeg: Double,
    val moonIllumPct: Double,
    val moonAgeDays: Double,
    val moonPhaseCode: Int,
    val galacticAltDeg: Double,
    val galacticAzDeg: Double,
    val skyDarknessCode: Int,
    val nextAstroDarkOffsetMin: Double,
    val nextAstroDawnOffsetMin: Double,
    val sunTransitAltDeg: Double,
    val moonDistanceKm: Double
) {
    companion object {
        const val SIZE = 14
        fun from(a: DoubleArray) = Ephemeris(
            a[0], a[1], a[2], a[3], a[4], a[5], a[6].toInt(),
            a[7], a[8], a[9].toInt(), a[10], a[11], a[12], a[13]
        )
    }
}

data class AstroPhoto(
    val npfSeconds: Double,
    val rule500Seconds: Double,
    val rule300Seconds: Double,
    val hyperfocalMeters: Double,
    val fovHorizDeg: Double,
    val fovVertDeg: Double,
    val imageScaleArcsecPx: Double,
    val cropFactor: Double
) {
    companion object {
        const val SIZE = 8
        fun from(a: DoubleArray) = AstroPhoto(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7])
    }
}
