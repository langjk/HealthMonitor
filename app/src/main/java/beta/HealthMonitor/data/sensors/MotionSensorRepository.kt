package beta.healthmonitor.data.sensors

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MotionSensorRepository @Inject constructor(
    private val sensorManager: SensorManager
) {

    fun motionData(): Flow<MotionSensorSample> = callbackFlow {
        val listener = object : SensorEventListener {
            private var latest = MotionSensorSample()

            override fun onSensorChanged(event: SensorEvent) {
                latest = when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> latest.copy(
                        accelerometer = Vector3(event.values[0], event.values[1], event.values[2])
                    )
                    Sensor.TYPE_GYROSCOPE -> latest.copy(
                        gyroscope = Vector3(event.values[0], event.values[1], event.values[2])
                    )
                    Sensor.TYPE_LINEAR_ACCELERATION -> latest.copy(
                        linearAcceleration = Vector3(event.values[0], event.values[1], event.values[2])
                    )
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        // Rotation Vector: [x, y, z, w, estimatedAccuracy]
                        val x = event.values.getOrNull(0) ?: 0f
                        val y = event.values.getOrNull(1) ?: 0f
                        val z = event.values.getOrNull(2) ?: 0f
                        val w = if (event.values.size >= 4) event.values[3] else 0f
                        latest.copy(rotation = Quaternion(x, y, z, w))
                    }
                    else -> latest
                }
                trySend(latest.copy(timestamp = System.currentTimeMillis()))
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }

        val sensors = listOf(
            sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
            sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE),
            sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION),
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ).filterNotNull()

        if (sensors.isEmpty()) {
            trySend(MotionSensorSample())
            close()
            return@callbackFlow
        }

        sensors.forEach { sensor ->
            sensorManager.registerListener(
                listener,
                sensor,
                SensorManager.SENSOR_DELAY_GAME
            )
        }

        awaitClose { sensorManager.unregisterListener(listener) }
    }.conflate()
}
