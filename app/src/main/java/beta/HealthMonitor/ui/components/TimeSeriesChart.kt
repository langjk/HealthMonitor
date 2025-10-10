package beta.healthmonitor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import beta.healthmonitor.data.history.TimeSeriesDataPoint
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottomAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStartAxis
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis

private const val MAX_VISIBLE_POINTS = 20  // 增加到20个数据点

/**
 * 时序数据折线图组件
 */
@Composable
fun TimeSeriesChart(
    title: String,
    dataPoints: List<TimeSeriesDataPoint>,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        val displayedPoints = remember(dataPoints) {
            if (dataPoints.size > MAX_VISIBLE_POINTS) {
                dataPoints.takeLast(MAX_VISIBLE_POINTS)
            } else {
                dataPoints
            }
        }

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 显示数据点数量和时间范围
                if (displayedPoints.isNotEmpty()) {
                    val timeSpan = if (displayedPoints.size > 1) {
                        val spanSeconds = (displayedPoints.last().timestamp - displayedPoints.first().timestamp) / 1000
                        "${spanSeconds}秒"
                    } else {
                        "实时"
                    }
                    Text(
                        text = "${displayedPoints.size}点 · $timeSpan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }

            if (displayedPoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "暂无数据",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            } else {
                val modelProducer = remember { CartesianChartModelProducer() }

                // 使用LaunchedEffect异步更新图表数据，避免阻塞UI
                LaunchedEffect(displayedPoints.size, displayedPoints.lastOrNull()?.timestamp) {
                    modelProducer.runTransaction {
                        lineSeries {
                            series(displayedPoints.map { it.value })
                        }
                    }
                }

                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(),
                        startAxis = rememberStartAxis(
                            horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Outside
                        ),
                        bottomAxis = rememberBottomAxis()
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    animationSpec = null  // 禁用动画
                )
            }
        }
    }
}

/**
 * 多折线图组件（用于显示XYZ三轴数据）
 */
@Composable
fun MultiSeriesChart(
    title: String,
    seriesData: Map<String, List<Float>>, // 如 "X" -> [1.0, 2.0, ...], "Y" -> [...], "Z" -> [...]
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(
        Color(0xFFE91E63), // Pink for X
        Color(0xFF2196F3), // Blue for Y
        Color(0xFF4CAF50)  // Green for Z
    )
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        val limitedSeriesData = remember(seriesData) {
            seriesData.mapValues { (_, values) ->
                if (values.size > MAX_VISIBLE_POINTS) {
                    values.takeLast(MAX_VISIBLE_POINTS)
                } else {
                    values
                }
            }
        }

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 图例
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    limitedSeriesData.keys.forEachIndexed { index, key ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(colors[index % colors.size])
                            )
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (limitedSeriesData.isEmpty() || limitedSeriesData.values.all { it.isEmpty() }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                ) {
                    Text(
                        text = "暂无数据",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            } else {
                val modelProducer = remember { CartesianChartModelProducer() }

                // 更新图表数据
                LaunchedEffect(limitedSeriesData) {
                    modelProducer.runTransaction {
                        lineSeries {
                            limitedSeriesData.values.forEach { values ->
                                if (values.isNotEmpty()) {
                                    series(values)
                                }
                            }
                        }
                    }
                }

                CartesianChartHost(
                    chart = rememberCartesianChart(
                        rememberLineCartesianLayer(),
                        startAxis = rememberStartAxis(
                            horizontalLabelPosition = VerticalAxis.HorizontalLabelPosition.Outside
                        ),
                        bottomAxis = rememberBottomAxis()
                    ),
                    modelProducer = modelProducer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    animationSpec = null  // 禁用动画
                )
            }
        }
    }
}
