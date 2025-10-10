package beta.healthmonitor.data.sensors

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocationRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _locationFlow = MutableStateFlow(LocationSample())
    private var locationListener: LocationListener? = null
    private var isRegistered = false

    companion object {
        private const val TAG = "LocationRepository"
        private const val MIN_TIME_MS = 180_000L  // 3分钟
        private const val MIN_DISTANCE_M = 0f
    }

    init {
        Log.d(TAG, "LocationRepository initialized")
        tryStartLocationUpdates()
    }

    /**
     * 位置数据流
     * 采集周期: 180秒 (3分钟)
     */
    fun locationData(): Flow<LocationSample> = _locationFlow

    /**
     * 请求刷新并启动位置更新
     */
    fun requestRefresh() {
        Log.d(TAG, "requestRefresh() called")
        tryStartLocationUpdates()
    }

    private fun tryStartLocationUpdates() {
        Log.d(TAG, "tryStartLocationUpdates() called, isRegistered=$isRegistered")

        // 检查权限
        val hasFineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val hasPermission = hasFineLocation || hasCoarseLocation

        Log.d(TAG, "Permission check: hasFineLocation=$hasFineLocation, hasCoarseLocation=$hasCoarseLocation, hasPermission=$hasPermission")

        if (!hasPermission) {
            Log.w(TAG, "No location permission, sending empty sample")
            _locationFlow.value = LocationSample()
            return
        }

        if (isRegistered) {
            Log.d(TAG, "Already registered, skipping")
            return
        }

        Log.d(TAG, "Starting location updates...")

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                Log.d(TAG, "onLocationChanged: location=$location")
                val sample = location.toLocationSample()
                Log.d(TAG, "Location sample created: lat=${sample.latitude}, lng=${sample.longitude}")
                _locationFlow.value = sample
            }

            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
                Log.d(TAG, "onStatusChanged: provider=$provider, status=$status")
            }

            override fun onProviderEnabled(provider: String) {
                Log.d(TAG, "onProviderEnabled: $provider")
            }

            override fun onProviderDisabled(provider: String) {
                Log.d(TAG, "onProviderDisabled: $provider")
            }
        }
        locationListener = listener

        try {
            // 获取可用的定位提供者
            val providers = locationManager.getProviders(true)
            Log.d(TAG, "Available providers: $providers")

            // 优先使用GPS，其次使用网络定位
            val provider = when {
                providers.contains(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                providers.contains(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                else -> {
                    Log.w(TAG, "No location providers available")
                    _locationFlow.value = LocationSample()
                    return
                }
            }

            Log.d(TAG, "Using provider: $provider")

            // 注册位置更新监听器
            locationManager.requestLocationUpdates(
                provider,
                MIN_TIME_MS,
                MIN_DISTANCE_M,
                listener
            )
            isRegistered = true
            Log.d(TAG, "Location updates registered successfully with provider: $provider")

            // 尝试获取最后已知位置
            val lastKnownLocation = locationManager.getLastKnownLocation(provider)
            Log.d(TAG, "Last known location from $provider: $lastKnownLocation")

            if (lastKnownLocation != null) {
                val sample = lastKnownLocation.toLocationSample()
                Log.d(TAG, "Using last known location: lat=${sample.latitude}, lng=${sample.longitude}")
                _locationFlow.value = sample
            } else {
                // 尝试从其他提供者获取
                for (p in providers) {
                    val loc = locationManager.getLastKnownLocation(p)
                    if (loc != null) {
                        Log.d(TAG, "Using last known location from $p: $loc")
                        _locationFlow.value = loc.toLocationSample()
                        break
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException when requesting location updates", e)
            _locationFlow.value = LocationSample()
        }
    }

    private fun Location.toLocationSample(): LocationSample {
        return LocationSample(
            latitude = latitude,
            longitude = longitude,
            altitude = altitude.takeIf { hasAltitude() },
            accuracy = accuracy.takeIf { hasAccuracy() },
            speed = speed.takeIf { hasSpeed() },
            bearing = bearing.takeIf { hasBearing() },
            provider = provider,
            timestamp = time
        )
    }
}
