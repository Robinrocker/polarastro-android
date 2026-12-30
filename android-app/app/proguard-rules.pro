# Rust JNI 按「包名 + 类名 + 方法名」查找符号，桥接类及其成员不可混淆或裁剪。
-keep class local.polarastro.nativebridge.** { *; }
