package beta.healthmonitor.ui.mappers

import beta.healthmonitor.data.sensors.*
import beta.healthmonitor.ui.model.SensorStatus

/**
 * 传感器数据到 UI 状态的映射工具
 */
object SensorStatusMapper {

    fun Vector3?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun Quaternion?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun Float?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun Int?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun Int?.toBatteryStatus(): SensorStatus {
        return when {
            this == null -> SensorStatus.Offline
            this < 20 -> SensorStatus.Warning
            else -> SensorStatus.Normal
        }
    }

    fun ScreenState?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun Boolean?.toToggleStatus(): SensorStatus {
        return when (this) {
            true -> SensorStatus.Normal
            false -> SensorStatus.Warning
            null -> SensorStatus.Warning
        }
    }

    fun LocationSample.toLocationStatus(): SensorStatus {
        return if (hasValidLocation) SensorStatus.Normal else SensorStatus.Offline
    }

    fun Long?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }

    fun AppUsageStats?.toStatus(): SensorStatus {
        return if (this == null) SensorStatus.Offline else SensorStatus.Normal
    }
}
