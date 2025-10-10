package beta.healthmonitor.data.memory

enum class MemoryCategory(val displayName: String) {
    ACCELEROMETER("加速度计"),
    GYROSCOPE("陀螺仪"),
    LINEAR_ACCELERATION("线性加速度"),
    ROTATION("旋转矢量"),
    LIGHT("光照"),
    BATTERY("电池"),
    STEPS("步数"),
    SCREEN_EVENT("屏幕事件"),
    LOCATION("位置信息"),
    CONNECTIVITY("连接状态"),
    APP_USAGE("应用使用");
}
