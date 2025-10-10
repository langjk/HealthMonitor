package beta.healthmonitor.data.sensors

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import beta.healthmonitor.utils.UsageStatsPermissionHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 应用使用统计数据采集Repository
 *
 * 使用 UsageStatsManager 采集所有应用的前后台使用时间
 * 需要 PACKAGE_USAGE_STATS 权限
 */
@Singleton
class AppUsageRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val usageStatsManager: UsageStatsManager? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
    } else {
        null
    }

    private val packageManager: PackageManager = context.packageManager

    companion object {
        private const val TAG = "AppUsageRepository"
        private const val QUERY_INTERVAL_MS = 60_000L  // 每分钟查询一次
        private const val QUERY_WINDOW_MS = 120_000L   // 查询最近2分钟的数据
    }

    /**
     * 应用使用数据流
     *
     * 定期采集所有应用的使用统计
     * 如果没有权限，返回空数据
     */
    fun appUsageData(): Flow<AppUsageSample> = flow {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            Log.w(TAG, "UsageStatsManager not available on this Android version")
            return@flow
        }

        while (true) {
            try {
                if (!UsageStatsPermissionHelper.hasUsageStatsPermission(context)) {
                    Log.w(TAG, "No usage stats permission, emitting empty sample")
                    emit(createEmptySample())
                } else {
                    val sample = queryAppUsage()
                    Log.d(TAG, "Emitting app usage sample: ${sample.totalApps} apps, ${sample.totalForegroundTime}ms total")
                    emit(sample)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to query app usage", e)
                emit(createEmptySample())
            }

            delay(QUERY_INTERVAL_MS)
        }
    }

    /**
     * 查询应用使用统计
     *
     * 使用 UsageEvents 追踪前后台切换事件，计算前台时间
     */
    @RequiresApi(Build.VERSION_CODES.LOLLIPOP)
    private fun queryAppUsage(): AppUsageSample {
        val endTime = System.currentTimeMillis()
        val startTime = endTime - QUERY_WINDOW_MS

        val events = usageStatsManager?.queryEvents(startTime, endTime)
        if (events == null) {
            Log.w(TAG, "queryEvents returned null")
            return createEmptySample()
        }

        // 追踪每个应用的前后台切换
        val appForegroundTimes = mutableMapOf<String, Long>()  // packageName -> foreground time
        val appLastUsed = mutableMapOf<String, Long>()         // packageName -> last used timestamp
        val appLaunchCount = mutableMapOf<String, Int>()       // packageName -> launch count
        val foregroundStartTimes = mutableMapOf<String, Long>() // packageName -> foreground start time

        var eventCount = 0
        while (events.hasNextEvent()) {
            val event = UsageEvents.Event()
            events.getNextEvent(event)
            eventCount++

            val packageName = event.packageName ?: continue
            val timestamp = event.timeStamp

            when (event.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND,
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    // 应用进入前台
                    foregroundStartTimes[packageName] = timestamp
                    appLastUsed[packageName] = timestamp
                    appLaunchCount[packageName] = (appLaunchCount[packageName] ?: 0) + 1
                }

                UsageEvents.Event.MOVE_TO_BACKGROUND,
                UsageEvents.Event.ACTIVITY_PAUSED -> {
                    // 应用进入后台，计算前台时间
                    val startTime = foregroundStartTimes[packageName]
                    if (startTime != null) {
                        val foregroundDuration = timestamp - startTime
                        appForegroundTimes[packageName] = (appForegroundTimes[packageName] ?: 0) + foregroundDuration
                        foregroundStartTimes.remove(packageName)
                    }
                }
            }
        }

        // 处理仍在前台的应用
        val now = endTime
        foregroundStartTimes.forEach { (packageName, startTime) ->
            val foregroundDuration = now - startTime
            appForegroundTimes[packageName] = (appForegroundTimes[packageName] ?: 0) + foregroundDuration
        }

        Log.d(TAG, "Processed $eventCount events, ${appForegroundTimes.size} apps with usage")

        // 构建应用统计列表
        val apps = appForegroundTimes.map { (packageName, foregroundTime) ->
            AppUsageStats(
                packageName = packageName,
                appName = getAppName(packageName),
                foregroundTime = foregroundTime,
                lastTimeUsed = appLastUsed[packageName] ?: 0,
                launchCount = appLaunchCount[packageName] ?: 0
            )
        }.filter { it.foregroundTime > 0 }  // 过滤掉0时长的记录

        return AppUsageSample(
            apps = apps,
            periodStart = startTime,
            periodEnd = endTime
        )
    }

    /**
     * 获取应用名称
     */
    private fun getAppName(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName  // 如果获取失败，使用包名
        }
    }

    private fun createEmptySample(): AppUsageSample {
        val now = System.currentTimeMillis()
        return AppUsageSample(
            apps = emptyList(),
            periodStart = now - QUERY_WINDOW_MS,
            periodEnd = now
        )
    }
}
