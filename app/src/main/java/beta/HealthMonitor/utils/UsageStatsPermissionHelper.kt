package beta.healthmonitor.utils

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.util.Log

/**
 * 应用使用统计权限管理工具
 *
 * 用于检查和请求 PACKAGE_USAGE_STATS 权限
 * 这是系统级特殊权限，需要引导用户到设置页面手动授予
 */
object UsageStatsPermissionHelper {
    private const val TAG = "UsageStatsPermission"

    /**
     * 检查是否已授予应用使用统计权限
     *
     * 使用 AppOpsManager 检查权限状态
     * 不能使用 ContextCompat.checkSelfPermission，因为这是特殊权限
     */
    fun hasUsageStatsPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            // Android 5.0 以下不支持
            return false
        }

        try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps?.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps?.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }

            val hasPermission = mode == AppOpsManager.MODE_ALLOWED
            Log.d(TAG, "Usage stats permission: $hasPermission")
            return hasPermission
        } catch (e: Exception) {
            Log.e(TAG, "Failed to check usage stats permission", e)
            return false
        }
    }

    /**
     * 请求应用使用统计权限
     *
     * 打开系统设置页面，引导用户手动授予权限
     * 用户需要在"使用权限访问权限"列表中找到本应用并开启
     */
    fun requestUsageStatsPermission(context: Context) {
        try {
            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            context.startActivity(intent)
            Log.d(TAG, "Opened usage stats settings")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to open usage stats settings", e)
        }
    }
}
