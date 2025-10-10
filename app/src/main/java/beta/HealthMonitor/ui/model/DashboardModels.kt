package beta.healthmonitor.ui.model

import beta.healthmonitor.data.history.EventHistory
import beta.healthmonitor.data.history.MultiSeriesData
import beta.healthmonitor.data.history.TimeSeriesData
import beta.healthmonitor.data.sensors.AppUsageSample

data class DashboardState(
    val quickStats: List<SensorStat>,
    val sections: List<SensorSection>,
    val appUsageSample: AppUsageSample? = null,  // 应用使用数据
    // 历史数据 - 高频传感器每100ms采样一次，保存最近200个点（20秒历史）
    val accelerometerHistory: MultiSeriesData = MultiSeriesData(maxDataPoints = 200),
    val gyroscopeHistory: MultiSeriesData = MultiSeriesData(maxDataPoints = 200),
    val lightHistory: TimeSeriesData = TimeSeriesData(maxDataPoints = 200),
    // 低频传感器保存更多数据点
    val batteryHistory: TimeSeriesData = TimeSeriesData(maxDataPoints = 30),  // 30分钟历史
    val stepsHistory: TimeSeriesData = TimeSeriesData(maxDataPoints = 30),     // 30分钟历史
    val screenEvents: EventHistory = EventHistory(maxEvents = 50),
    // 采样控制 - 记录上次采样时间
    var lastMotionSampleTime: Long = 0L,
    var lastLightSampleTime: Long = 0L
) {
    companion object {
        const val MOTION_SECTION_TITLE = "运动与姿态"
        const val ENVIRONMENT_SECTION_TITLE = "环境感知"
        const val SYSTEM_SECTION_TITLE = "系统状态"
        const val LOCATION_SECTION_TITLE = "位置信息"
        const val APP_USAGE_SECTION_TITLE = "应用使用"
        private const val CONNECTIVITY_SECTION_TITLE = "连接状态"

        fun initial(): DashboardState = DashboardState(
            quickStats = listOf(
                SensorStat(title = "加速度", value = "--", unit = "m/s²"),
                SensorStat(title = "电量", value = "--", unit = "%"),
                SensorStat(title = "网络", value = "--")
            ),
            sections = listOf(
                SensorSection(
                    title = MOTION_SECTION_TITLE,
                    description = "加速度计、陀螺仪、线性加速度、旋转矢量等数据 (50Hz)",
                    metrics = listOf(
                        SensorMetric(label = "加速度计", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "陀螺仪", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "线性加速度", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "旋转矢量", value = "--", status = SensorStatus.Offline)
                    )
                ),
                SensorSection(
                    title = ENVIRONMENT_SECTION_TITLE,
                    description = "光照强度 (50Hz)",
                    metrics = listOf(
                        SensorMetric(label = "光照", value = "--", status = SensorStatus.Offline)
                    )
                ),
                SensorSection(
                    title = SYSTEM_SECTION_TITLE,
                    description = "电池 (1分钟)、屏幕状态 (事件)、计步器 (1分钟)",
                    metrics = listOf(
                        SensorMetric(label = "电池电量", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "电池温度", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "屏幕状态", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "累积步数", value = "--", status = SensorStatus.Offline)
                    )
                ),
                SensorSection(
                    title = LOCATION_SECTION_TITLE,
                    description = "GPS定位数据 (3分钟)",
                    metrics = listOf(
                        SensorMetric(label = "坐标", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "精度", value = "--", status = SensorStatus.Offline)
                    )
                ),
                SensorSection(
                    title = CONNECTIVITY_SECTION_TITLE,
                    description = "Wi-Fi、蓝牙 (1秒)、蜂窝网络状态",
                    metrics = listOf(
                        SensorMetric(label = "Wi-Fi", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "蓝牙", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "网络连接", value = "--", status = SensorStatus.Offline)
                    )
                ),
                SensorSection(
                    title = APP_USAGE_SECTION_TITLE,
                    description = "应用前后台使用时间统计 (每分钟)",
                    metrics = listOf(
                        SensorMetric(label = "总应用数", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "使用最多", value = "--", status = SensorStatus.Offline),
                        SensorMetric(label = "总使用时长", value = "--", status = SensorStatus.Offline)
                    )
                )
            )
        )
    }
}

data class SensorStat(
    val title: String,
    val value: String,
    val unit: String? = null
)

data class SensorSection(
    val title: String,
    val description: String? = null,
    val metrics: List<SensorMetric>
)

data class SensorMetric(
    val label: String,
    val value: String,
    val status: SensorStatus
)

enum class SensorStatus { Normal, Warning, Offline }
