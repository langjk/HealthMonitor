package beta.healthmonitor.ui.updaters

import beta.healthmonitor.data.sensors.*
import beta.healthmonitor.ui.formatters.SensorFormatters
import beta.healthmonitor.ui.mappers.SensorStatusMapper
import beta.healthmonitor.ui.mappers.SensorStatusMapper.toBatteryStatus
import beta.healthmonitor.ui.mappers.SensorStatusMapper.toLocationStatus
import beta.healthmonitor.ui.mappers.SensorStatusMapper.toStatus
import beta.healthmonitor.ui.mappers.SensorStatusMapper.toToggleStatus
import beta.healthmonitor.ui.model.DashboardState
import beta.healthmonitor.ui.model.SensorMetric
import beta.healthmonitor.ui.model.SensorSection

/**
 * 传感器数据到 UI Section 的更新器
 */
object SectionUpdater {

    // ========== 运动传感器 Section ==========
    fun List<SensorSection>.updateMotionSection(sample: MotionSensorSample): List<SensorSection> {
        return map { section ->
            if (section.title == DashboardState.MOTION_SECTION_TITLE) {
                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "加速度计",
                            value = SensorFormatters.formatAccelerometer(sample.accelerometer),
                            status = sample.accelerometer.toStatus()
                        ),
                        SensorMetric(
                            label = "陀螺仪",
                            value = SensorFormatters.formatGyroscope(sample.gyroscope),
                            status = sample.gyroscope.toStatus()
                        ),
                        SensorMetric(
                            label = "线性加速度",
                            value = SensorFormatters.formatLinearAcceleration(sample.linearAcceleration),
                            status = sample.linearAcceleration.toStatus()
                        ),
                        SensorMetric(
                            label = "旋转矢量",
                            value = SensorFormatters.formatRotation(sample.rotation),
                            status = sample.rotation.toStatus()
                        )
                    )
                )
            } else section
        }
    }

    // ========== 环境传感器 Section ==========
    fun List<SensorSection>.updateEnvironmentSection(sample: EnvironmentSensorSample): List<SensorSection> {
        return map { section ->
            if (section.title == DashboardState.ENVIRONMENT_SECTION_TITLE) {
                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "光照",
                            value = SensorFormatters.formatLight(sample.light),
                            status = sample.light.toStatus()
                        )
                    )
                )
            } else section
        }
    }

    // ========== 系统传感器 Section ==========
    fun List<SensorSection>.updateSystemSection(sample: SystemSample): List<SensorSection> {
        return map { section ->
            if (section.title == DashboardState.SYSTEM_SECTION_TITLE) {
                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "电池电量",
                            value = SensorFormatters.formatBatteryLevel(sample.batteryLevel, sample.isCharging),
                            status = sample.batteryLevel.toBatteryStatus()
                        ),
                        SensorMetric(
                            label = "电池温度",
                            value = SensorFormatters.formatBatteryTemperature(sample.batteryTemperature),
                            status = sample.batteryTemperature.toStatus()
                        ),
                        SensorMetric(
                            label = "屏幕状态",
                            value = SensorFormatters.formatScreenState(sample.screenState),
                            status = sample.screenState.toStatus()
                        ),
                        SensorMetric(
                            label = "累积步数",
                            value = SensorFormatters.formatSteps(sample.totalSteps),
                            status = sample.totalSteps.toStatus()
                        )
                    )
                )
            } else section
        }
    }

    // ========== 位置传感器 Section ==========
    fun List<SensorSection>.updateLocationSection(sample: LocationSample): List<SensorSection> {
        return map { section ->
            if (section.title == DashboardState.LOCATION_SECTION_TITLE) {
                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "坐标",
                            value = SensorFormatters.formatCoordinates(sample),
                            status = sample.toLocationStatus()
                        ),
                        SensorMetric(
                            label = "精度",
                            value = SensorFormatters.formatAccuracy(sample.accuracy),
                            status = sample.accuracy.toStatus()
                        )
                    )
                )
            } else section
        }
    }

    // ========== 连接状态 Section ==========
    fun List<SensorSection>.updateConnectivitySection(sample: ConnectivitySample): List<SensorSection> {
        return map { section ->
            if (section.title == CONNECTIVITY_SECTION_TITLE) {
                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "Wi-Fi",
                            value = SensorFormatters.formatWifi(sample),
                            status = sample.wifiEnabled.toToggleStatus()
                        ),
                        SensorMetric(
                            label = "蓝牙",
                            value = SensorFormatters.formatBluetooth(sample),
                            status = sample.bluetoothEnabled.toToggleStatus()
                        ),
                        SensorMetric(
                            label = "网络连接",
                            value = SensorFormatters.formatNetwork(sample),
                            status = sample.hasInternet.toToggleStatus()
                        )
                    )
                )
            } else section
        }
    }

    // ========== 应用使用 Section ==========
    fun List<SensorSection>.updateAppUsageSection(sample: AppUsageSample): List<SensorSection> {
        return map { section ->
            if (section.title == DashboardState.APP_USAGE_SECTION_TITLE) {
                val topApp = sample.getTopApps(1).firstOrNull()
                val totalMinutes = sample.totalForegroundTime / 60000

                section.copy(
                    metrics = listOf(
                        SensorMetric(
                            label = "总应用数",
                            value = if (sample.totalApps > 0) "${sample.totalApps} 个" else "--",
                            status = (if (sample.totalApps > 0) sample.totalApps else null).toStatus()
                        ),
                        SensorMetric(
                            label = "使用最多",
                            value = topApp?.let { "${it.appName} (${it.foregroundTime / 60000}分钟)" } ?: "--",
                            status = topApp.toStatus()
                        ),
                        SensorMetric(
                            label = "总使用时长",
                            value = if (totalMinutes > 0) "${totalMinutes} 分钟" else "--",
                            status = (if (totalMinutes > 0) totalMinutes else null).toStatus()
                        )
                    )
                )
            } else section
        }
    }

    private const val CONNECTIVITY_SECTION_TITLE = "连接状态"
}
