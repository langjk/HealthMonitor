package beta.healthmonitor.data.sensors

data class EnvironmentSensorSample(
    val light: Float? = null,
    val timestamp: Long = System.currentTimeMillis()
) {
    val hasAnyData: Boolean
        get() = light != null
}
