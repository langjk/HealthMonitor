package beta.healthmonitor.data.history

/**
 * 事件记录
 */
data class EventRecord(
    val timestamp: Long,
    val eventType: String,  // 如 "屏幕状态", "应用切换"
    val eventValue: String,  // 如 "亮屏", "微信"
    val details: String? = null
)

/**
 * 事件历史容器
 */
data class EventHistory(
    val maxEvents: Int = 50,
    private val events: MutableList<EventRecord> = mutableListOf()
) {
    fun addEvent(timestamp: Long, eventType: String, eventValue: String, details: String? = null) {
        events.add(0, EventRecord(timestamp, eventType, eventValue, details))
        if (events.size > maxEvents) {
            events.removeLast()
        }
    }

    fun getEvents(): List<EventRecord> = events.toList()

    fun clear() = events.clear()
}
