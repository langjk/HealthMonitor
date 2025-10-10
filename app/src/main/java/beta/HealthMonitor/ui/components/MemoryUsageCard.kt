package beta.healthmonitor.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import beta.healthmonitor.data.memory.MemoryCategory
import beta.healthmonitor.data.memory.MemoryManager
import beta.healthmonitor.data.memory.MemoryUsageEntry
import beta.healthmonitor.data.memory.MemoryUsageSnapshot

@Composable
fun MemoryUsageCard(
    snapshot: MemoryUsageSnapshot,
    onClearAll: () -> Unit,
    onClearCategory: (MemoryCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "内存管理",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    // 显示估算值和实际值对比
                    val memoryInfo = buildString {
                        append("预计: ${MemoryManager.formatBytes(snapshot.estimatedBytes)}")
                        if (snapshot.actualBytes != null) {
                            append(" | 实际: ${MemoryManager.formatBytes(snapshot.actualBytes)}")
                            snapshot.actualToEstimatedRatio?.let { ratio ->
                                append(" (${String.format(java.util.Locale.US, "%.1fx", ratio)})")
                            }
                        }
                        append(" · ${snapshot.totalRecords} 条记录")
                    }

                    Text(
                        text = memoryInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (snapshot.actualBytes != null && (snapshot.actualToEstimatedRatio ?: 1f) > 2f) {
                            MaterialTheme.colorScheme.error  // 如果实际占用超过估算2倍，显示为警告色
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                TextButton(
                    onClick = onClearAll,
                    enabled = snapshot.estimatedBytes > 0
                ) {
                    Text(text = "清空全部")
                }
            }

            if (snapshot.entries.isEmpty()) {
                Text(
                    text = "暂无记录，等待传感器数据写入。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            } else {
                snapshot.entries.forEachIndexed { index, entry ->
                    MemoryUsageRow(entry = entry, onClear = { onClearCategory(entry.category) })
                    if (index != snapshot.entries.lastIndex) {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryUsageRow(entry: MemoryUsageEntry, onClear: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = entry.category.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${MemoryManager.formatBytes(entry.totalBytes)} · ${entry.recordCount} 条",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        entry.lastPreview?.let { preview ->
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        TextButton(onClick = onClear) {
            Text(text = "清空该类")
        }
    }
}
