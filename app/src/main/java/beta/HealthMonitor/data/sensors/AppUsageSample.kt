package beta.healthmonitor.data.sensors

/**
 * 应用使用统计数据
 *
 * 包含单个应用的使用时间信息
 */
data class AppUsageStats(
    val packageName: String,           // 应用包名
    val appName: String,               // 应用名称
    val foregroundTime: Long,          // 前台时间（毫秒）
    val lastTimeUsed: Long,            // 最后使用时间戳
    val launchCount: Int = 0           // 启动次数
)

/**
 * 应用使用统计采样
 *
 * 包含时间段内所有应用的使用统计
 */
data class AppUsageSample(
    val apps: List<AppUsageStats>,     // 应用列表
    val timestamp: Long = System.currentTimeMillis(),
    val periodStart: Long,             // 统计周期开始时间
    val periodEnd: Long                // 统计周期结束时间
) {
    val totalApps: Int get() = apps.size
    val totalForegroundTime: Long get() = apps.sumOf { it.foregroundTime }

    /**
     * 获取前台时间最长的N个应用
     */
    fun getTopApps(count: Int): List<AppUsageStats> {
        return apps.sortedByDescending { it.foregroundTime }.take(count)
    }
}
