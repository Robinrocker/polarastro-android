# PolarAstro Android 前端

接口契约见 `../CONTRACT.md`。

## 构建
本目录不含 `gradlew` 与 `gradle-wrapper.jar`（二进制文件）。首次构建任选其一：
- 用本机 Gradle 执行 `gradle wrapper --gradle-version 8.10.2`；
- 直接用 Android Studio 打开本目录同步。

然后运行 `.\gradlew.bat :app:assembleDebug`。需要 JDK 17、Android SDK 35（`local.properties` 中的 `sdk.dir` 或 `ANDROID_HOME`）。

## 原生库
打包时直接读取 `../rust-core/dist/arm64-v8a/libpolarastro_core.so`，不要再拷贝到 `src/main/jniLibs`。
缺库或符号不匹配时显示 `Demo Mode`，使用 `MockAstro.kt` 的低精度计算，仅供界面验证。

## 与 Rust 端需对齐的约定（契约未写明）
- `clockHours = reticleAngleDeg / 30`，两者都已计入倒像。
- 正像时上中天（HA=0）在 12 点；北半球随 HA 增大逆时针，南半球顺时针；倒像加 180°。
- JNI 方法是 Kotlin `object` 的实例方法，Rust 端第二个参数为 `jobject`。

## 实景粗对极轴辅助（罗盘 & 仰角）
- 只用系统传感器，无需权限。优先旋转矢量，缺失时回退加速度计 + 磁力计。
- 传感器给出的是磁方位角，界面用所选地点的磁偏角（`GeomagneticField`）换算为真方位角后再与星体比较。
- 「平贴赤道仪」以手机顶部为指向；「竖屏瞄准」以后置摄像头方向为指向。
- 偏差 ≤ 3° 显示已对准，仅作粗对，不替代极轴镜。
