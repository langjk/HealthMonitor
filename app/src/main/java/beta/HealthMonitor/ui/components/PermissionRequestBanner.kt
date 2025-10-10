package beta.healthmonitor.ui.components

import android.Manifest
import android.os.Build
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import beta.healthmonitor.utils.UsageStatsPermissionHelper
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.MultiplePermissionsState
import com.google.accompanist.permissions.PermissionState
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState

private const val TAG = "PermissionBanner"

/**
 * 统一的权限请求横幅组件
 */
@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PermissionRequestBanner(
    onAllPermissionsGranted: () -> Unit
) {
    val context = LocalContext.current

    // 应用使用统计权限状态
    var hasUsageStatsPermission by remember { mutableStateOf(UsageStatsPermissionHelper.hasUsageStatsPermission(context)) }

    // 位置权限
    val locationPermissionsState = rememberMultiplePermissionsState(
        permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    )

    // 活动识别权限 (Android 10+)
    val activityRecognitionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        rememberPermissionState(Manifest.permission.ACTIVITY_RECOGNITION)
    } else {
        null
    }

    // 蓝牙权限 (Android 12+)
    val bluetoothState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        rememberMultiplePermissionsState(
            permissions = listOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        )
    } else {
        null
    }

    var hasRequestedInitial by rememberSaveable { mutableStateOf(false) }

    // 自动请求权限
    LaunchedEffect(Unit) {
        Log.d(TAG, "LaunchedEffect triggered, hasRequestedInitial=$hasRequestedInitial")
        if (!hasRequestedInitial) {
            hasRequestedInitial = true
            // 先请求位置权限
            if (locationPermissionsState.allPermissionsGranted.not()) {
                Log.d(TAG, "Requesting location permissions")
                locationPermissionsState.launchMultiplePermissionRequest()
            } else {
                Log.d(TAG, "Location permissions already granted")
            }
        }
    }

    // 检查所有权限是否已授予
    LaunchedEffect(
        locationPermissionsState.allPermissionsGranted,
        activityRecognitionState?.status,
        bluetoothState?.allPermissionsGranted
    ) {
        val locationGranted = locationPermissionsState.allPermissionsGranted
        val activityGranted = activityRecognitionState == null || activityRecognitionState.status == PermissionStatus.Granted
        val bluetoothGranted = bluetoothState == null || bluetoothState.allPermissionsGranted

        Log.d(TAG, "Permission status check: location=$locationGranted, activity=$activityGranted, bluetooth=$bluetoothGranted")

        val allGranted = locationGranted && activityGranted && bluetoothGranted

        if (allGranted) {
            Log.d(TAG, "All permissions granted, calling onAllPermissionsGranted()")
            onAllPermissionsGranted()
        } else {
            Log.d(TAG, "Not all permissions granted yet")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 位置权限横幅
        if (!locationPermissionsState.allPermissionsGranted) {
            PermissionBannerCard(
                title = "需要位置权限",
                description = "用于采集GPS定位数据 (每3分钟)",
                onGrant = { locationPermissionsState.launchMultiplePermissionRequest() }
            )
        }

        // 活动识别权限横幅
        if (activityRecognitionState != null && activityRecognitionState.status != PermissionStatus.Granted) {
            PermissionBannerCard(
                title = "需要活动识别权限",
                description = "用于采集计步器数据",
                onGrant = { activityRecognitionState.launchPermissionRequest() }
            )
        }

        // 蓝牙权限横幅
        if (bluetoothState != null && !bluetoothState.allPermissionsGranted) {
            PermissionBannerCard(
                title = "需要蓝牙权限",
                description = "用于扫描和读取蓝牙设备信息及信号强度",
                onGrant = { bluetoothState.launchMultiplePermissionRequest() }
            )
        }

        // 应用使用统计权限横幅
        if (!hasUsageStatsPermission) {
            PermissionBannerCard(
                title = "需要应用使用统计权限",
                description = "用于采集所有应用的前后台使用时间（每分钟统计一次）",
                onGrant = {
                    UsageStatsPermissionHelper.requestUsageStatsPermission(context)
                    // 延迟重新检查权限状态
                    hasUsageStatsPermission = UsageStatsPermissionHelper.hasUsageStatsPermission(context)
                }
            )
        }
    }
}

@Composable
private fun PermissionBannerCard(
    title: String,
    description: String,
    onGrant: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
            )
            Button(onClick = onGrant) {
                Text(text = "授予权限")
            }
        }
    }
}
