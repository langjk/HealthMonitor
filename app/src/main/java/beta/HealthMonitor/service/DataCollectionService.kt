package beta.healthmonitor.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import beta.healthmonitor.MainActivity
import beta.healthmonitor.R
import beta.healthmonitor.data.memory.MemoryCategory
import beta.healthmonitor.data.memory.MemoryManager
import beta.healthmonitor.data.memory.MemoryRecord
import beta.healthmonitor.data.memory.MemorySizeEstimator
import beta.healthmonitor.data.sensors.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 前台服务，用于持续后台数据采集
 *
 * 功能：
 * - 显示持续通知，防止被系统杀死
 * - 持有WakeLock，防止设备休眠中断数据采集
 * - 收集所有传感器数据并记录到MemoryManager
 * - 在应用关闭后仍能持续运行
 */
@AndroidEntryPoint
class DataCollectionService : Service() {

    @Inject
    lateinit var motionSensorRepository: MotionSensorRepository

    @Inject
    lateinit var environmentSensorRepository: EnvironmentSensorRepository

    @Inject
    lateinit var systemRepository: SystemRepository

    @Inject
    lateinit var locationRepository: LocationRepository

    @Inject
    lateinit var connectivityRepository: ConnectivityRepository

    @Inject
    lateinit var appUsageRepository: AppUsageRepository

    @Inject
    lateinit var memoryManager: MemoryManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var wakeLock: PowerManager.WakeLock? = null

    private var lastMotionSampleTime = 0L
    private var lastLightSampleTime = 0L
    private var lastScreenState: ScreenState? = null  // 记录上次屏幕状态，用于去重

    companion object {
        private const val TAG = "DataCollectionService"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "health_monitor_channel"
        private const val CHANNEL_NAME = "健康监测服务"

        // 采样间隔
        private const val MOTION_SAMPLE_INTERVAL_MS = 20L   // 50Hz
        private const val LIGHT_SAMPLE_INTERVAL_MS = 100L   // 10Hz

        fun startService(context: Context) {
            val intent = Intent(context, DataCollectionService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, DataCollectionService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service onCreate()")

        // 创建通知渠道（Android 8.0+）
        createNotificationChannel()

        // 启动前台服务，显示持续通知
        startForeground(NOTIFICATION_ID, createNotification())

        // 获取WakeLock，防止CPU休眠
        acquireWakeLock()

        // 开始数据采集
        startDataCollection()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service onStartCommand()")
        return START_STICKY  // 服务被杀后尝试重启
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Service onDestroy()")

        // 释放WakeLock
        releaseWakeLock()

        // 取消所有协程
        serviceScope.cancel()

        // 清理内存管理器
        memoryManager.cleanup()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW  // 低重要性，不打扰用户
            ).apply {
                description = "健康数据持续采集服务"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        // 点击通知打开主界面
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("健康监测运行中")
            .setContentText("正在后台采集传感器数据")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)  // 不可滑动删除
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun acquireWakeLock() {
        try {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "HealthMonitor::DataCollectionWakeLock"
            ).apply {
                acquire(10 * 60 * 60 * 1000L)  // 10小时超时
                Log.d(TAG, "WakeLock acquired")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to acquire WakeLock", e)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let {
            if (it.isHeld) {
                it.release()
                Log.d(TAG, "WakeLock released")
            }
        }
        wakeLock = null
    }

    private fun startDataCollection() {
        // 采集运动传感器数据
        serviceScope.launch {
            motionSensorRepository.motionData().collectLatest { sample ->
                val now = System.currentTimeMillis()
                if (lastMotionSampleTime == 0L || now - lastMotionSampleTime >= MOTION_SAMPLE_INTERVAL_MS) {
                    sample.accelerometer?.let { acc ->
                        val preview = "x=${formatFloat(acc.x)}, y=${formatFloat(acc.y)}, z=${formatFloat(acc.z)}"
                        memoryManager.record(
                            MemoryCategory.ACCELEROMETER,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                                preview = preview
                            )
                        )
                    }

                    sample.gyroscope?.let { gyro ->
                        val preview = "x=${formatFloat(gyro.x)}, y=${formatFloat(gyro.y)}, z=${formatFloat(gyro.z)}"
                        memoryManager.record(
                            MemoryCategory.GYROSCOPE,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                                preview = preview
                            )
                        )
                    }

                    sample.linearAcceleration?.let { linear ->
                        val preview = "x=${formatFloat(linear.x)}, y=${formatFloat(linear.y)}, z=${formatFloat(linear.z)}"
                        memoryManager.record(
                            MemoryCategory.LINEAR_ACCELERATION,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                                preview = preview
                            )
                        )
                    }

                    sample.rotation?.let { quaternion ->
                        val preview = "x=${formatFloat(quaternion.x)}, y=${formatFloat(quaternion.y)}, z=${formatFloat(quaternion.z)}, w=${formatFloat(quaternion.w)}"
                        memoryManager.record(
                            MemoryCategory.ROTATION,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.vectorFloat(4),
                                preview = preview
                            )
                        )
                    }

                    lastMotionSampleTime = now
                }
            }
        }

        // 采集环境传感器数据
        serviceScope.launch {
            environmentSensorRepository.environmentData().collectLatest { sample ->
                val now = System.currentTimeMillis()
                if (lastLightSampleTime == 0L || now - lastLightSampleTime >= LIGHT_SAMPLE_INTERVAL_MS) {
                    sample.light?.let { light ->
                        val preview = "${formatFloat(light)} lx"
                        memoryManager.record(
                            MemoryCategory.LIGHT,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.scalarFloat(),
                                preview = preview
                            )
                        )
                    }
                    lastLightSampleTime = now
                }
            }
        }

        // 采集系统传感器数据
        serviceScope.launch {
            systemRepository.systemData().collectLatest { sample ->
                sample.batteryLevel?.let { level ->
                    val preview = "$level%"
                    memoryManager.record(
                        MemoryCategory.BATTERY,
                        MemoryRecord(
                            timestamp = sample.timestamp,
                            sizeBytes = MemorySizeEstimator.scalarInt(),
                            preview = preview
                        )
                    )
                }

                sample.totalSteps?.let { steps ->
                    val preview = "$steps 步"
                    memoryManager.record(
                        MemoryCategory.STEPS,
                        MemoryRecord(
                            timestamp = sample.timestamp,
                            sizeBytes = MemorySizeEstimator.scalarInt(),
                            preview = preview
                        )
                    )
                }

                sample.screenState?.let { screenState ->
                    // 只在状态真正变化时记录，避免重复记录
                    if (screenState != lastScreenState) {
                        lastScreenState = screenState
                        val preview = screenState.description
                        memoryManager.record(
                            MemoryCategory.SCREEN_EVENT,
                            MemoryRecord(
                                timestamp = sample.timestamp,
                                sizeBytes = MemorySizeEstimator.event(preview.length),
                                preview = preview
                            )
                        )
                        Log.d(TAG, "Screen state changed: $preview")
                    }
                }
            }
        }

        // 采集位置数据
        serviceScope.launch {
            locationRepository.locationData().collectLatest { location ->
                if (location.latitude != null && location.longitude != null) {
                    val preview = "${formatDouble(location.latitude)}, ${formatDouble(location.longitude)}"
                    memoryManager.record(
                        MemoryCategory.LOCATION,
                        MemoryRecord(
                            timestamp = location.timestamp,
                            sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                            preview = preview
                        )
                    )
                }
            }
        }

        // 采集连接状态数据
        serviceScope.launch {
            connectivityRepository.connectivityData().collectLatest { connectivity ->
                connectivity.wifiSsid?.let { ssid ->
                    val rssi = connectivity.wifiRssi ?: 0
                    val preview = "$ssid ($rssi dBm)"
                    memoryManager.record(
                        MemoryCategory.CONNECTIVITY,
                        MemoryRecord(
                            timestamp = connectivity.timestamp,
                            sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                            preview = preview
                        )
                    )
                }

                connectivity.connectedBluetoothDevices.forEach { device ->
                    val preview = "${device.name} (${device.rssi ?: 0} dBm)"
                    memoryManager.record(
                        MemoryCategory.CONNECTIVITY,
                        MemoryRecord(
                            timestamp = connectivity.timestamp,
                            sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                            preview = preview
                        )
                    )
                }
            }
        }

        // 采集应用使用统计数据
        serviceScope.launch {
            appUsageRepository.appUsageData().collectLatest { sample ->
                // 记录Top 10应用的使用时间
                sample.getTopApps(10).forEach { app ->
                    val minutes = app.foregroundTime / 60000
                    val preview = "${app.appName}: ${minutes}分钟 (${app.launchCount}次启动)"
                    memoryManager.record(
                        MemoryCategory.APP_USAGE,
                        MemoryRecord(
                            timestamp = sample.timestamp,
                            sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                            preview = preview
                        )
                    )
                }

                if (sample.totalApps > 0) {
                    Log.d(TAG, "App usage: ${sample.totalApps} apps, top app: ${sample.getTopApps(1).firstOrNull()?.appName}")
                }
            }
        }

        Log.d(TAG, "Data collection started")
    }

    private fun formatFloat(value: Float): String = String.format("%.2f", value)
    private fun formatDouble(value: Double): String = String.format("%.6f", value)
}
