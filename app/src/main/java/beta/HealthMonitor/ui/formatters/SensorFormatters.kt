package beta.healthmonitor.ui.formatters

import beta.healthmonitor.data.sensors.*
import java.util.Locale

/**
 * 传感器数据格式化工具类
 */
object SensorFormatters {

    // ========== 运动传感器格式化 ==========
    fun formatAccelerometer(vector: Vector3?): String {
        return vector?.asFormattedString() ?: "未检测到"
    }

    fun formatGyroscope(vector: Vector3?): String {
        return vector?.asFormattedString() ?: "未检测到"
    }

    fun formatLinearAcceleration(vector: Vector3?): String {
        return vector?.asFormattedString() ?: "未检测到"
    }

    fun formatRotation(quaternion: Quaternion?): String {
        return quaternion?.asFormattedString() ?: "未检测到"
    }

    // ========== 环境传感器格式化 ==========
    fun formatLight(light: Float?): String {
        return light?.let { "%.0f lx".format(Locale.CHINA, it) } ?: "未检测到"
    }

    // ========== 系统传感器格式化 ==========
    fun formatBatteryLevel(level: Int?, isCharging: Boolean?): String {
        return level?.let {
            if (isCharging == true) {
                "$it% 充电中"
            } else {
                "$it%"
            }
        } ?: "未检测到"
    }

    fun formatBatteryTemperature(temp: Float?): String {
        return temp?.let { "%.1f °C".format(Locale.CHINA, it) } ?: "未检测到"
    }

    fun formatScreenState(state: ScreenState?): String {
        return state?.description ?: "未检测到"
    }

    fun formatSteps(steps: Int?): String {
        return steps?.toString() ?: "未检测到"
    }

    // ========== 位置传感器格式化 ==========
    fun formatCoordinates(sample: LocationSample): String {
        return sample.formatCoordinates() ?: "未检测到"
    }

    fun formatAccuracy(accuracy: Float?): String {
        return accuracy?.let { "±%.1f 米".format(Locale.CHINA, it) } ?: "未检测到"
    }

    // ========== 连接状态格式化 ==========
    fun formatWifi(sample: ConnectivitySample): String {
        return when (sample.wifiEnabled) {
            true -> buildString {
                append("开启")
                sample.wifiSsid?.let { append(" · ").append(it) }
                sample.wifiRssi?.let { append(" (").append(it).append(" dBm)") }
                if (sample.hasInternet == true && sample.hasWifiTransport == true) {
                    append(" · 已联网")
                }
            }
            false -> "关闭"
            null -> "未检测到"
        }
    }

    fun formatBluetooth(sample: ConnectivitySample): String {
        return when (sample.bluetoothEnabled) {
            true -> buildString {
                append("开启")
                val connected = sample.connectedBluetoothDevices.filter { it.name.isNotBlank() }
                if (connected.isNotEmpty()) {
                    append(" · ")
                    append(
                        connected.joinToString(separator = "、") { device ->
                            buildString {
                                append(device.name)
                                device.rssi?.let { signal ->
                                    append(" (")
                                    append(signal)
                                    append(" dBm)")
                                }
                            }
                        }
                    )
                } else {
                    append(" · 无设备")
                }
            }
            false -> "关闭"
            null -> "检测中..."
        }
    }

    fun formatNetwork(sample: ConnectivitySample): String {
        return when (sample.hasInternet) {
            true -> buildString {
                append("在线")
                val transport = when {
                    sample.hasWifiTransport == true -> "Wi-Fi"
                    sample.hasCellular == true -> "蜂窝"
                    else -> null
                }
                transport?.let { append(" · ").append(it) }
            }
            false -> if (sample.airplaneModeOn == true) "离线 · 飞行模式" else "离线"
            null -> "未检测到"
        }
    }

    // ========== 快速统计格式化 ==========
    fun formatQuickStat(value: Double?): String {
        return value?.let { "%.2f".format(Locale.CHINA, it) } ?: "--"
    }

    fun formatNetworkSummary(sample: ConnectivitySample): String {
        return when (sample.hasInternet) {
            true -> "在线"
            false -> if (sample.airplaneModeOn == true) "飞行" else "离线"
            null -> "--"
        }
    }
}
