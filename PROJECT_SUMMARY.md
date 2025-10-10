# HealthMonitor 项目总结

## 📱 项目概述

**HealthMonitor** 是一款 Android 全方位数据监测应用，用于整合系统传感器、环境数据及网络状态，同时作为 Kotlin + Jetpack Compose 技术栈的学习项目。

- **项目路径**: `C:\Users\langj\Desktop\JieDan\HealthMonitor`
- **应用包名**: `beta.healthmonitor`
- **编译SDK**: 34 (Android 14)
- **最低SDK**: 24 (Android 7.0)
- **当前版本**: 1.0
- **源文件数**: 29个 Kotlin 文件

---

## 🏗️ 技术架构

### 核心技术栈
- **Kotlin** + **Jetpack Compose** - 声明式UI
- **MVVM架构** - ViewModel + StateFlow
- **Hilt** - 依赖注入
- **Kotlin Coroutines & Flow** - 异步数据流
- **Room** - 本地数据库（已配置但未使用）
- **Retrofit + OkHttp + Moshi** - 网络请求（已配置）
- **Vico Charts 2.0** - 数据可视化

### 架构分层
```
UI层 (Compose)
    ├── HealthMonitorApp.kt - 主界面
    ├── DashboardViewModel.kt - 状态管理
    └── components/ - UI组件
        ├── TimeSeriesChart.kt - 时序图表
        ├── MultiSeriesChart.kt - 多轴图表
        ├── EventListCard.kt - 事件列表
        ├── ExpandableSensorCard.kt - 可展开卡片
        └── PermissionRequestBanner.kt - 权限请求

数据层 (Repository)
    ├── MotionSensorRepository - 运动传感器
    ├── EnvironmentSensorRepository - 环境传感器
    ├── SystemRepository - 系统状态
    ├── ConnectivityRepository - 网络连接
    └── LocationRepository - 位置信息

数据模型
    ├── data/sensors/ - 传感器数据模型
    └── data/history/ - 历史数据存储
```

---

## ✅ 已实现功能

### 1. 传感器数据采集

| 类别 | 传感器 | 采样频率 | 状态 |
|-----|--------|---------|------|
| **运动传感器** | 加速度计 (3轴) | 50Hz | ✅ |
| | 陀螺仪 (3轴) | 50Hz | ✅ |
| **环境传感器** | 光照传感器 | 50Hz | ✅ |
| **系统状态** | 电池电量 | 事件触发 | ✅ |
| | 计步器 | 累积值 | ✅ |
| | 屏幕状态 | 事件触发 | ✅ |

### 2. 数据可视化 ⭐ 最新功能

**时序图表** (`TimeSeriesChart.kt`)
- 单轴数据折线图（电池、步数、光照）
- 显示数据点数和时间跨度（"X点 · Y秒"）
- 异步更新，避免UI阻塞

**多轴图表** (`MultiSeriesChart.kt`)
- 三轴XYZ数据展示（加速度计、陀螺仪）
- 彩色图例区分不同轴向

**事件列表** (`EventListCard.kt`)
- 时间线展示屏幕状态变化
- 滚动列表支持

### 3. 性能优化 ⚡

**采样率控制** (`DashboardViewModel.kt`)
```kotlin
private const val MOTION_SAMPLE_INTERVAL_MS = 500L  // 50Hz降采样至2Hz
private const val LIGHT_SAMPLE_INTERVAL_MS = 500L
```

**历史数据管理** (`DashboardModels.kt`)
- 高频传感器: 60个数据点 = 30秒历史
- 低频传感器: 30个数据点 = 30分钟历史

**图表渲染优化**
- 使用Vico 2.0最新API（`runTransaction`而非已弃用的`tryRunTransaction`）
- `LaunchedEffect`异步更新图表数据
- 数据点限制防止内存溢出

### 4. UI/UX特性

- **Material 3 设计** - 现代化UI风格
- **可展开卡片** - 点击展开查看详细图表
- **权限管理** - 动态请求传感器权限
- **实时更新** - Flow驱动的响应式UI

---

## 📂 项目结构

```
app/src/main/java/beta/healthmonitor/
├── MainActivity.kt                    # 入口Activity
├── HealthMonitorApp.kt               # Application类
│
├── ui/                                # UI层
│   ├── HealthMonitorApp.kt           # 主界面Compose
│   ├── DashboardViewModel.kt         # 状态管理
│   ├── model/
│   │   └── DashboardModels.kt        # UI状态模型
│   ├── components/                   # UI组件
│   │   ├── TimeSeriesChart.kt        # 时序图表 ⭐
│   │   ├── EventListCard.kt          # 事件列表
│   │   ├── ExpandableSensorCard.kt   # 可展开卡片
│   │   └── PermissionRequestBanner.kt
│   ├── mappers/                      # 数据映射
│   │   └── SensorStatusMapper.kt
│   ├── updaters/                     # 状态更新器
│   │   ├── QuickStatsUpdater.kt
│   │   └── SectionUpdater.kt
│   ├── formatters/                   # 格式化工具
│   │   └── SensorFormatters.kt
│   └── theme/                        # 主题配置
│       ├── Color.kt
│       ├── Theme.kt
│       └── Type.kt
│
├── data/                              # 数据层
│   ├── sensors/                       # 传感器Repository
│   │   ├── MotionSensorRepository.kt  # 运动传感器
│   │   ├── MotionSensorSample.kt
│   │   ├── EnvironmentSensorRepository.kt
│   │   ├── EnvironmentSensorSample.kt
│   │   ├── SystemRepository.kt
│   │   ├── SystemSample.kt
│   │   ├── ConnectivityRepository.kt
│   │   ├── ConnectivitySample.kt
│   │   ├── LocationRepository.kt
│   │   └── LocationSample.kt
│   └── history/                       # 历史数据 ⭐
│       ├── TimeSeriesData.kt          # 单轴时序数据
│       └── EventHistory.kt            # 事件历史
│
└── di/                                # 依赖注入
    └── AppModule.kt                   # Hilt模块
```

---

## 🎯 数据流设计

```
传感器硬件
    ↓ (50Hz原始数据)
Repository (Flow)
    ↓ (采样控制 500ms)
ViewModel (StateFlow)
    ↓ (状态更新)
    ├── DashboardState.quickStats     # 快速统计卡片
    ├── DashboardState.sections       # 传感器分组
    ├── DashboardState.accelerometerHistory  # 加速度计历史 (60点)
    ├── DashboardState.gyroscopeHistory      # 陀螺仪历史 (60点)
    ├── DashboardState.lightHistory          # 光照历史 (60点)
    ├── DashboardState.batteryHistory        # 电池历史 (30点)
    ├── DashboardState.stepsHistory          # 步数历史 (30点)
    └── DashboardState.screenEvents          # 屏幕事件 (50个)
    ↓
Compose UI (图表 + 卡片)
```

---

## 📊 待采集传感器（规划中）

根据 `docs/task-overview.md`，项目计划支持以下传感器：

### 未实现传感器
- 线性加速度计、重力传感器、旋转向量、接近传感器
- 温度、气压、磁力计
- 定位服务（GPS）、时区
- Wi-Fi、蓝牙、网络状态、电话
- 环境噪声采样
- OpenWeather天气API

---

## 🔧 构建信息

**最新构建**
- 构建时间: 2025-10-09
- 构建结果: ✅ SUCCESS
- 输出APK: `app/build/outputs/apk/debug/app-debug.apk`

**依赖库版本**
- Compose BOM: 最新
- Hilt: 最新
- Coroutines: 最新
- Vico Charts: 2.0.0-alpha.28
- Room: 已配置
- Retrofit: 已配置

---

## ⚠️ 当前问题与优化方向

### 性能优化已完成 ✅
- ✅ 50Hz传感器降采样至2Hz显示
- ✅ 异步图表更新
- ✅ 数据点数量限制
- ✅ 时间跨度指示器

### 待优化项
1. **横轴标签** - 当前显示数据点索引(0,1,2...)，可改为实际时间标签
2. **图表交互** - 缩放、平移、数据点点击
3. **数据持久化** - Room数据库集成（已配置但未使用）
4. **后台采集** - WorkManager后台任务
5. **更多传感器** - 按task-overview逐步添加

---

## 📝 开发环境

- **IDE**: VS Code (非Android Studio)
- **构建工具**: Gradle 8.x (Kotlin DSL)
- **编译命令**: `./gradlew assembleDebug`
- **安装命令**: `adb install -r app/build/outputs/apk/debug/app-debug.apk`
- **日志查看**: `adb logcat`

---

## 🚀 下一步建议

1. **测试图表性能** - 在真机上测试50Hz传感器的降采样效果
2. **添加横轴时间标签** - 改善图表可读性
3. **实现数据持久化** - 使用Room保存历史数据
4. **添加更多传感器** - 按优先级逐步实现
5. **后台采集服务** - 使用WorkManager或ForegroundService

---

## 📈 项目进度

**当前完成度**: 约 **25%**

- ✅ 基础架构搭建 (100%)
- ✅ 基础传感器采集 (40% - 6/14种传感器)
- ✅ 数据可视化 (80%)
- ⏳ 数据持久化 (0%)
- ⏳ 后台服务 (0%)
- ⏳ 高级传感器 (0%)

---

**最后更新**: 2025-10-09
