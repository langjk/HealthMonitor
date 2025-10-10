package beta.healthmonitor.data.sensors

data class ConnectivitySample(
    val wifiEnabled: Boolean? = null,
    val wifiSsid: String? = null,
    val wifiRssi: Int? = null,                  // WiFi 信号强度 dBm (-100 到 0)
    val bluetoothEnabled: Boolean? = null,
    val connectedBluetoothDevices: List<BluetoothDeviceInfo> = emptyList(),
    val airplaneModeOn: Boolean? = null,
    val hasCellular: Boolean? = null,
    val hasWifiTransport: Boolean? = null,
    val hasInternet: Boolean? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * 蓝牙设备信息 (包含RSSI信号强度)
 */
data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    val rssi: Int? = null  // RSSI信号强度 dBm
)
