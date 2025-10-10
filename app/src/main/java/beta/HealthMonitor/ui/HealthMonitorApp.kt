package beta.healthmonitor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import beta.healthmonitor.data.memory.MemoryCategory
import beta.healthmonitor.data.memory.MemoryUsageSnapshot
import beta.healthmonitor.ui.components.PermissionRequestBanner
import beta.healthmonitor.ui.components.ExpandableSensorCard
import beta.healthmonitor.ui.components.EventListCard
import beta.healthmonitor.ui.components.MemoryUsageCard
import beta.healthmonitor.ui.components.AppUsageListCard
import beta.healthmonitor.ui.model.DashboardState
import beta.healthmonitor.ui.model.SensorMetric
import beta.healthmonitor.ui.model.SensorSection
import beta.healthmonitor.ui.model.SensorStat
import beta.healthmonitor.ui.model.SensorStatus
import beta.healthmonitor.ui.theme.HealthMonitorTheme
import beta.healthmonitor.ui.memory.MemoryViewModel

@Composable
fun HealthMonitorApp(
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val memoryViewModel: MemoryViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val memoryState by memoryViewModel.usage.collectAsStateWithLifecycle()

    Surface(color = MaterialTheme.colorScheme.background) {
        HealthMonitorScreen(
            state = uiState,
            memorySnapshot = memoryState,
            onClearAllMemory = memoryViewModel::clearAll,
            onClearCategory = memoryViewModel::clear,
            onPermissionsGranted = viewModel::onPermissionsGranted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthMonitorScreen(
    state: DashboardState,
    memorySnapshot: MemoryUsageSnapshot,
    onClearAllMemory: () -> Unit,
    onClearCategory: (MemoryCategory) -> Unit,
    onPermissionsGranted: () -> Unit
) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(text = "Health Monitor") },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PermissionRequestBanner(onAllPermissionsGranted = onPermissionsGranted)
            }

            item {
                QuickStatsRow(stats = state.quickStats)
            }

            // 运动传感器
            item {
                val motionSection = state.sections.find { it.title == DashboardState.MOTION_SECTION_TITLE }
                if (motionSection != null) {
                    ExpandableSensorCard(section = motionSection)
                }
            }

            // 环境传感器
            item {
                val envSection = state.sections.find { it.title == DashboardState.ENVIRONMENT_SECTION_TITLE }
                if (envSection != null) {
                    ExpandableSensorCard(section = envSection)
                }
            }

            // 系统状态 - 仅保留屏幕事件
            item {
                val systemSection = state.sections.find { it.title == DashboardState.SYSTEM_SECTION_TITLE }
                if (systemSection != null) {
                    ExpandableSensorCard(
                        section = systemSection,
                        chartContent = {
                            EventListCard(
                                title = "屏幕状态事件",
                                events = state.screenEvents.getEvents()
                            )
                        }
                    )
                }
            }

            // 位置信息 - 无图表
            item {
                val locationSection = state.sections.find { it.title == DashboardState.LOCATION_SECTION_TITLE }
                if (locationSection != null) {
                    ExpandableSensorCard(section = locationSection)
                }
            }

            // 连接状态 - 无图表
            items(state.sections.filter {
                it.title != DashboardState.MOTION_SECTION_TITLE &&
                it.title != DashboardState.ENVIRONMENT_SECTION_TITLE &&
                it.title != DashboardState.SYSTEM_SECTION_TITLE &&
                it.title != DashboardState.LOCATION_SECTION_TITLE &&
                it.title != DashboardState.APP_USAGE_SECTION_TITLE
            }) { section ->
                ExpandableSensorCard(section = section)
            }

            // 应用使用 - 带详细列表
            item {
                val appUsageSection = state.sections.find { it.title == DashboardState.APP_USAGE_SECTION_TITLE }
                if (appUsageSection != null) {
                    ExpandableSensorCard(
                        section = appUsageSection,
                        chartContent = {
                            state.appUsageSample?.let { sample ->
                                AppUsageListCard(apps = sample.getTopApps(10))
                            }
                        }
                    )
                }
            }

            item {
                MemoryUsageCard(
                    snapshot = memorySnapshot,
                    onClearAll = onClearAllMemory,
                    onClearCategory = onClearCategory
                )
            }
        }
    }
}

@Composable
private fun QuickStatsRow(stats: List<SensorStat>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "关键指标",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            stats.forEach { stat ->
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stat.title,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stat.value,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        stat.unit?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SensorSectionCard(section: SensorSection) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            section.description?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                section.metrics.forEach { metric ->
                    SensorMetricRow(metric = metric)
                }
            }
        }
    }
}

@Composable
private fun SensorMetricRow(metric: SensorMetric) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(
            text = metric.label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = metric.value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            StatusChip(status = metric.status)
        }
    }
}

@Composable
private fun StatusChip(status: SensorStatus) {
    val (text, color) = when (status) {
        SensorStatus.Normal -> "正常" to MaterialTheme.colorScheme.secondary
        SensorStatus.Warning -> "注意" to MaterialTheme.colorScheme.tertiary
        SensorStatus.Offline -> "未启用" to MaterialTheme.colorScheme.error
    }
    AssistChip(
        onClick = { },
        label = { Text(text = text) },
        colors = AssistChipDefaults.assistChipColors(
            containerColor = color.copy(alpha = 0.16f),
            labelColor = color
        )
    )
}

@Preview(showBackground = true)
@Composable
private fun HealthMonitorAppPreview() {
    HealthMonitorTheme {
        HealthMonitorScreen(
            state = DashboardState.initial(),
            memorySnapshot = MemoryUsageSnapshot.empty(),
            onClearAllMemory = {},
            onClearCategory = {},
            onPermissionsGranted = {}
        )
    }
}
