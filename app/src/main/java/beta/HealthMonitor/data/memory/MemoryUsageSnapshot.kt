package beta.healthmonitor.data.memory

data class MemoryUsageEntry(
    val category: MemoryCategory,
    val recordCount: Int,
    val totalBytes: Long,
    val lastPreview: String?
)

data class MemoryUsageSnapshot(
    val entries: List<MemoryUsageEntry>,
    val estimatedBytes: Long,      // 估算的内存占用
    val actualBytes: Long? = null  // 实际的内存占用（通过GC测量）
) {
    val totalRecords: Int = entries.sumOf { it.recordCount }

    // 实际占用与估算的比例
    val actualToEstimatedRatio: Float? = if (actualBytes != null && estimatedBytes > 0) {
        actualBytes.toFloat() / estimatedBytes
    } else null

    companion object {
        fun empty() = MemoryUsageSnapshot(emptyList(), estimatedBytes = 0, actualBytes = null)
    }
}
