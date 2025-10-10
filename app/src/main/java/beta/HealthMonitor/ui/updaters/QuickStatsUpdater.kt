package beta.healthmonitor.ui.updaters

import beta.healthmonitor.data.sensors.ConnectivitySample
import beta.healthmonitor.data.sensors.MotionSensorSample
import beta.healthmonitor.data.sensors.SystemSample
import beta.healthmonitor.ui.formatters.SensorFormatters
import beta.healthmonitor.ui.model.SensorStat
import kotlin.math.sqrt

/**
 * 快速统计数据更新器
 */
object QuickStatsUpdater {

    fun List<SensorStat>.updateMotionSummary(sample: MotionSensorSample): List<SensorStat> {
        val magnitude = sample.accelerometer?.let { v ->
            sqrt(v.x * v.x + v.y * v.y + v.z * v.z)
        }
        return mapIndexed { index, stat ->
            if (index == 0) {
                stat.copy(value = SensorFormatters.formatQuickStat(magnitude?.toDouble()))
            } else stat
        }
    }

    fun List<SensorStat>.updateSystemSummary(sample: SystemSample): List<SensorStat> {
        return mapIndexed { index, stat ->
            if (index == 1) {
                stat.copy(value = sample.batteryLevel?.toString() ?: "--")
            } else stat
        }
    }

    fun List<SensorStat>.updateConnectivitySummary(sample: ConnectivitySample): List<SensorStat> {
        return mapIndexed { index, stat ->
            if (index == 2) {
                stat.copy(value = SensorFormatters.formatNetworkSummary(sample))
            } else stat
        }
    }
}
