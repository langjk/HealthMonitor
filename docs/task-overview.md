# 项目任务概览

## 产品目标
- 构建一款在安卓设备上运行的全方位数据监测应用，整合系统传感器、环境数据以及网络状态。
- 将本项目作为 Kotlin + Jetpack Compose 技术栈的实践与入门教程。

## 推荐技术栈
- Kotlin + Jetpack Compose 构建 UI。
- Android Jetpack（ViewModel、Hilt、Room、WorkManager 等）实现 MVVM + Repository 架构。
- Coroutines + Flow 处理高频传感器流和后台任务。
- Retrofit + OkHttp + Moshi/Json 连接 OpenWeather 等网络服务。
- Android 官方传感器、连接性与位置 API，辅以 Google Play services（FusedLocationProvider）。
- AudioRecord/ExoPlayer 或第三方 DSP 库处理噪声采样。
- Gradle Kotlin DSL + CI（如 GitHub Actions）保持持续集成与测试。

## 架构要点
- MVVM + Repository，将传感器与网络数据统一封装，由 ViewModel 通过 Flow/StateFlow 向 Compose UI 暴露。
- 使用 LifecycleService 或 WorkManager 管理后台采集流程，统一调度高频数据并做节流。
- 数据模型标准化，UI 可扩展为实时图表、日志记录或云端上传模块。

## 适配与兼容性
- 主流国产 Android 衍生系统（MIUI、澎湃 OS、HarmonyOS、ColorOS、OriginOS 等）均支持 AOSP 传感器 API。
- HarmonyOS 纯鸿蒙版本需评估是否仍提供 Android 运行环境，必要时规划 Harmony 原生 SDK 适配。
- 权限、电量管理和后台约束存在厂商差异，需在真机测试并引导用户授权、加入自启动/耗电优化白名单。
- 对缺失硬件的设备提供降级显示或提示，兼容平板与折叠屏形态。

## VS Code 开发环境
1. 安装 JDK 17，设置 `JAVA_HOME` 并加入 `PATH`。
2. 下载 Android SDK commandline-tools，配置 `ANDROID_HOME`，并将 `cmdline-tools`、`platform-tools`、`emulator` 目录加入 `PATH`。
3. 使用 `sdkmanager` 安装目标平台与构建工具，`avdmanager` 创建模拟器镜像。
4. 初始项目可通过 Android Studio 生成 Compose 模板，再迁移到 VS Code 维护。
5. 推荐扩展：Kotlin（JetBrains）、Gradle for Java、ADB Interface、Android Logcat、REST Client、Markdown All in One。
6. 配置 VS Code Tasks 或脚本执行 `./gradlew assembleDebug`、`./gradlew connectedAndroidTest`、`adb logcat` 等命令。
7. 模拟器通过 `emulator -avd <name>` 启动；真机需开启 USB 调试（或无线调试）并用 `adb devices` 验证连接。

## 构建与测试
- 编译：`./gradlew assembleDebug`
- 安装运行：`adb install -t -r app/build/outputs/apk/debug/app-debug.apk`
- 单元测试：`./gradlew testDebugUnitTest`
- 仪器测试：`./gradlew connectedAndroidTest`
- 日志调试：`adb logcat`；必要时使用 Android Studio Profiler、Layout Inspector 等辅助分析。

## 后续行动
- 在仓库 `README` 记录环境要求、构建命令与常用调试脚本。
- 为传感器采集、网络调用等核心模块规划实现顺序与测试清单，逐项验证兼容性。
- 定期更新 JDK、Android SDK、Gradle Wrapper，保持与 Compose/AGP 的版本兼容。

## 数据采集需求整理

| 分类 | 能力点 | 说明 |
| --- | --- | --- |
| **系统性能** | Processor load | 采集 CPU 占用率、线程运行状况，结合调度周期做平滑。 |
| | Battery | 读取电量、电压、温度、充电状态以及关机/重启事件。 |
| | Application Usage / Installation | 记录应用前后台切换、通知、安装/卸载/更新（需 UsageStats/Package 相关权限）。 |
| | Screen | 屏幕开关、锁定/解锁事件。 |
| | Screenshot | 截图捕获事件（需辅助功能或 OEM 接口）。 |
| | Taking Note | App 内提供快速记事，支持最长 10000 字。 |
| **运动与姿态** | Accelerometer / Linear Accelerometer | 获得含重力/去重力的三轴加速度。 |
| | Gyroscope | 三轴角速度（rad/s）。 |
| | Gravity | 重力矢量方向与大小。 |
| | Rotation Vector | 设备姿态的四元数/轴角表示。 |
| | Proximity | 距设备前方物体的距离。 |
| **环境传感器** | Temperature | 环境温度（°C），部分设备缺失。 |
| | Barometer | 气压（hPa），可推算海拔。 |
| | Light | 环境光照（lx）。 |
| | Ambient Noise Plugin | 通过麦克风采样估算噪声 dB（需录音权限和降噪处理）。 |
| | OpenWeather Plugin | 基于位置信息获取本地天气、空气指标。 |
| **磁场与地理** | Magnetometer | 地磁场强度，结合加速度求罗盘方向。 |
| | Locations | 使用 Fused Location Provider 等获取低功耗位置。 |
| | Timezone | 记录当前时区变化日志。 |
| **连接与网络** | Wi-Fi | 当前连接 AP、周边可见 AP 及 RSSI、信道等。 |
| | Bluetooth | 蓝牙开关状态、附近蓝牙/BLE 设备及信号强度。 |
| | Network State | 飞行模式、蜂窝/WiMAX/GPS/Wi-Fi 可用性与互联网连通性。 |
| | Telephony | SIM 信息、运营商、当前小区和邻小区信号。 |
| | Communication | 通话、短信收发事件（需相应权限）。 |
| **外设与性能补充** | Processor | CPU/调度器性能监测，与上方系统性能合并使用。 |
| | Gravity / Linear Acc / Rotation | 与运动姿态相同，确保采样接口一致。 |
| **外部交互** | Plugin Ambient Noise、Taking Note | 与外部插件或用户交互功能，需在 UI 中提供入口与权限引导。 |

> 说明：列表按照后期实现便利性划分为六大模块（系统性能、运动姿态、环境传感器、磁场与地理、连接与网络、外设与外部交互）。每个模块应包含：数据来源、采样频率、权限需求、降级策略与测试计划。
