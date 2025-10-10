package beta.healthmonitor.data.sensors

/**
 * 位置数据采样
 * 采集周期: 3分钟 (180秒)
 */
data class LocationSample(
    val latitude: Double? = null,       // 纬度
    val longitude: Double? = null,      // 经度
    val altitude: Double? = null,       // 海拔高度 (米)
    val accuracy: Float? = null,        // 定位精度 (米)
    val speed: Float? = null,           // 速度 (m/s)
    val bearing: Float? = null,         // 方向 (度)
    val provider: String? = null,       // 定位提供者: gps/network/fused
    val timestamp: Long = System.currentTimeMillis()
) {
    val hasValidLocation: Boolean
        get() = latitude != null && longitude != null

    fun formatCoordinates(): String? {
        return if (hasValidLocation) {
            "%.6f, %.6f".format(latitude, longitude)
        } else null
    }
}
