//! Angles in degrees, east longitude positive. UTC approximates UT1 and TT.
//! Mean equator of date, geometric altitudes without atmospheric refraction.
const J2000: f64 = 2451545.0;
const RATE: f64 = 1.00273790935;
fn wrap(x: f64) -> f64 {
    x.rem_euclid(360.) % 360.
}
fn sin(x: f64) -> f64 {
    x.to_radians().sin()
}
fn cos(x: f64) -> f64 {
    x.to_radians().cos()
}
fn atan(y: f64, x: f64) -> f64 {
    y.atan2(x).to_degrees()
}
fn bounded(x: f64, min: f64, max: f64, default: f64) -> f64 {
    if x.is_finite() {
        x.clamp(min, max)
    } else {
        default
    }
}
fn site(ms: i64, lat: f64, lon: f64) -> (f64, f64, f64) {
    (
        2440587.5 + ms as f64 / 86400000.,
        bounded(lat, -90., 90., 0.),
        bounded(lon, -180., 180., 0.),
    )
}
fn centuries(jd: f64) -> f64 {
    (jd - J2000) / 36525.
}
fn lst(jd: f64, lon: f64) -> f64 {
    let t = centuries(jd);
    wrap(
        280.46061837 + 360.98564736629 * (jd - J2000) + t * t * (0.000387933 - t / 38710000.) + lon,
    )
}
#[derive(Clone, Copy)]
struct Eq {
    ra: f64,
    dec: f64,
}
impl Eq {
    // Meeus ch.21, J2000 starting epoch. atan2 retains precision near the poles.
    fn precess(self, jd: f64) -> Self {
        let t = centuries(jd);
        let zeta = t * (2306.2181 + t * (0.30188 + 0.017998 * t)) / 3600.;
        let z = t * (2306.2181 + t * (1.09468 + 0.018203 * t)) / 3600.;
        let theta = t * (2004.3109 - t * (0.42665 + 0.041833 * t)) / 3600.;
        let a = cos(self.dec) * sin(self.ra + zeta);
        let x = cos(self.dec) * cos(self.ra + zeta);
        let b = cos(theta) * x - sin(theta) * sin(self.dec);
        let c = sin(theta) * x + cos(theta) * sin(self.dec);
        Self {
            ra: wrap(atan(a, b) + z),
            dec: atan(c, a.hypot(b)),
        }
    }
    fn horizon(self, sidereal: f64, lat: f64) -> (f64, f64) {
        let ha = sidereal - self.ra;
        let east = -cos(self.dec) * sin(ha);
        let x = cos(self.dec) * cos(ha);
        let north = sin(self.dec) * cos(lat) - x * sin(lat);
        let up = sin(self.dec) * sin(lat) + x * cos(lat);
        (atan(up, east.hypot(north)), wrap(atan(east, north)))
    }
}
const POLARIS: Eq = Eq {
    ra: 15. * (2. + 31. / 60. + 49.09 / 3600.),
    dec: 89. + 15. / 60. + 50.8 / 3600.,
};
const SIGMA: Eq = Eq {
    ra: 15. * (21. + 8. / 60. + 46.86357 / 3600.),
    dec: -(88. + 57. / 60. + 23.3983 / 3600.),
};
const SGR: Eq = Eq {
    ra: 15. * (17. + 45. / 60. + 40.04 / 3600.),
    dec: -(29. + 28.1 / 3600.),
};

pub fn compute_polar_align(ms: i64, lat: f64, lon: f64, inverted: bool) -> [f64; 10] {
    let (jd, lat, lon) = site(ms, lat, lon);
    let south = lat < 0.;
    let star = if south { SIGMA } else { POLARIS }.precess(jd);
    let sid = lst(jd, lon);
    let ha = wrap(sid - star.ra);
    // Facing north, west is left. Facing south, west is right.
    let angle = wrap((if south { ha } else { -ha }) + if inverted { 180. } else { 0. });
    let (alt, az) = star.horizon(sid, lat);
    [
        sid / 15.,
        ha / 15.,
        angle / 30.,
        angle,
        alt,
        az,
        (90. - star.dec.abs()) * 60.,
        (wrap(-ha) * 4. / RATE).min(1436.),
        south as u8 as f64,
        jd,
    ]
}

fn ecliptic(t: f64, l: f64, b: f64) -> Eq {
    let eps = 23.43929111 - t * (46.815 + t * (0.00059 - 0.001813 * t)) / 3600.;
    let x = cos(b) * cos(l);
    let y = cos(b) * sin(l) * cos(eps) - sin(b) * sin(eps);
    let z = cos(b) * sin(l) * sin(eps) + sin(b) * cos(eps);
    Eq {
        ra: wrap(atan(y, x)),
        dec: atan(z, x.hypot(y)),
    }
}
fn anomaly(t: f64) -> f64 {
    357.52911 + t * (35999.05029 - 0.0001537 * t)
}
fn sun(t: f64) -> f64 {
    let m = anomaly(t);
    wrap(
        280.46646
            + t * (36000.76983 + 0.0003032 * t)
            + (1.914602 - t * (0.004817 + 0.000014 * t)) * sin(m)
            + (0.019993 - 0.000101 * t) * sin(2. * m)
            + 0.000289 * sin(3. * m),
    )
}

// Truncated lunar periodic series (Meeus tables 47.A/B), degrees and km.
fn moon(t: f64) -> (f64, f64, f64) {
    let l = 218.3164477 + t * (481267.88123421 - 0.0015786 * t);
    let d = 2. * (297.8501921 + t * (445267.1114034 - 0.0018819 * t));
    let m = anomaly(t);
    let p = 134.9633964 + t * (477198.8675055 + 0.0087414 * t);
    let f = 93.272095 + t * (483202.0175233 - 0.0036539 * t);
    let e = 1. - 0.002516 * t - 0.0000074 * t * t;
    let lon =
        l + 6.288774 * sin(p) + 1.274027 * sin(d - p) + 0.658314 * sin(d) + 0.213618 * sin(2. * p)
            - 0.185116 * e * sin(m)
            - 0.114332 * sin(2. * f)
            + 0.058793 * sin(d - 2. * p)
            + 0.057066 * e * sin(d - m - p)
            + 0.053322 * sin(d + p)
            + 0.045758 * e * sin(d - m)
            - 0.040923 * e * sin(m - p)
            - 0.034720 * sin(d / 2.)
            - 0.030383 * e * sin(m + p)
            + 0.015327 * sin(d - 2. * f)
            - 0.012528 * sin(p + 2. * f)
            + 0.010980 * sin(p - 2. * f)
            + 0.010675 * sin(2. * d - p)
            + 0.010034 * sin(3. * p)
            + 0.008548 * sin(2. * d - 2. * p);
    let lat = 5.128122 * sin(f)
        + 0.280602 * sin(p + f)
        + 0.277693 * sin(p - f)
        + 0.173237 * sin(d - f)
        + 0.055413 * sin(d - p + f)
        + 0.046271 * sin(d - p - f)
        + 0.032573 * sin(d + f)
        + 0.017198 * sin(2. * p + f)
        + 0.009266 * sin(d + p - f)
        + 0.008822 * sin(2. * p - f)
        + 0.008216 * e * sin(d - m - f)
        + 0.004324 * sin(d - 2. * p - f);
    let km = 385000.56
        - 20905.355 * cos(p)
        - 3699.111 * cos(d - p)
        - 2955.968 * cos(d)
        - 569.925 * cos(2. * p)
        + 48.888 * e * cos(m)
        - 3.149 * cos(2. * f)
        + 246.158 * cos(d - 2. * p)
        - 152.138 * e * cos(d - m - p)
        - 170.733 * cos(d + p)
        - 204.586 * e * cos(d - m)
        - 129.620 * e * cos(m - p)
        + 108.743 * cos(d / 2.)
        + 104.755 * e * cos(m + p)
        + 79.661 * cos(p - 2. * f)
        - 34.782 * cos(2. * d - p)
        - 23.210 * cos(3. * p);
    (wrap(lon), lat, bounded(km, 330000., 420000., 385000.))
}

fn solar_alt(jd: f64, lat: f64, lon: f64) -> f64 {
    let t = centuries(jd);
    ecliptic(t, sun(t), 0.).horizon(lst(jd, lon), lat).0
}
fn night(jd: f64, lat: f64, lon: f64, alt: f64) -> (f64, f64) {
    let dark = |minutes: f64| solar_alt(jd + minutes / 1440., lat, lon) < -18.;
    let mut inside = alt < -18.;
    let mut start = if inside { 0. } else { -1. };
    let mut dawn = -1.;
    for i in (5..=1440).step_by(5) {
        let mut hi = i as f64;
        if dark(hi) != inside {
            let mut lo = hi - 5.;
            for _ in 0..18 {
                let mid = (lo + hi) / 2.;
                if dark(mid) == inside {
                    lo = mid
                } else {
                    hi = mid
                }
            }
            if inside {
                dawn = hi
            } else {
                start = hi
            }
            inside = !inside;
            if start >= 0. && dawn >= 0. {
                break;
            }
        }
    }
    (start, dawn)
}
// Local mean solar date (the API carries longitude but no civil time zone).
fn daily_max(jd: f64, lat: f64, lon: f64) -> f64 {
    let noon = (jd + lon / 360.).round() - lon / 360.;
    let alt = |offset: f64| solar_alt(noon + offset, lat, lon);
    let (mut lo, mut hi) = (-0.5, 0.5);
    for _ in 0..32 {
        let third = (hi - lo) / 3.;
        if alt(lo + third) < alt(hi - third) {
            lo += third
        } else {
            hi -= third
        }
    }
    alt((hi + lo) / 2.).max(alt(-0.5)).max(alt(0.5))
}
pub fn compute_ephemeris(ms: i64, lat: f64, lon: f64) -> [f64; 14] {
    let (jd, lat, lon) = site(ms, lat, lon);
    let sid = lst(jd, lon);
    let t = centuries(jd);
    let sol = sun(t);
    let (sa, sz) = ecliptic(t, sol, 0.).horizon(sid, lat);
    let (l, b, km) = moon(t);
    let (geo, mz) = ecliptic(t, l, b).horizon(sid, lat);
    // Spherical observer at sea level, including lunar horizontal parallax.
    let ma = atan(sin(geo) - 6371. / km, cos(geo));
    let delta = wrap(l - sol);
    let elong = cos(b) * cos(delta);
    let ratio = km / 149597870.7;
    let illum = 50. * (1. + (ratio - elong) / (1. + ratio * ratio - 2. * ratio * elong).sqrt());
    let (ga, gz) = SGR.precess(jd).horizon(sid, lat);
    let code = if sa > 0. {
        0.
    } else if sa >= -6. {
        1.
    } else if sa >= -12. {
        2.
    } else if sa >= -18. {
        3.
    } else {
        4.
    };
    let (start, dawn) = night(jd, lat, lon, sa);
    [
        sa,
        sz,
        ma,
        mz,
        illum.clamp(0., 100.),
        delta / 360. * 29.53,
        (delta / 45.).round() % 8.,
        ga,
        gz,
        code,
        start,
        dawn,
        daily_max(jd, lat, lon),
        km,
    ]
}

pub fn compute_astro_photo(
    focal: f64,
    aperture: f64,
    width: f64,
    height: f64,
    pitch: f64,
    decl: f64,
) -> [f64; 8] {
    let f = bounded(focal, 0.1, 100000., 24.);
    let n = bounded(aperture, 0.1, 256., 1.8);
    let w = bounded(width, 0.1, 1000., 36.);
    let h = bounded(height, 0.1, 1000., 24.);
    let p = bounded(pitch, 0.01, 1000., 4.35);
    let dec = bounded(decl, -90., 90., 0.);
    let crop = 36_f64.hypot(24.) / w.hypot(h);
    let coc = 0.03 / crop; // 0.03 mm circle of confusion at full frame
    [
        (35. * n + 30. * p) / f / cos(dec).max(0.1),
        500. / (f * crop),
        300. / (f * crop),
        (f * f / (n * coc) + f) / 1000.,
        2. * atan(w, 2. * f),
        2. * atan(h, 2. * f),
        206.265 * p / f,
        crop,
    ]
}

#[cfg(test)]
mod tests {
    use super::*;
    const EPOCH: i64 = 946728000000;
    const WINTER: i64 = 1798588800000;
    const SUMMER: i64 = 1782043200000;
    fn near(a: f64, b: f64, tol: f64) {
        assert!((a - b).abs() < tol, "{a} vs {b}");
    }
    #[test]
    fn j2000_greenwich_and_east() {
        let a = compute_polar_align(EPOCH, 40., 0., false);
        near(a[9], 2451545., 1e-9);
        near(a[0] * 15., 280.46061837, 1e-8);
        near(a[1], 16.167069, 1e-5);
        near(a[3], 117.4939233, 1e-5);
        near(a[2], a[3] / 30., 1e-10);
        near(a[7], 468.69, 0.1);
        near(
            compute_polar_align(EPOCH, 40., 120., false)[0] * 15.,
            40.46061837,
            1e-8,
        );
    }
    #[test]
    fn polar_geometry() {
        // 2020-01-01 UTC. Precession decreases this distance through the 2020s.
        let earlier = compute_polar_align(1577836800000, 40., 0., false);
        assert!((38.0..40.).contains(&earlier[6]));
        for (lat, star, west) in [(40., POLARIS, 270.), (-40., SIGMA, 90.)] {
            let lon = wrap(star.ra - lst(J2000, 0.) + 180.) - 180.;
            let top = compute_polar_align(EPOCH, lat, lon, false);
            near(wrap(top[3] + 180.), 180., 1e-7);
            near(top[4], 40. + top[6] / 60., 1e-7);
            let w = compute_polar_align(EPOCH, lat, wrap(lon + 270.) - 180., false);
            near(w[3], west, 1e-8);
            let a = compute_polar_align(WINTER, lat, 116.4, false);
            let b = compute_polar_align(WINTER, lat, 116.4, true);
            near(wrap(b[3] - a[3]), 180., 1e-8);
            assert_eq!(a[8], (lat < 0.) as u8 as f64);
            assert!(if lat > 0. {
                (37.4..37.6).contains(&a[6])
            } else {
                (60.0..75.).contains(&a[6])
            });
        }
    }
    #[test]
    fn lunar_phases_2024() {
        let new = compute_ephemeris(1712600460000, 0., 0.);
        let full = compute_ephemeris(1711350000000, 0., 0.);
        assert_eq!(new[6], 0.);
        assert!(new[4] < 0.1 && (new[5] < 0.1 || new[5] > 29.43));
        near(new[13], 359800., 500.);
        assert_eq!(full[6], 4.);
        assert!(full[4] > 99.9);
        near(full[5], 14.765, 0.1);
    }
    #[test]
    fn meeus_lunar_example_1992_april_12() {
        let (l, b, r) = moon(centuries(2448724.5));
        near(l, 133.162655, 0.05);
        near(b, -3.229126, 0.03);
        near(r, 368409.7, 120.);
    }
    #[test]
    fn solstice_and_polar_limits() {
        let day = compute_ephemeris(SUMMER, 80., 0.);
        assert_eq!(&day[9..12], &[0., -1., -1.]);
        near(day[12], 33.44, 0.05);
        let night = compute_ephemeris(SUMMER, -90., 0.);
        assert_eq!(&night[9..12], &[4., 0., -1.]);
    }
    #[test]
    fn crossings_at_greenwich() {
        let a = compute_ephemeris(EPOCH, 0., 0.);
        assert!(a[10] > 420. && a[10] < 460. && a[11] > 980. && a[11] < 1030.);
        for i in [10, 11] {
            near(solar_alt(J2000 + a[i] / 1440., 0., 0.), -18., 0.00001);
        }
    }
    #[test]
    fn optics() {
        let a = compute_astro_photo(24., 1.8, 36., 24., 4.35, 0.);
        for (x, y) in a.into_iter().zip([
            8.0625,
            500. / 24.,
            12.5,
            10.690666667,
            73.73979529,
            53.13010235,
            37.38553125,
            1.,
        ]) {
            near(x, y, 1e-7);
        }
        let b = compute_astro_photo(24., 1.8, 18., 12., 4.35, 60.);
        near(b[0], 2. * a[0], 1e-8);
        near(b[1], a[1] / 2., 1e-8);
        near(
            compute_astro_photo(24., 1.8, 36., 24., 4.35, 90.)[0],
            10. * a[0],
            1e-8,
        );
    }
    #[test]
    fn invalid_inputs_are_finite() {
        for x in [
            f64::NAN,
            f64::INFINITY,
            f64::NEG_INFINITY,
            f64::MAX,
            -1.,
            0.,
        ] {
            assert!(compute_astro_photo(x, x, x, x, x, x)
                .into_iter()
                .all(f64::is_finite));
            for ms in [i64::MIN, 0, i64::MAX] {
                assert!(compute_polar_align(ms, x, x, true)
                    .into_iter()
                    .all(f64::is_finite));
                assert!(compute_ephemeris(ms, x, x).into_iter().all(f64::is_finite));
            }
        }
    }
}
