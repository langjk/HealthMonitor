package beta.healthmonitor.data.sensors

/**
 * 系统状态数据采样
 * 包含电池、屏幕、计步器等系统级传感器数据
 */
data class SystemSample(
    // 电池信息
    val batteryLevel: Int? = null,          // 电量百分比 0-100
    val batteryVoltage: Int? = null,        // 电压 mV
    val batteryTemperature: Float? = null,  // 温度 °C
    val isCharging: Boolean? = null,        // 是否充电中
    val chargePlug: String? = null,         // 充电方式: AC/USB/Wireless

    // 屏幕状态
    val screenState: ScreenState? = null,   // 屏幕状态

    // 计步器 (累积值，需要自己计算增量)
    val totalSteps: Int? = null,            // 从开机以来的总步数

    val timestamp: Long = System.currentTimeMillis()
) {
    val hasAnyData: Boolean
        get() = batteryLevel != null || screenState != null || totalSteps != null
}

/**
 * 屏幕状态枚举
 */
enum class ScreenState(val code: Int, val description: String) {
    OFF(0, "熄屏"),
    ON(1, "亮屏"),
    LOCKED(2, "锁屏"),
    UNLOCKED(3, "解锁");

    companion object {
        fun fromBoolean(isOn: Boolean, isLocked: Boolean): ScreenState {
            return when {
                !isOn -> OFF
                isLocked -> LOCKED
                else -> UNLOCKED
            }
        }
    }
}
