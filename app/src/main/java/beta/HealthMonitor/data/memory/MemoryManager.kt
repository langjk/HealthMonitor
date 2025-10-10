package beta.healthmonitor.data.memory

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class MemoryManager {
    private val storage = linkedMapOf<MemoryCategory, MutableList<MemoryRecord>>()
    private val usageState = MutableStateFlow(MemoryUsageSnapshot.empty())
    private val lock = Any()
    private var baselineMemory: Long? = null
    private var lastActualMemory: Long? = null
    private var measureJob: Job? = null
    private var snapshotUpdateJob: Job? = null
    private val measureScope = CoroutineScope(Dispatchers.Default)

    companion object {
        private const val TAG = "MemoryManager"
        private const val MEASURE_INTERVAL_MS = 5000L        // 5秒测量一次实际内存
        private const val SNAPSHOT_UPDATE_INTERVAL_MS = 1000L  // 1秒更新一次快照统计

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
            val gb = mb / 1024.0
            return String.format(Locale.US, "%.1f GB", gb)
        }
    }

    init {
        // 启动后台测量任务，避免阻塞主线程
        startBackgroundMeasurement()
        // 启动定期快照更新任务
        startSnapshotUpdateTask()
    }

    fun observeUsage(): StateFlow<MemoryUsageSnapshot> = usageState.asStateFlow()

    fun record(category: MemoryCategory, record: MemoryRecord) {
        // 只添加记录，不触发快照更新（快照更新由定时任务处理）
        synchronized(lock) {
            val records = storage.getOrPut(category) { mutableListOf() }
            records.add(record)
        }
    }

    fun preview(category: MemoryCategory): List<MemoryRecord> = synchronized(lock) {
        storage[category]?.toList().orEmpty()
    }

    fun clear(category: MemoryCategory? = null) {
        synchronized(lock) {
            if (category == null) {
                storage.clear()
                baselineMemory = null
                lastActualMemory = null
            } else {
                storage.remove(category)
            }
            updateSnapshotLocked()
        }
    }

    fun clearAll() = clear(null)

    /**
     * 后台定期更新快照统计
     * 每1秒在后台线程执行一次，避免阻塞主线程
     */
    private fun startSnapshotUpdateTask() {
        snapshotUpdateJob = measureScope.launch {
            while (isActive) {
                try {
                    delay(SNAPSHOT_UPDATE_INTERVAL_MS)
                    // 在后台线程更新快照
                    synchronized(lock) {
                        updateSnapshotLocked()
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Snapshot update failed", e)
                }
            }
        }
    }

    /**
     * 后台定期测量实际内存占用
     * 避免在主线程调用 System.gc() 和 Thread.sleep()
     */
    private fun startBackgroundMeasurement() {
        measureJob = measureScope.launch {
            while (isActive) {
                try {
                    // 后台线程执行GC和测量
                    measureActualMemoryInBackground()
                    delay(MEASURE_INTERVAL_MS)
                } catch (e: Exception) {
                    Log.e(TAG, "Background measurement failed", e)
                }
            }
        }
    }

    private suspend fun measureActualMemoryInBackground() {
        try {
            // 1. 强制GC并获取当前内存（在后台线程）
            System.gc()
            delay(100)  // 使用协程delay而非Thread.sleep

            val runtime = Runtime.getRuntime()
            val currentMemory = runtime.totalMemory() - runtime.freeMemory()

            // 2. 如果是第一次测量，记录基线
            if (baselineMemory == null) {
                baselineMemory = currentMemory
                Log.d(TAG, "Baseline memory established: ${formatBytes(currentMemory)}")
                return
            }

            // 3. 使用滑动基线：如果当前内存低于基线，说明GC清理了很多，更新基线
            //    这样可以避免基线过高导致delta为负数
            if (currentMemory < baselineMemory!!) {
                Log.d(TAG, "Baseline adjusted: ${formatBytes(baselineMemory!!)} -> ${formatBytes(currentMemory)} (GC cleaned up)")
                baselineMemory = currentMemory
            }

            // 4. 计算相对于基线的增量
            val actualUsed = currentMemory - baselineMemory!!
            lastActualMemory = actualUsed.coerceAtLeast(0)

            Log.d(TAG, "Memory measurement: baseline=${formatBytes(baselineMemory!!)}, " +
                      "current=${formatBytes(currentMemory)}, " +
                      "delta=${formatBytes(lastActualMemory!!)}")

            // 5. 更新快照（使用缓存的测量值）
            // 注意：不需要在这里更新，因为有定时更新任务
        } catch (e: Exception) {
            Log.e(TAG, "Failed to measure actual memory", e)
        }
    }

    private fun updateSnapshotLocked() {
        if (storage.isEmpty()) {
            usageState.value = MemoryUsageSnapshot.empty()
            return
        }

        val entries = storage.map { (category, records) ->
            val totalBytes = records.sumOf { it.sizeBytes.toLong() }.coerceAtLeast(0)
            val lastPreview = records.lastOrNull()?.preview
            MemoryUsageEntry(
                category = category,
                recordCount = records.size,
                totalBytes = totalBytes,
                lastPreview = lastPreview
            )
        }.sortedByDescending { it.totalBytes }

        val estimatedTotal = entries.sumOf { it.totalBytes }

        // 使用缓存的实际内存值，不在此处重新测量
        usageState.value = MemoryUsageSnapshot(
            entries = entries,
            estimatedBytes = estimatedTotal,
            actualBytes = lastActualMemory
        )
    }

    fun cleanup() {
        measureJob?.cancel()
        snapshotUpdateJob?.cancel()
    }
}
