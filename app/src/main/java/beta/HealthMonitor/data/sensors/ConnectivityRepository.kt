package beta.healthmonitor.data.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Singleton
import javax.inject.Inject

@Singleton
class ConnectivityRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val connectivityManager: ConnectivityManager,
    private val wifiManager: WifiManager?,
    private val bluetoothAdapter: BluetoothAdapter?,
    private val bluetoothManager: BluetoothManager?
) {

    private val refreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val bluetoothRssiCache = mutableMapOf<String, Int>()
    private var bluetoothScanCallback: ScanCallback? = null
    @Suppress("DEPRECATION")
    private var legacyLeScanCallback: BluetoothAdapter.LeScanCallback? = null

    fun connectivityData(): Flow<ConnectivitySample> = callbackFlow {
        val intentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(snapshot())
            }
        }

        ContextCompat.registerReceiver(
            appContext,
            receiver,
            intentFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(snapshot())
            }

            override fun onLost(network: Network) {
                trySend(snapshot())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(snapshot())
            }
        }

        try {
            connectivityManager.registerNetworkCallback(NetworkRequest.Builder().build(), networkCallback)
        } catch (ignored: Exception) {
            try {
                connectivityManager.registerDefaultNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
        }

        val refreshJob = launch {
            refreshEvents.collect {
                trySend(snapshot())
            }
        }

        val periodicJob = launch {
            while (true) {
                delay(10000)
                trySend(snapshot())
            }
        }

        trySend(snapshot())

        awaitClose {
            refreshJob.cancel()
            periodicJob.cancel()
            runCatching { appContext.unregisterReceiver(receiver) }
            runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
            stopBluetoothScan()
        }
    }.conflate()

    @SuppressLint("MissingPermission")
    private fun snapshot(): ConnectivitySample {
        val airplane = isAirplaneModeOn()
        val wifiState = runCatching { wifiManager?.wifiState }.getOrNull()
        val wifiEnabled = when (wifiState) {
            WifiManager.WIFI_STATE_ENABLED, WifiManager.WIFI_STATE_ENABLING -> true
            WifiManager.WIFI_STATE_DISABLED, WifiManager.WIFI_STATE_DISABLING -> false
            else -> null
        }

        val activeNetwork = runCatching { connectivityManager.activeNetwork }.getOrNull()
        val capabilities = activeNetwork?.let { connectivityManager.getNetworkCapabilities(it) }
        val hasInternet = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val hasWifiTransport = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasCellular = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

        val wifiSsid = if (wifiEnabled == true && hasWifiTransport) {
            runCatching { wifiManager?.connectionInfo?.ssid }
                .getOrNull()
                ?.removeSurrounding("\"")
                ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        } else {
            null
        }

        val wifiRssi = if (wifiEnabled == true && hasWifiTransport) {
            runCatching { wifiManager?.connectionInfo?.rssi }
                .getOrNull()
                ?.takeIf { it != -127 }  // -127 表示无效值
        } else {
            null
        }

        val canAccessBluetooth = canAccessBluetooth()

        val bluetoothEnabled = bluetoothAdapter?.let { adapter ->
            if (!canAccessBluetooth) {
                null
            } else {
                runCatching {
                    when (adapter.state) {
                        BluetoothAdapter.STATE_ON -> true
                        BluetoothAdapter.STATE_OFF -> false
                        BluetoothAdapter.STATE_TURNING_ON, BluetoothAdapter.STATE_TURNING_OFF -> null
                        else -> null
                    }
                }.getOrNull()
            }
        }

        val connectedBluetoothDevices = if (canAccessBluetooth && bluetoothAdapter?.state == BluetoothAdapter.STATE_ON) {
            connectedBluetoothDeviceNames()
        } else {
            emptyList()
        }

        if (canAccessBluetooth && canScanBluetooth()) {
            startBluetoothScan()
        } else {
            stopBluetoothScan()
        }

        return ConnectivitySample(
            wifiEnabled = wifiEnabled,
            wifiSsid = wifiSsid,
            wifiRssi = wifiRssi,
            bluetoothEnabled = bluetoothEnabled,
            connectedBluetoothDevices = connectedBluetoothDevices,
            airplaneModeOn = airplane,
            hasCellular = hasCellular,
            hasWifiTransport = hasWifiTransport,
            hasInternet = hasInternet
        )
    }

    @SuppressLint("MissingPermission")
    fun requestRefresh() {
        refreshEvents.tryEmit(Unit)
    }

    private fun connectedBluetoothDeviceNames(): List<BluetoothDeviceInfo> {
        val manager = bluetoothManager ?: return emptyList()
        val adapter = bluetoothAdapter ?: return emptyList()

        if (adapter.state != BluetoothAdapter.STATE_ON) {
            return emptyList()
        }

        val devices = linkedSetOf<BluetoothDeviceInfo>()

        val bondedDevices = runCatching {
            adapter.bondedDevices?.filter { it.isActuallyConnected() }
        }.getOrNull().orEmpty()

        bondedDevices.mapTo(devices) { it.toDeviceInfo() }

        val profiles = mutableSetOf(
            BluetoothProfile.HEADSET,
            BluetoothProfile.A2DP,
            BluetoothProfile.GATT,
            BluetoothProfile.GATT_SERVER
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            profiles += BluetoothProfile.HEARING_AID
        }

        profiles.forEach { profile ->
            val connected = runCatching {
                manager.getConnectedDevices(profile)
            }.getOrNull().orEmpty()
            connected.mapTo(devices) { it.toDeviceInfo() }
        }

        return devices.toList()
    }

    private fun BluetoothDevice.isActuallyConnected(): Boolean {
        return runCatching {
            val method = javaClass.methods.firstOrNull { it.name == "isConnected" && it.parameterTypes.isEmpty() }
            method?.invoke(this) as? Boolean
        }.getOrNull() == true
    }

    private fun BluetoothDevice.toDeviceInfo(): BluetoothDeviceInfo {
        val deviceName = name?.takeIf { it.isNotBlank() } ?: address
        val deviceRssi = address?.let { bluetoothRssiCache[it] }
        return BluetoothDeviceInfo(
            name = deviceName,
            address = address,
            rssi = deviceRssi
        )
    }

    private fun BluetoothDevice.displayName(): String {
        return name?.takeIf { it.isNotBlank() } ?: address
    }

    private fun canAccessBluetooth(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || hasPermission(Manifest.permission.BLUETOOTH_CONNECT)
    }

    private fun canScanBluetooth(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            hasPermission(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
                hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(appContext, permission) == PackageManager.PERMISSION_GRANTED

    private fun isAirplaneModeOn(): Boolean? = runCatching {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
    }.getOrNull()

    @SuppressLint("MissingPermission")
    private fun startBluetoothScan() {
        if (bluetoothScanCallback != null || legacyLeScanCallback != null) {
            return
        }

        val adapter = bluetoothAdapter ?: return

        bluetoothScanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val address = result.device?.address ?: return
                bluetoothRssiCache[address] = result.rssi
                refreshEvents.tryEmit(Unit)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { result ->
                    val address = result.device?.address ?: return@forEach
                    bluetoothRssiCache[address] = result.rssi
                }
                refreshEvents.tryEmit(Unit)
            }
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                adapter.bluetoothLeScanner?.startScan(bluetoothScanCallback)
            } else {
                legacyLeScanCallback = BluetoothAdapter.LeScanCallback { device, rssi, _ ->
                    val address = device?.address ?: return@LeScanCallback
                    bluetoothRssiCache[address] = rssi
                    refreshEvents.tryEmit(Unit)
                }
                @Suppress("DEPRECATION")
                adapter.startLeScan(legacyLeScanCallback)
            }
        }.onFailure {
            stopBluetoothScan()
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBluetoothScan() {
        val adapter = bluetoothAdapter ?: run {
            bluetoothScanCallback = null
            legacyLeScanCallback = null
            return
        }

        bluetoothScanCallback?.let { callback ->
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    adapter.bluetoothLeScanner?.stopScan(callback)
                }
            }
        }
        bluetoothScanCallback = null

        legacyLeScanCallback?.let { callback ->
            runCatching {
                @Suppress("DEPRECATION")
                adapter.stopLeScan(callback)
            }
        }
        legacyLeScanCallback = null
    }
}

