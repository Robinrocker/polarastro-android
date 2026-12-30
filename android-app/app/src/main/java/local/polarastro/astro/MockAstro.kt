package local.polarastro.astro

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * 缺 .so 时的演示计算（低精度星历，仅供界面验证，不作为验收基准）。
 * 返回数组布局与 JNI 契约一致。
 */
internal object MockAstro {
    private const val RAD = PI / 180.0
    private const val SIDEREAL_TO_SOLAR = 0.9972695663
    private const val SYNODIC = 29.530589

    private class Equatorial(val raDeg: Double, val decDeg: Double)
    private class Horizontal(val altDeg: Double, val azDeg: Double)
    private class Moon(val eq: Equatorial, val eclLon: Double, val eclLat: Double, val parallax: Double)

    private fun wrap(value: Double, period: Double): Double = ((value % period) + period) % period
    private fun sind(d: Double) = sin(d * RAD)
    private fun cosd(d: Double) = cos(d * RAD)

    private fun julianDay(epochMillis: Long) = epochMillis / 86_400_000.0 + 2440587.5
    private fun daysJ2000(epochMillis: Long) = julianDay(epochMillis) - 2451545.0

    private fun lstDeg(d: Double, lon: Double) = wrap(280.46061837 + 360.98564736629 * d + lon, 360.0)

    /** IAU 1976 岁差：J2000 坐标换算到观测历元。 */
    private fun precess(ra0: Double, dec0: Double, d: Double): Equatorial {
        val t = d / 36525.0
        val zeta = (2306.2181 * t + 0.30188 * t * t + 0.017998 * t * t * t) / 3600.0
        val z = (2306.2181 * t + 1.09468 * t * t + 0.018203 * t * t * t) / 3600.0
        val theta = (2004.3109 * t - 0.42665 * t * t - 0.041833 * t * t * t) / 3600.0
        val a = cosd(dec0) * sind(ra0 + zeta)
        val b = cosd(theta) * cosd(dec0) * cosd(ra0 + zeta) - sind(theta) * sind(dec0)
        val c = sind(theta) * cosd(dec0) * cosd(ra0 + zeta) + cosd(theta) * sind(dec0)
        // 近极点时 asin 精度差，改用 acos。
        val dec = if (abs(c) > 0.99) {
            (if (c > 0) 1.0 else -1.0) * acos(hypot(a, b).coerceAtMost(1.0)) / RAD
        } else {
            asin(c) / RAD
        }
        return Equatorial(wrap(atan2(a, b) / RAD + z, 360.0), dec)
    }

    private fun horizontal(eq: Equatorial, lst: Double, lat: Double): Horizontal {
        val h = lst - eq.raDeg
        val sinAlt = sind(lat) * sind(eq.decDeg) + cosd(lat) * cosd(eq.decDeg) * cosd(h)
        val az = atan2(
            -cosd(eq.decDeg) * sind(h),
            sind(eq.decDeg) * cosd(lat) - cosd(eq.decDeg) * cosd(h) * sind(lat)
        ) / RAD
        return Horizontal(asin(sinAlt.coerceIn(-1.0, 1.0)) / RAD, wrap(az, 360.0))
    }

    private fun eclipticToEquatorial(lambda: Double, beta: Double, d: Double): Equatorial {
        val eps = 23.439 - 0.0000004 * d
        val ra = atan2(sind(lambda) * cosd(eps) - sind(beta) / cosd(beta) * sind(eps), cosd(lambda)) / RAD
        val dec = asin(sind(beta) * cosd(eps) + cosd(beta) * sind(eps) * sind(lambda)) / RAD
        return Equatorial(wrap(ra, 360.0), dec)
    }

    private fun sunLongitude(d: Double): Double {
        val g = 357.528 + 0.9856003 * d
        return wrap(280.460 + 0.9856474 * d + 1.915 * sind(g) + 0.020 * sind(2 * g), 360.0)
    }

    private fun moon(d: Double): Moon {
        val t = d / 36525.0
        val lambda = 218.32 + 481267.881 * t +
            6.29 * sind(135.0 + 477198.87 * t) - 1.27 * sind(259.3 - 413335.36 * t) +
            0.66 * sind(235.7 + 890534.22 * t) + 0.21 * sind(269.9 + 954397.74 * t) -
            0.19 * sind(357.5 + 35999.05 * t) - 0.11 * sind(186.5 + 966404.03 * t)
        val beta = 5.13 * sind(93.3 + 483202.02 * t) + 0.28 * sind(228.2 + 960400.89 * t) -
            0.28 * sind(318.3 + 6003.15 * t) - 0.17 * sind(217.6 - 407332.21 * t)
        val parallax = 0.9508 + 0.0518 * cosd(135.0 + 477198.87 * t) +
            0.0095 * cosd(259.3 - 413335.36 * t) + 0.0078 * cosd(235.7 + 890534.22 * t) +
            0.0028 * cosd(269.9 + 954397.74 * t)
        return Moon(eclipticToEquatorial(lambda, beta, d), wrap(lambda, 360.0), beta, parallax)
    }

    private fun sunAlt(epochMillis: Long, lat: Double, lon: Double): Double {
        val d = daysJ2000(epochMillis)
        return horizontal(eclipticToEquatorial(sunLongitude(d), 0.0, d), lstDeg(d, lon), lat).altDeg
    }

    /** 48 小时内太阳穿越 -18° 的下一时刻（分钟），无则 -1。 */
    private fun nextCrossing(now: Long, lat: Double, lon: Double, rising: Boolean): Double {
        val step = 10
        var previous = sunAlt(now, lat, lon) + 18.0
        var minute = step
        while (minute <= 48 * 60) {
            val current = sunAlt(now + minute * 60_000L, lat, lon) + 18.0
            val crossed = if (rising) previous < 0 && current >= 0 else previous >= 0 && current < 0
            if (crossed) {
                return minute - step + step * previous / (previous - current)
            }
            previous = current
            minute += step
        }
        return -1.0
    }

    fun polarAlign(epochMillis: Long, lat: Double, lon: Double, inverted: Boolean): DoubleArray {
        val d = daysJ2000(epochMillis)
        val south = lat < 0
        val star = if (south) precess(317.1950, -88.9564, d) else precess(37.9546, 89.2641, d)
        val lst = lstDeg(d, lon)
        val ha = wrap(lst - star.raDeg, 360.0)
        // 正像：上中天在 12 点；北天极周日运动逆时针，南天极顺时针。倒像再转 180°。
        val upright = if (south) ha else -ha
        val angle = wrap(upright + if (inverted) 180.0 else 0.0, 360.0)
        val pos = horizontal(star, lst, lat)
        return doubleArrayOf(
            lst / 15.0,
            ha / 15.0,
            angle / 30.0,
            angle,
            pos.altDeg,
            pos.azDeg,
            (90.0 - abs(star.decDeg)) * 60.0,
            wrap(360.0 - ha, 360.0) / 15.0 * 60.0 * SIDEREAL_TO_SOLAR,
            if (south) 1.0 else 0.0,
            julianDay(epochMillis)
        )
    }

    fun ephemeris(epochMillis: Long, lat: Double, lon: Double): DoubleArray {
        val d = daysJ2000(epochMillis)
        val lst = lstDeg(d, lon)
        val sunLon = sunLongitude(d)
        val sunEq = eclipticToEquatorial(sunLon, 0.0, d)
        val sun = horizontal(sunEq, lst, lat)
        val moon = moon(d)
        val moonPos = horizontal(moon.eq, lst, lat)
        val elongation = wrap(moon.eclLon - sunLon, 360.0)
        val illum = (1.0 - cosd(moon.eclLat) * cosd(elongation)) / 2.0 * 100.0
        val galactic = horizontal(precess(266.4168, -29.0078, d), lst, lat)
        val skyCode = when {
            sun.altDeg > 0 -> 0
            sun.altDeg > -6 -> 1
            sun.altDeg > -12 -> 2
            sun.altDeg > -18 -> 3
            else -> 4
        }
        return doubleArrayOf(
            sun.altDeg,
            sun.azDeg,
            moonPos.altDeg - moon.parallax * cosd(moonPos.altDeg),
            moonPos.azDeg,
            illum,
            elongation / 360.0 * SYNODIC,
            ((elongation / 45.0).roundToInt() % 8).toDouble(),
            galactic.altDeg,
            galactic.azDeg,
            skyCode.toDouble(),
            if (skyCode == 4) 0.0 else nextCrossing(epochMillis, lat, lon, rising = false),
            nextCrossing(epochMillis, lat, lon, rising = true),
            (90.0 - abs(lat - sunEq.decDeg)).coerceIn(-90.0, 90.0),
            6378.14 / sind(moon.parallax)
        )
    }

    fun astroPhoto(
        focal: Double,
        aperture: Double,
        width: Double,
        height: Double,
        pitch: Double,
        decl: Double
    ): DoubleArray {
        val f = focal.coerceAtLeast(1.0)
        val n = aperture.coerceAtLeast(0.5)
        val diagonal = hypot(width, height)
        val crop = hypot(36.0, 24.0) / diagonal
        val cosDecl = cosd(decl).coerceAtLeast(0.05)
        val coc = diagonal / 1500.0
        return doubleArrayOf(
            (35.0 * n + 30.0 * pitch) / (f * cosDecl),
            500.0 / (f * crop),
            300.0 / (f * crop),
            (f * f / (n * coc) + f) / 1000.0,
            2.0 * atan(width / (2.0 * f)) / RAD,
            2.0 * atan(height / (2.0 * f)) / RAD,
            206.265 * pitch / f,
            crop
        )
    }
}
