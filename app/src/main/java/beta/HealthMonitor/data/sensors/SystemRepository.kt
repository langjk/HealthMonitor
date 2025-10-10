package beta.healthmonitor.data.sensors

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sensorManager: SensorManager
) {

    private val refreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    companion object {
        private const val TAG = "SystemRepository"
    }

    fun requestRefresh() {
        Log.d(TAG, "requestRefresh() called")
        refreshEvents.tryEmit(Unit)
    }

    private fun hasStepCounterPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACTIVITY_RECOGNITION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true // Android 9 及以下不需要特殊权限
        }
    }

    fun systemData(): Flow<SystemSample> = callbackFlow {
        var latest = SystemSample()
        var stepListener: SensorEventListener? = null

        // ========== 1. 计步器监听 (TYPE_STEP_COUNTER) ==========
        fun registerStepCounter() {
            if (stepListener != null) return // 已注册

            val hasPermission = hasStepCounterPermission()
            Log.d(TAG, "registerStepCounter: hasPermission=$hasPermission")

            if (!hasPermission) {
                Log.w(TAG, "No ACTIVITY_RECOGNITION permission for step counter")
                return
            }

            val stepSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            if (stepSensor == null) {
                Log.w(TAG, "Step counter sensor not available")
                return
            }

            stepListener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    latest = latest.copy(totalSteps = event.values[0].toInt())
                    trySend(latest.copy(timestamp = System.currentTimeMillis()))
                }

                override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
            }

            sensorManager.registerListener(
                stepListener,
                stepSensor,
                SensorManager.SENSOR_DELAY_NORMAL  // 计步器不需要高频
            )
            Log.d(TAG, "Step counter registered successfully")
        }

        // 初始注册
        registerStepCounter()

        // ========== 2. 电池状态监听 ==========
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val batteryPct = if (level >= 0 && scale > 0) {
                    (level * 100 / scale.toFloat()).toInt()
                } else null

                val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)
                    .takeIf { it > 0 }

                val temperature = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
                    .takeIf { it > 0 }?.let { it / 10f }  // 单位是0.1°C

                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL

                val plugType = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
                val chargePlug = when (plugType) {
                    BatteryManager.BATTERY_PLUGGED_AC -> "AC"
                    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
                    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                    else -> null
                }

                latest = latest.copy(
                    batteryLevel = batteryPct,
                    batteryVoltage = voltage,
                    batteryTemperature = temperature,
                    isCharging = isCharging,
                    chargePlug = chargePlug
                )
                trySend(latest.copy(timestamp = System.currentTimeMillis()))
            }
        }

        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(batteryReceiver, batteryFilter)

        // 立即获取一次电池状态
        context.registerReceiver(null, batteryFilter)?.also { batteryIntent ->
            batteryReceiver.onReceive(context, batteryIntent)
        }

        // ========== 3. 屏幕状态监听 ==========
        val powerManager = context.getSystemService<PowerManager>()
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? android.app.KeyguardManager

        val screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val isScreenOn = powerManager?.isInteractive ?: false
                val isLocked = keyguardManager?.isKeyguardLocked ?: false

                val screenState = ScreenState.fromBoolean(isScreenOn, isLocked)
                latest = latest.copy(screenState = screenState)
                trySend(latest.copy(timestamp = System.currentTimeMillis()))
            }
        }

        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)  // 解锁事件
        }
        context.registerReceiver(screenReceiver, screenFilter)

        // 立即获取一次屏幕状态
        val isScreenOn = powerManager?.isInteractive ?: false
        val isLocked = keyguardManager?.isKeyguardLocked ?: false
        latest = latest.copy(screenState = ScreenState.fromBoolean(isScreenOn, isLocked))
        trySend(latest)

        // ========== 4. 监听刷新事件 (用于权限授予后重新注册) ==========
        val refreshJob = launch {
            refreshEvents.collect {
                Log.d(TAG, "Refresh event received, re-registering step counter")
                registerStepCounter()
            }
        }

        awaitClose {
            refreshJob.cancel()
            stepListener?.let { sensorManager.unregisterListener(it) }
            context.unregisterReceiver(batteryReceiver)
            context.unregisterReceiver(screenReceiver)
        }
    }.conflate()
}
