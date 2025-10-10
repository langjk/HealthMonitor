package beta.healthmonitor.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import beta.healthmonitor.data.memory.MemoryCategory
import beta.healthmonitor.data.memory.MemoryManager
import beta.healthmonitor.data.memory.MemoryRecord
import beta.healthmonitor.data.memory.MemorySizeEstimator
import beta.healthmonitor.data.sensors.*
import beta.healthmonitor.ui.model.DashboardState
import beta.healthmonitor.ui.updaters.QuickStatsUpdater.updateConnectivitySummary
import beta.healthmonitor.ui.updaters.QuickStatsUpdater.updateMotionSummary
import beta.healthmonitor.ui.updaters.QuickStatsUpdater.updateSystemSummary
import beta.healthmonitor.ui.updaters.SectionUpdater.updateConnectivitySection
import beta.healthmonitor.ui.updaters.SectionUpdater.updateEnvironmentSection
import beta.healthmonitor.ui.updaters.SectionUpdater.updateLocationSection
import beta.healthmonitor.ui.updaters.SectionUpdater.updateMotionSection
import beta.healthmonitor.ui.updaters.SectionUpdater.updateSystemSection
import beta.healthmonitor.ui.updaters.SectionUpdater.updateAppUsageSection
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val motionSensorRepository: MotionSensorRepository,
    private val environmentSensorRepository: EnvironmentSensorRepository,
    private val systemRepository: SystemRepository,
    private val locationRepository: LocationRepository,
    private val connectivityRepository: ConnectivityRepository,
    private val appUsageRepository: AppUsageRepository,
    private val memoryManager: MemoryManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardState.initial())
    val uiState: StateFlow<DashboardState> = _uiState.asStateFlow()

    private var lastScreenState: ScreenState? = null  // 记录上次屏幕状态，避免重复记录

    companion object {
        private const val TAG = "DashboardViewModel"
        private const val MOTION_SAMPLE_INTERVAL_MS = 20L   // 50Hz
        private const val LIGHT_SAMPLE_INTERVAL_MS = 100L   // 100ms采样一次
    }

    init {
        Log.d(TAG, "DashboardViewModel initialized")
        observeMotionSensors()
        observeEnvironmentSensors()
        observeSystemSensors()
        observeLocation()
        observeConnectivity()
        observeAppUsage()
    }

    fun onBluetoothPermissionGranted() {
        Log.d(TAG, "onBluetoothPermissionGranted() called")
        connectivityRepository.requestRefresh()
    }

    fun onPermissionsGranted() {
        Log.d(TAG, "onPermissionsGranted() called")
        // 当所有权限授予后，刷新所有Repository以获取最新数据
        connectivityRepository.requestRefresh()
        locationRepository.requestRefresh()
        systemRepository.requestRefresh()  // 刷新步数传感器
    }

    private fun observeMotionSensors() {
        viewModelScope.launch {
            motionSensorRepository.motionData().collectLatest { sample ->
                val now = System.currentTimeMillis()
                val shouldSample = _uiState.value.lastMotionSampleTime == 0L ||
                                   now - _uiState.value.lastMotionSampleTime >= MOTION_SAMPLE_INTERVAL_MS

                // 只在达到采样间隔时更新State，避免高频UI重组
                if (shouldSample) {
                    _uiState.update { current ->
                        // 更新历史数据
                        sample.accelerometer?.let { acc ->
                            current.accelerometerHistory.addDataPoint(
                                sample.timestamp,
                                mapOf("X" to acc.x, "Y" to acc.y, "Z" to acc.z)
                            )
                            recordAccelerometer(sample.timestamp, acc)
                        }

                        sample.gyroscope?.let { gyro ->
                            current.gyroscopeHistory.addDataPoint(
                                sample.timestamp,
                                mapOf("X" to gyro.x, "Y" to gyro.y, "Z" to gyro.z)
                            )
                            recordGyroscope(sample.timestamp, gyro)
                        }

                        sample.linearAcceleration?.let { linear ->
                            recordLinearAcceleration(sample.timestamp, linear)
                        }

                        sample.rotation?.let { quaternion ->
                            recordRotation(sample.timestamp, quaternion)
                        }

                        current.copy(
                            quickStats = current.quickStats.updateMotionSummary(sample),
                            sections = current.sections.updateMotionSection(sample),
                            lastMotionSampleTime = now
                        )
                    }
                }
            }
        }
    }

    private fun observeEnvironmentSensors() {
        viewModelScope.launch {
            environmentSensorRepository.environmentData().collectLatest { sample ->
                val now = System.currentTimeMillis()
                val shouldSample = _uiState.value.lastLightSampleTime == 0L ||
                                   now - _uiState.value.lastLightSampleTime >= LIGHT_SAMPLE_INTERVAL_MS

                // 只在达到采样间隔时更新State，避免高频UI重组
                if (shouldSample) {
                    _uiState.update { current ->
                        sample.light?.let { light ->
                            current.lightHistory.addDataPoint(sample.timestamp, light)
                            recordLight(sample.timestamp, light)
                        }

                        current.copy(
                            sections = current.sections.updateEnvironmentSection(sample),
                            lastLightSampleTime = now
                        )
                    }
                }
            }
        }
    }

    private fun observeSystemSensors() {
        viewModelScope.launch {
            systemRepository.systemData().collectLatest { sample ->
                _uiState.update { current ->
                    // 更新电池历史数据
                    sample.batteryLevel?.let { level ->
                        current.batteryHistory.addDataPoint(sample.timestamp, level.toFloat())
                        recordBattery(sample.timestamp, level)
                    }

                    // 更新步数历史数据
                    sample.totalSteps?.let { steps ->
                        current.stepsHistory.addDataPoint(sample.timestamp, steps.toFloat())
                        recordSteps(sample.timestamp, steps)
                    }

                    // 记录屏幕状态事件（只在状态变化时记录）
                    sample.screenState?.let { state ->
                        if (state != lastScreenState) {
                            lastScreenState = state
                            current.screenEvents.addEvent(
                                sample.timestamp,
                                "屏幕状态",
                                state.description
                            )
                            recordScreenEvent(sample.timestamp, state.description)
                        }
                    }

                    current.copy(
                        quickStats = current.quickStats.updateSystemSummary(sample),
                        sections = current.sections.updateSystemSection(sample)
                    )
                }
            }
        }
    }

    private fun observeLocation() {
        viewModelScope.launch {
            locationRepository.locationData().collectLatest { sample ->
                Log.d(TAG, "Location sample received: lat=${sample.latitude}, lng=${sample.longitude}, hasValid=${sample.hasValidLocation}")
                _uiState.update { current ->
                    if (sample.hasValidLocation) {
                        recordLocation(sample)
                    }
                    current.copy(
                        sections = current.sections.updateLocationSection(sample)
                    )
                }
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            connectivityRepository.connectivityData().collectLatest { sample ->
                _uiState.update { current ->
                    recordConnectivity(sample)
                    current.copy(
                        quickStats = current.quickStats.updateConnectivitySummary(sample),
                        sections = current.sections.updateConnectivitySection(sample)
                    )
                }
            }
        }
    }

    private fun observeAppUsage() {
        viewModelScope.launch {
            appUsageRepository.appUsageData().collectLatest { sample ->
                _uiState.update { current ->
                    current.copy(
                        appUsageSample = sample,
                        sections = current.sections.updateAppUsageSection(sample)
                    )
                }
            }
        }
    }

    private fun recordAccelerometer(timestamp: Long, vector: Vector3) {
        val preview = "x=${vector.x.toCompactString()}, y=${vector.y.toCompactString()}, z=${vector.z.toCompactString()}"
        memoryManager.record(
            MemoryCategory.ACCELEROMETER,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                preview = preview
            )
        )
    }

    private fun recordGyroscope(timestamp: Long, vector: Vector3) {
        val preview = "x=${vector.x.toCompactString()}, y=${vector.y.toCompactString()}, z=${vector.z.toCompactString()}"
        memoryManager.record(
            MemoryCategory.GYROSCOPE,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                preview = preview
            )
        )
    }

    private fun recordLinearAcceleration(timestamp: Long, vector: Vector3) {
        val preview = "x=${vector.x.toCompactString()}, y=${vector.y.toCompactString()}, z=${vector.z.toCompactString()}"
        memoryManager.record(
            MemoryCategory.LINEAR_ACCELERATION,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.vectorFloat(3),
                preview = preview
            )
        )
    }

    private fun recordRotation(timestamp: Long, quaternion: Quaternion) {
        val preview = "x=${quaternion.x.toCompactString()}, y=${quaternion.y.toCompactString()}, z=${quaternion.z.toCompactString()}, w=${quaternion.w.toCompactString()}"
        memoryManager.record(
            MemoryCategory.ROTATION,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.vectorFloat(4),
                preview = preview
            )
        )
    }

    private fun recordLight(timestamp: Long, value: Float) {
        val preview = "${value.toCompactString()} lx"
        memoryManager.record(
            MemoryCategory.LIGHT,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.scalarFloat(),
                preview = preview
            )
        )
    }

    private fun recordBattery(timestamp: Long, level: Int) {
        val preview = "$level%"
        memoryManager.record(
            MemoryCategory.BATTERY,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.scalarInt(),
                preview = preview
            )
        )
    }

    private fun recordSteps(timestamp: Long, steps: Int) {
        val preview = steps.toString()
        memoryManager.record(
            MemoryCategory.STEPS,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.scalarInt(),
                preview = preview
            )
        )
    }

    private fun recordScreenEvent(timestamp: Long, description: String) {
        memoryManager.record(
            MemoryCategory.SCREEN_EVENT,
            MemoryRecord(
                timestamp = timestamp,
                sizeBytes = MemorySizeEstimator.event(description.length),
                preview = description
            )
        )
    }

    private fun recordLocation(sample: LocationSample) {
        val preview = buildString {
            append(sample.formatCoordinates() ?: "--")
            sample.accuracy?.let {
                append(" ±")
                append(it.toCompactString())
                append("m")
            }
        }

        memoryManager.record(
            MemoryCategory.LOCATION,
            MemoryRecord(
                timestamp = sample.timestamp,
                sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                preview = preview
            )
        )
    }

    private fun recordConnectivity(sample: ConnectivitySample) {
        val bluetoothDevices = sample.connectedBluetoothDevices
        val preview = buildString {
            sample.wifiSsid?.let { ssid ->
                append("Wi-Fi:")
                append(ssid)
                sample.wifiRssi?.let { rssi ->
                    append(" (")
                    append(rssi)
                    append("dBm)")
                }
            }
            if (bluetoothDevices.isNotEmpty()) {
                if (isNotEmpty()) append(" | ")
                append("BT:")
                append(
                    bluetoothDevices.joinToString(separator = "、") { device ->
                        buildString {
                            append(device.name)
                            device.rssi?.let { rssi ->
                                append("(")
                                append(rssi)
                                append("dBm)")
                            }
                        }
                    }
                )
            }
        }

        if (preview.isBlank()) return

        memoryManager.record(
            MemoryCategory.CONNECTIVITY,
            MemoryRecord(
                timestamp = sample.timestamp,
                sizeBytes = MemorySizeEstimator.stringLength(preview.length),
                preview = preview
            )
        )
    }

    private fun Float.toCompactString(): String = String.format(Locale.CHINA, "%.2f", this)
}
