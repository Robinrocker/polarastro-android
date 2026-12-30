# 02_PolarAstro 接口契约（Rust 天文星历核心 ↔ Kotlin/Compose 前端）

本项目是「手机软件 Rust 重写实验」第 2 站：**天文极轴校准与暗夜摄影仪（PolarAstro）**，用于替代手机上老旧的 App Inventor 版 `Polaralignment`，并融合高频离线星历与星空摄影计算。

## 目录分工
- 后端（Codex / Rust）：`rust-core/`（纯 Rust 天文星历/极轴/摄影计算引擎 + JNI 导出 `libpolarastro_core.so`）
- 前端（Claude / Android Compose）：`android-app/`（Jetpack Compose 暗夜红光/深空双主题 UI + 极轴镜表盘 Canvas + JNI 桥接）

## 包名与 JNI 桥接类
- Android 包名：`local.polarastro`
- Native 桥接单例：`local.polarastro.nativebridge.PolarAstroNative`
- 加载库名：`System.loadLibrary("polarastro_core")`

## JNI 方法签名（双方严格对齐）

```kotlin
package local.polarastro.nativebridge

object PolarAstroNative {
    /**
     * 计算极轴校准与北极星/南极星（Sigma Octantis）实时位置。
     * @param epochMillis UTC 毫秒时间戳
     * @param latDeg 纬度（度，北正南负，-90..90）
     * @param lonDeg 经度（度，东正西负，-180..180）
     * @param invertedView 极轴镜是否倒像（多数天文极轴镜为倒像 true；正像 false）
     * @return DoubleArray（固定长度 10）：
     *   [0] = lstHours        当地恒星时（0.0 .. 24.0 小时）
     *   [1] = polarisHaHours  北极星时角 HA（0.0 .. 24.0 小时）
     *   [2] = clockHours      极轴镜 12 小时表盘位置（0.0 .. 12.0，例如 3.5 表示 3 点 30 分）
     *   [3] = reticleAngleDeg 极轴镜绘制角度（度，0°=正上方 12 点钟，顺时针 0..360）
     *   [4] = polarisAltDeg   北极星地平高度角（度）
     *   [5] = polarisAzDeg    北极星方位角（度，0=北，90=东）
     *   [6] = polarDistanceArcmin 北极星距真天北极角距（角分，约 38–40'，含当前岁差）
     *   [7] = nextTransitMinutes  距离下一次北极星上中天的分钟数（0..1436）
     *   [8] = isSouthernHemisphere 0.0=北半球，1.0=南半球（南半球参考南极星 Sigma Octantis）
     *   [9] = julianDay       儒略日 JD
     */
    external fun computePolarAlign(
        epochMillis: Long,
        latDeg: Double,
        lonDeg: Double,
        invertedView: Boolean
    ): DoubleArray

    /**
     * 计算太阳、月亮与银河银心（Sgr A*）实时星历。
     * @return DoubleArray（固定长度 14）：
     *   [0] = sunAltDeg        太阳高度角（度）
     *   [1] = sunAzDeg         太阳方位角（度，0=北，90=东）
     *   [2] = moonAltDeg       月亮高度角（度）
     *   [3] = moonAzDeg        月亮方位角（度）
     *   [4] = moonIllumPct     月相照度百分比（0.0 .. 100.0）
     *   [5] = moonAgeDays      月龄（0.0 .. 29.53 天）
     *   [6] = moonPhaseCode    月相阶段（0=新月,1=蛾眉,2=上弦,3=盈凸,4=满月,5=亏凸,6=下弦,7=残月）
     *   [7] = galacticAltDeg   银河银心(Sgr A*)高度角（度）
     *   [8] = galacticAzDeg    银河银心方位角（度）
     *   [9] = skyDarknessCode  天光状态（0=白天 alt>0, 1=民用昏影 -6..0, 2=航海昏影 -12..-6, 3=天文昏影 -18..-12, 4=全暗天文夜 <-18）
     *   [10] = nextAstroDarkOffsetMin   距下次天文夜开始(太阳=-18°)分钟数，已在天文夜返回 0.0，极昼/无天文夜返回 -1.0
     *   [11] = nextAstroDawnOffsetMin   距下次天文晨光(太阳升过-18°)分钟数，无则返回 -1.0
     *   [12] = sunTransitAltDeg         当日太阳最高仰角（度）
     *   [13] = moonDistanceKm           地月估算距离（公里）
     */
    external fun computeEphemeris(
        epochMillis: Long,
        latDeg: Double,
        lonDeg: Double
    ): DoubleArray

    /**
     * 星空摄影参数计算（NPF 法则、500 法则、超焦距、视场角）。
     * @param focalMm 镜头焦距（mm，如 24.0）
     * @param apertureF 光圈值（F 数，如 1.8）
     * @param sensorWidthMm 传感器宽度（mm，全画幅 36.0，APS-C 23.5，M43 17.3）
     * @param sensorHeightMm 传感器高度（mm，全画幅 24.0）
     * @param pixelPitchUm 单像素间距（微米 µm，如全画幅 45MP 约 4.35，24MP 约 5.95）
     * @param declDeg 拍摄天区赤纬（度，默认 0.0=天赤道最严格，-90..90）
     * @return DoubleArray（固定长度 8）：
     *   [0] = npfSeconds        NPF 法则建议最长曝光时间（秒）
     *   [1] = rule500Seconds    等效 500 法则曝光时间（秒）
     *   [2] = rule300Seconds    等效 300 法则曝光时间（秒）
     *   [3] = hyperfocalMeters  超焦距（米）
     *   [4] = fovHorizDeg       水平视场角（度）
     *   [5] = fovVertDeg        垂直视场角（度）
     *   [6] = imageScaleArcsecPx 像元解析度（角秒/像素）
     *   [7] = cropFactor        等效全画幅裁切系数
     */
    external fun computeAstroPhoto(
        focalMm: Double,
        apertureF: Double,
        sensorWidthMm: Double,
        sensorHeightMm: Double,
        pixelPitchUm: Double,
        declDeg: Double
    ): DoubleArray
}
```

## 约束与验收标准
1. 纯离线计算，零网络请求，所有输入异常（NaN/越界）安全处理不 panic。
2. `rust-core` 必须通过 `cargo test`（验证已知时间与经纬度下的 GMST/LST、北极星时角/表盘位置、已知满月/新月日期月相、NPF/FOV 数学公式精度），并使用本机 NDK（`$ANDROID_NDK_HOME`）直接编出 `dist/arm64-v8a/libpolarastro_core.so`。
3. `android-app` 必须支持**暗夜红光护眼开关（Night Red Mode）**，默认提供北京/上海/手动输入经纬度，支持可选 GPS 定位（不强迫权限），缺 `.so` 时优雅降级为纯 Kotlin Mock 演示模式不崩溃。
4. 宿主机编译目标：`minSdk = 29`，`targetSdk = 35`，`arm64-v8a`，安装至Android arm64 真机实测。
