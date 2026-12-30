use crate::astro::*;
use jni_sys::{jboolean, jdouble, jdoubleArray, jlong, jobject, JNIEnv};
use std::ptr::null_mut;

// The VM supplies a thread-local JNIEnv. Leave allocation exceptions pending.
unsafe fn array<const N: usize>(env: *mut JNIEnv, values: [f64; N]) -> jdoubleArray {
    let Some(api) = env.as_ref().and_then(|p| p.as_ref()) else {
        return null_mut();
    };
    let (Some(new), Some(set)) = (api.NewDoubleArray, api.SetDoubleArrayRegion) else {
        return null_mut();
    };
    let result = new(env, N as i32);
    if !result.is_null() {
        set(env, result, 0, N as i32, values.as_ptr());
    }
    result
}

#[no_mangle]
pub unsafe extern "system" fn Java_local_polarastro_nativebridge_PolarAstroNative_computePolarAlign(
    env: *mut JNIEnv,
    _this: jobject,
    ms: jlong,
    lat: jdouble,
    lon: jdouble,
    inverted: jboolean,
) -> jdoubleArray {
    array(env, compute_polar_align(ms, lat, lon, inverted != 0))
}
#[no_mangle]
pub unsafe extern "system" fn Java_local_polarastro_nativebridge_PolarAstroNative_computeEphemeris(
    env: *mut JNIEnv,
    _this: jobject,
    ms: jlong,
    lat: jdouble,
    lon: jdouble,
) -> jdoubleArray {
    array(env, compute_ephemeris(ms, lat, lon))
}
#[no_mangle]
pub unsafe extern "system" fn Java_local_polarastro_nativebridge_PolarAstroNative_computeAstroPhoto(
    env: *mut JNIEnv,
    _this: jobject,
    f: jdouble,
    n: jdouble,
    w: jdouble,
    h: jdouble,
    p: jdouble,
    dec: jdouble,
) -> jdoubleArray {
    array(env, compute_astro_photo(f, n, w, h, p, dec))
}
