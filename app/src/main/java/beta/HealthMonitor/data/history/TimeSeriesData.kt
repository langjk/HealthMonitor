package beta.healthmonitor.data.history

/**
 * 时序数据点
 */
data class TimeSeriesDataPoint(
    val timestamp: Long,
    val value: Float
)

/**
 * 多维时序数据（如三轴加速度）
 */
data class MultiSeriesDataPoint(
    val timestamp: Long,
    val values: Map<String, Float> // 如 "x" -> 1.0f, "y" -> 2.0f, "z" -> 3.0f
)

/**
 * 时序数据容器
 */
data class TimeSeriesData(
    val maxDataPoints: Int = 100,
    private val dataPoints: MutableList<TimeSeriesDataPoint> = mutableListOf()
) {
    fun addDataPoint(timestamp: Long, value: Float) {
        dataPoints.add(TimeSeriesDataPoint(timestamp, value))
        if (dataPoints.size > maxDataPoints) {
            dataPoints.removeAt(0)
        }
    }

    fun getDataPoints(): List<TimeSeriesDataPoint> = dataPoints.toList()

    fun clear() = dataPoints.clear()
}

/**
 * 多维时序数据容器
 */
data class MultiSeriesData(
    val maxDataPoints: Int = 100,
    private val dataPoints: MutableList<MultiSeriesDataPoint> = mutableListOf()
) {
    fun addDataPoint(timestamp: Long, values: Map<String, Float>) {
        dataPoints.add(MultiSeriesDataPoint(timestamp, values))
        if (dataPoints.size > maxDataPoints) {
            dataPoints.removeAt(0)
        }
    }

    fun getDataPoints(): List<MultiSeriesDataPoint> = dataPoints.toList()

    fun getSeriesNames(): Set<String> =
        dataPoints.flatMap { it.values.keys }.toSet()

    fun clear() = dataPoints.clear()
}
