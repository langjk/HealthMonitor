# 项目任务概览

## 产品目标
- 构建一款在安卓设备上运行的全方位数据监测应用，涵盖系统传感器、环境数据和网络状态。
- 将此项目作为 Kotlin + Jetpack Compose 技术栈的实践与入门教程。

## 功能需求
- 处理器负载监测。
- 设备接近度、姿态（旋转矢量）、重力、线性加速度、加速度计、陀螺仪、磁场、光照等传感器数据。
- 温度（环境）、气压、环境噪声采样。
- Wi-Fi、蓝牙扫描及信号强度。
- 网络状态（飞行模式、蜂窝、Wi-Fi、蓝牙、GPS、WIMAX、互联网可用性等）。
- 位置服务：基于低功耗策略的实时定位。
- OpenWeather API 获取本地天气。

## 推荐技术栈
- Kotlin + Jetpack Compose 构建 UI。
- Android Jetpack（ViewModel、Hilt、Room、WorkManager 等）实现 MVVM + Repository 架构。
- Coroutines + Flow 处理高频传感器流和后台任务。
- Retrofit + OkHttp + Moshi/Json 访问 OpenWeather 等网络服务。
- Android 官方传感器、连接性与位置 API，辅以 Google Play services（FusedLocationProvider）。
- AudioRecord/ExoPlayer 或第三方 DSP 库用于噪声采样与分析。
- Gradle Kotlin DSL 与 CI（如 GitHub Actions）支持持续集成与测试。

## 架构要点
- MVVM + Repository，传感器与网络数据在 Repository 层统一封装，ViewModel 通过 Flow/StateFlow 暴露给 Compose UI。
- 使用 LifecycleService 或 WorkManager 运行后台采集；高频数据统一在原生层节流后分发。
- 数据模型标准化，UI 侧可拓展为实时图表、日志或上传模块。

## 适配与兼容性
- 主流国产 Android 衍生系统（MIUI、澎湃 OS、HarmonyOS、ColorOS、OriginOS 等）均支持 AOSP 传感器 API。
- HarmonyOS 纯鸿蒙版本需关注是否仍提供 Android 运行环境，必要时规划原生 Harmony SDK 适配。
- 各厂商在权限、电量管理、后台行为上存在差异，需在真机测试并引导用户授权。
- 对缺失硬件的设备提供降级显示或提示。

## 开发环境（VS Code）
1. 安装 JDK 17，配置 `JAVA_HOME` 与 Path。
2. 下载并配置 Android SDK commandline-tools，设置 `ANDROID_HOME`、Path 中包含 `cmdline-tools`、`platform-tools`、`emulator`。
3. 使用 `sdkmanager` 安装所需平台与构建工具；`avdmanager` 创建模拟器。
4. 建议初次使用 Android Studio 生成 Compose 工程骨架，再转至 VS Code 主力开发。
5. VS Code 扩展：Kotlin（JetBrains）、Gradle for Java、ADB Interface、Android Logcat、REST Client、Markdown All in One。
6. 配置 VS Code Tasks 或脚本执行 `./gradlew assembleDebug`、`./gradlew connectedAndroidTest`、`adb logcat` 等命令。
7. 模拟器通过 `emulator -avd <name>` 启动；真机开启 USB 调试并使用 `adb devices`。

## 构建与测试流程
- 编译：`./gradlew assembleDebug`。
- 安装运行：`adb install -t -r app/build/outputs/apk/debug/app-debug.apk`。
- 单元测试：`./gradlew testDebugUnitTest`。
- 仪器测试：`./gradlew connectedAndroidTest`。
- 日志与调试：`adb logcat`，必要时使用 Android Studio 的 Profiler、Layout Inspector 辅助分析。

## 后续行动建议
- 在仓库 `README` 记录命令与环境需求。
- 为常用构建、安装、日志操作编写脚本或 Makefile。
- 规划传感器模块实现顺序与测试清单，逐项验证兼容性。
- 定期更新 JDK、Android SDK、Gradle Wrapper 保持与 Compose/AGP 的兼容。
