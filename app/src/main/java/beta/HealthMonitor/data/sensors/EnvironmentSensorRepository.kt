package beta.healthmonitor.data.sensors

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate

@Singleton
class EnvironmentSensorRepository @Inject constructor(
    private val sensorManager: SensorManager
) {

    fun environmentData(): Flow<EnvironmentSensorSample> = callbackFlow {
        val listener = object : SensorEventListener {
            private var latest = EnvironmentSensorSample()

            override fun onSensorChanged(event: SensorEvent) {
                latest = when (event.sensor.type) {
                    Sensor.TYPE_LIGHT -> latest.copy(
                        light = event.values.firstOrNull()
                    )
                    else -> latest
                }
                trySend(latest.copy(timestamp = System.currentTimeMillis()))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }

        val sensors = listOf(
            sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        ).filterNotNull()

        if (sensors.isEmpty()) {
            trySend(EnvironmentSensorSample())
            close()
            return@callbackFlow
        }

        sensors.forEach { sensor ->
            sensorManager.registerListener(
                listener,
                sensor,
                SensorManager.SENSOR_DELAY_GAME  // 50Hz for light sensor
            )
        }

        awaitClose { sensorManager.unregisterListener(listener) }
    }.conflate()
}
