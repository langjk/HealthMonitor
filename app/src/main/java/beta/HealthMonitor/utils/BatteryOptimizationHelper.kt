package beta.healthmonitor.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log

/**
 * 电池优化管理工具
 *
 * 用于请求系统豁免电池优化，确保后台服务不被杀死
 */
object BatteryOptimizationHelper {
    private const val TAG = "BatteryOptimization"

    /**
     * 检查是否已豁免电池优化
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val packageName = context.packageName
            val isIgnoring = powerManager.isIgnoringBatteryOptimizations(packageName)
            Log.d(TAG, "Is ignoring battery optimizations: $isIgnoring")
            return isIgnoring
        }
        return true
    }

    /**
     * 请求豁免电池优化
     *
     * 注意：这会打开系统设置页面，需要用户手动操作
     */
    fun requestIgnoreBatteryOptimizations(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!isIgnoringBatteryOptimizations(context)) {
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                    Log.d(TAG, "Requesting battery optimization exemption")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to request battery optimization exemption", e)
                    // 如果上面的方式失败，打开电池优化设置页面
                    openBatteryOptimizationSettings(context)
                }
            }
        }
    }

    /**
     * 打开电池优化设置页面
     */
    private fun openBatteryOptimizationSettings(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            context.startActivity(intent)
            Log.d(TAG, "Opened battery optimization settings")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open battery optimization settings", e)
        }
    }
}
