package beta.healthmonitor.data.memory

data class MemoryRecord(
    val timestamp: Long,
    val sizeBytes: Int,
    val preview: String
)
