package beta.healthmonitor.data.memory

/**
 * 更准确的内存估算器，考虑JVM对象开销和Kotlin数据结构
 *
 * JVM内存布局：
 * - 对象头：12-16字节（Mark Word + Class Pointer）
 * - 引用：4-8字节（根据压缩指针设置）
 * - 对齐：所有对象大小都是8字节的倍数
 */
object MemorySizeEstimator {
    // JVM对象开销
    private const val OBJECT_HEADER = 16  // 对象头（Mark Word + Class Pointer）
    private const val OBJECT_REFERENCE = 4 // 引用指针（假设启用压缩指针）
    private const val ALIGNMENT = 8       // 8字节对齐

    // 基本类型大小
    private const val LONG_BYTES = 8
    private const val FLOAT_BYTES = 4
    private const val INT_BYTES = 4
    private const val CHAR_BYTES = 2

    // MemoryRecord 对象结构：
    // - 对象头：16字节
    // - timestamp (Long): 8字节
    // - sizeBytes (Int): 4字节
    // - preview (String引用): 4字节
    // - 对齐填充：0字节（32字节已对齐）
    private const val MEMORY_RECORD_BASE = OBJECT_HEADER + LONG_BYTES + INT_BYTES + OBJECT_REFERENCE

    // String 对象结构：
    // - 对象头：16字节
    // - value (char[]引用): 4字节
    // - hash (Int): 4字节
    // - 对齐填充：4字节
    private const val STRING_OVERHEAD = OBJECT_HEADER + OBJECT_REFERENCE + INT_BYTES + 4

    // char[] 数组开销：
    // - 对象头：16字节
    // - length (Int): 4字节
    // - 对齐填充：4字节
    private const val CHAR_ARRAY_OVERHEAD = OBJECT_HEADER + INT_BYTES + 4

    // ArrayList 开销：
    // - 对象头：16字节
    // - elementData (Object[]引用): 4字节
    // - size (Int): 4字节
    // - modCount (Int): 4字节
    private const val ARRAYLIST_OVERHEAD = OBJECT_HEADER + OBJECT_REFERENCE + INT_BYTES + INT_BYTES

    // LinkedHashMap.Entry 节点开销：
    // - 对象头：16字节
    // - key引用：4字节
    // - value引用：4字节
    // - next引用：4字节
    // - hash (Int): 4字节
    // - before引用：4字节
    // - after引用：4字节
    private const val LINKED_HASH_MAP_ENTRY = OBJECT_HEADER + 6 * OBJECT_REFERENCE + INT_BYTES

    /**
     * 对齐到8字节边界
     */
    private fun align(size: Int): Int {
        return ((size + ALIGNMENT - 1) / ALIGNMENT) * ALIGNMENT
    }

    /**
     * 计算String的实际内存占用
     */
    private fun stringMemory(length: Int): Int {
        val charArraySize = align(CHAR_ARRAY_OVERHEAD + length * CHAR_BYTES)
        val stringObjectSize = align(STRING_OVERHEAD)
        return stringObjectSize + charArraySize
    }

    /**
     * 标量Float记录（如光照强度）
     * MemoryRecord对象 + preview字符串
     */
    fun scalarFloat(): Int {
        val recordSize = align(MEMORY_RECORD_BASE)
        // 假设preview平均长度为20字符（如 "123.45 lux"）
        val previewSize = stringMemory(20)
        return recordSize + previewSize
    }

    /**
     * 标量Int记录（如电池百分比、步数）
     * MemoryRecord对象 + preview字符串
     */
    fun scalarInt(): Int {
        val recordSize = align(MEMORY_RECORD_BASE)
        // 假设preview平均长度为15字符（如 "1234 steps"）
        val previewSize = stringMemory(15)
        return recordSize + previewSize
    }

    /**
     * 向量Float记录（如加速度计xyz）
     * MemoryRecord对象 + preview字符串
     */
    fun vectorFloat(count: Int): Int {
        val recordSize = align(MEMORY_RECORD_BASE)
        // 假设preview平均长度为40字符（如 "x=1.23, y=4.56, z=7.89"）
        val previewSize = stringMemory(40)
        return recordSize + previewSize
    }

    /**
     * 事件记录（带文本描述）
     * MemoryRecord对象 + preview字符串
     */
    fun event(textLength: Int): Int {
        val recordSize = align(MEMORY_RECORD_BASE)
        val previewSize = stringMemory(textLength)
        return recordSize + previewSize
    }

    /**
     * 字符串长度记录（如位置信息、蓝牙设备）
     * MemoryRecord对象 + preview字符串
     */
    fun stringLength(length: Int): Int {
        val recordSize = align(MEMORY_RECORD_BASE)
        val previewSize = stringMemory(length)
        return recordSize + previewSize
    }

    /**
     * 估算ArrayList的内存开销
     * @param size 当前元素数量
     * @param capacity 内部数组容量（通常是size的1.5倍向上取整）
     */
    fun arrayListOverhead(size: Int, capacity: Int = ((size * 1.5).toInt().coerceAtLeast(10))): Int {
        val listObjectSize = align(ARRAYLIST_OVERHEAD)
        // Object[] 数组：对象头 + length + 引用数组
        val arraySize = align(OBJECT_HEADER + INT_BYTES + 4 + capacity * OBJECT_REFERENCE)
        return listObjectSize + arraySize
    }

    /**
     * 估算LinkedHashMap中单个类别的开销
     */
    fun linkedHashMapEntryOverhead(): Int {
        return align(LINKED_HASH_MAP_ENTRY)
    }

    /**
     * 估算单个MemoryCategory的总开销（包括容器开销）
     * @param recordCount 该类别中的记录数量
     * @param averageRecordSize 平均每条记录的大小
     */
    fun categoryTotalMemory(recordCount: Int, averageRecordSize: Int): Int {
        // 1. LinkedHashMap中的Entry节点
        val mapEntrySize = linkedHashMapEntryOverhead()

        // 2. ArrayList对象及其内部数组
        val listOverhead = arrayListOverhead(recordCount)

        // 3. 所有MemoryRecord对象
        val recordsSize = recordCount * averageRecordSize

        return mapEntrySize + listOverhead + recordsSize
    }
}
