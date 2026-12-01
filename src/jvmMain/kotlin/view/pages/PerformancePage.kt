package view.pages

import Repository
import command.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import command.toCustomString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import view.Terminal
import theme.SteelSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerformancePage(repository: Repository) {
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        // Scrollable content
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(SteelSpacing.lg)
        ) {
            // Page header
            Text(
                "Performance",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "内存分析 · 文件管理 · 电量统计",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(SteelSpacing.lg))

            // Two-column layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
            ) {
                // Left Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
                ) {
                    MemoryAnalysisCard(repository, scope)
                }

                // Right Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
                ) {
                    FileBatteryCard(repository, scope)
                }
            }
        }

        // Fixed bottom Terminal
        Terminal(repository)
    }
}

@Composable
private fun MemoryAnalysisCard(
    repository: Repository,
    scope: kotlinx.coroutines.CoroutineScope
) {
    PerfSectionCard(
        icon = Icons.Rounded.Memory,
        title = "内存分析"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Analytics,
                    text = "打印内存",
                    enabled = repository.hasValidPackageName,
                    onClick = {
                        repository.printToConsole(
                            repository.executor.dumpSysMemoryInfo()?.toCustomString() ?: "No memory info"
                        )
                    }
                )
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.TrendingUp,
                    text = if (repository.memoryRecorder.isRecordingPssInfo) "停止记录" else "记录峰值",
                    enabled = repository.hasValidPackageName || repository.memoryRecorder.isRecordingPssInfo,
                    isActive = repository.memoryRecorder.isRecordingPssInfo,
                    onClick = {
                        if (repository.memoryRecorder.isRecordingPssInfo) {
                            repository.memoryRecorder.stopRecordMemory()
                        } else {
                            repository.memoryRecorder.startRecordPssInfo()
                        }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Download,
                    text = "Dump 内存",
                    enabled = repository.hasValidPackageName,
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            repository.printToConsole(repository.executor.dumpHeap())
                        }
                    }
                )
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Science,
                    text = "分析 hprof",
                    enabled = repository.hasValidPackageName,
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            repository.printToConsole(repository.executor.analyzeHeapDump())
                        }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.PlaylistAddCheck,
                    text = "Dump+分析",
                    enabled = repository.hasValidPackageName,
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            repository.printToConsole(repository.executor.dumpAndAnalyzeHeap())
                        }
                    }
                )
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Map,
                    text = "SMAP分析",
                    enabled = repository.hasValidPackageName,
                    subtitle = "需root",
                    onClick = {
                        repository.printToConsole(repository.executor.smapAnalysis())
                    }
                )
            }
        }
    }
}

@Composable
private fun FileBatteryCard(
    repository: Repository,
    scope: kotlinx.coroutines.CoroutineScope
) {
    PerfSectionCard(
        icon = Icons.Rounded.FolderOpen,
        title = "文件与电量"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.BugReport,
                    text = "拉取 Trace",
                    onClick = {
                        repository.printToConsole(repository.executor.pullTraces())
                    }
                )
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Folder,
                    text = "拉取文件目录",
                    enabled = repository.hasValidPackageName,
                    onClick = {
                        repository.printToConsole(repository.executor.pullDataFiles())
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.BatteryChargingFull,
                    text = "Reset 电量",
                    onClick = {
                        repository.printToConsole(repository.executor.resetBatteryStats())
                    }
                )
                PerfGridButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Battery5Bar,
                    text = "Dump 电量",
                    onClick = {
                        repository.printToConsole(repository.executor.dumpBatteryStats())
                    }
                )
            }
        }
    }
}

// region Shared Components

@Composable
private fun PerfSectionCard(
    icon: ImageVector,
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surface,
        border = ButtonDefaults.outlinedButtonBorder(true),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(SteelSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = SteelSpacing.sm),
                color = colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
            content()
        }
    }
}

@Composable
private fun PerfGridButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    text: String,
    subtitle: String? = null,
    isActive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(if (subtitle != null) 72.dp else 64.dp),
        shape = RoundedCornerShape(8.dp),
        border = ButtonDefaults.outlinedButtonBorder(true),
        colors = if (isActive) ButtonDefaults.outlinedButtonColors(
            containerColor = colorScheme.primaryContainer.copy(alpha = 0.3f)
        ) else ButtonDefaults.outlinedButtonColors(),
        contentPadding = PaddingValues(SteelSpacing.sm)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text,
                fontSize = 11.sp,
                color = colorScheme.onSurface,
                maxLines = 1
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    fontSize = 9.sp,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                )
            }
        }
    }
}

// endregion
