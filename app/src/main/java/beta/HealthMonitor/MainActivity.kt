package beta.healthmonitor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import beta.healthmonitor.service.DataCollectionService
import beta.healthmonitor.ui.HealthMonitorApp
import beta.healthmonitor.ui.theme.HealthMonitorTheme
import beta.healthmonitor.utils.BatteryOptimizationHelper
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // 通知权限请求器 (Android 13+)
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startDataCollectionService()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HealthMonitorTheme {
                HealthMonitorApp()
            }
        }

        // 请求电池优化豁免
        requestBatteryOptimizationExemption()

        // 请求通知权限并启动服务
        requestNotificationPermissionAndStartService()
    }

    private fun requestBatteryOptimizationExemption() {
        if (!BatteryOptimizationHelper.isIgnoringBatteryOptimizations(this)) {
            BatteryOptimizationHelper.requestIgnoreBatteryOptimizations(this)
        }
    }

    private fun requestNotificationPermissionAndStartService() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 需要通知权限
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    startDataCollectionService()
                }
                else -> {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            startDataCollectionService()
        }
    }

    private fun startDataCollectionService() {
        DataCollectionService.startService(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        // 注意：不在这里停止服务，让服务持续运行
        // 如果需要停止服务，应该通过UI按钮显式调用
    }
}

@Preview(showBackground = true)
@Composable
private fun AppPreview() {
    HealthMonitorTheme {
        HealthMonitorApp()
    }
}
