package beta.healthmonitor.data.sensors

import java.util.Locale

data class Vector3(
    val x: Float,
    val y: Float,
    val z: Float
) {
    fun asFormattedString(): String = "x:${x.format()} y:${y.format()} z:${z.format()}"

    private fun Float.format(): String = String.format(Locale.CHINA, "%+06.2f", this)
}

data class MotionSensorSample(
    val accelerometer: Vector3? = null,
    val gyroscope: Vector3? = null,
    val linearAcceleration: Vector3? = null,
    val rotation: Quaternion? = null,       // 设备旋转 (四元数)
    val timestamp: Long = System.currentTimeMillis()
) {
    val hasAnyData: Boolean
        get() = accelerometer != null || gyroscope != null || linearAcceleration != null || rotation != null
}

/**
 * 四元数表示旋转
 * Android Rotation Vector sensor 返回 5个值: x, y, z (旋转轴), w (旋转角), estimatedAccuracy
 */
data class Quaternion(
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float
) {
    fun asFormattedString(): String = "x:${x.format()} y:${y.format()} z:${z.format()} w:${w.format()}"

    private fun Float.format(): String = String.format(Locale.CHINA, "%+06.3f", this)
}
