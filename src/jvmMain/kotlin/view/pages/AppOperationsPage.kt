package view.pages

import Repository
import command.getDeviceInfo
import command.getDevices
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import view.PackageNameTextField
import view.QuickCommandPanel
import view.Terminal
import theme.SteelSpacing

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppOperationsPage(repository: Repository) {
    Column(Modifier.fillMaxSize()) {
        // Scrollable content area
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(SteelSpacing.lg)
        ) {
            // Page header with package name input
            PageHeader(repository)

            Spacer(Modifier.height(SteelSpacing.lg))

            // Two-column grid layout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
            ) {
                // Left Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
                ) {
                    ProcessControlsCard(repository)
                    DebugToolsCard(repository)
                }

                // Right Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SteelSpacing.lg)
                ) {
                    AppManagementCard(repository)
                    QuickCommandsCard(repository)
                }
            }
        }

        // Fixed bottom Terminal
        Terminal(repository)
    }
}

@Composable
private fun PageHeader(repository: Repository) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(
                "App Operations",
                style = MaterialTheme.typography.headlineMedium,
                color = colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                Text(
                    "包名:",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
                PackageNameTextField(repository)
            }
        }
    }
}

// region Cards

@Composable
private fun ProcessControlsCard(repository: Repository) {
    SectionCard(
        icon = Icons.Rounded.PowerSettingsNew,
        title = "进程控制"
    ) {
        // Primary actions
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
        ) {
            ActionButton(
                text = "停止应用",
                icon = Icons.Rounded.StopCircle,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                enabled = repository.hasValidPackageName,
                onClick = { repository.executor.stopApp() }
            )
            ActionButton(
                text = "重启应用",
                icon = Icons.Rounded.RestartAlt,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                enabled = repository.hasValidPackageName,
                onClick = { repository.executor.restartApp() }
            )
            ActionButton(
                text = "Kill 进程",
                icon = Icons.Rounded.Cancel,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface,
                enabled = repository.hasValidPackageName,
                onClick = { repository.executor.killProcess() }
            )
        }

        Spacer(Modifier.height(SteelSpacing.md))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(SteelSpacing.sm))

        // ADB Daemon section
        Text(
            "ADB DAEMON",
            fontSize = 10.sp,
            letterSpacing = 0.5.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(SteelSpacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
        ) {
            SmallActionButton(
                text = "ADB Devices",
                icon = Icons.Rounded.Devices,
                onClick = {
                    repository.printToConsole(repository.executor.getDevices().toString())
                    repository.printToConsole(repository.executor.getDeviceInfo().toString())
                }
            )
            SmallActionButton(
                text = "Restart ADB",
                icon = Icons.Rounded.Sync,
                onClick = { repository.executor.restart() }
            )
        }
    }
}

@Composable
private fun DebugToolsCard(repository: Repository) {
    SectionCard(
        icon = Icons.Rounded.BugReport,
        title = "UI 调试"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)) {
            DebugToggleItem(
                title = "显示布局边界",
                subtitle = "debug.layout=true",
                onEnable = { repository.executor.openDebugLayout() },
                onDisable = { repository.executor.closeDebugLayout() }
            )
            DebugToggleItem(
                title = "HWUI 渲染模式",
                subtitle = "debug.hwui.profile=visual_bars",
                onEnable = { repository.executor.openHWUIVisualBars() },
                onDisable = { repository.executor.closeHWUI() }
            )
            SmallActionButton(
                text = "设置调试应用",
                icon = Icons.Rounded.AdsClick,
                enabled = repository.hasValidPackageName,
                onClick = { repository.executor.setDebugApp() }
            )
        }
    }
}

@Composable
private fun AppManagementCard(repository: Repository) {
    SectionCard(
        icon = Icons.Rounded.SettingsApplications,
        title = "应用管理"
    ) {
        val colorScheme = MaterialTheme.colorScheme

        // Grid of management actions
        Column(verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.DeleteSweep,
                    text = "清除数据",
                    enabled = repository.hasValidPackageName,
                    onClick = { repository.executor.clear() }
                )
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.DeleteForever,
                    text = "卸载应用",
                    isDestructive = true,
                    enabled = repository.hasValidPackageName,
                    onClick = { repository.printToConsole(repository.executor.uninstall()) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Block,
                    text = "停止 Monkey",
                    onClick = { repository.executor.stopMonkey() }
                )
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.Wifi,
                    text = "打开 WiFi",
                    onClick = { repository.executor.openWifi() }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.WifiOff,
                    text = "关闭 WiFi",
                    onClick = { repository.executor.closeWifi() }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                GridActionButton(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.DoNotDisturb,
                    text = "不保留活动",
                    onClick = {
                        val result = repository.executor.changeAlwaysFinishActivities()
                        val resultString = when (result) {
                            1 -> "打开"
                            0 -> "关闭"
                            else -> "失败"
                        }
                        repository.printToConsole("不保留活动 $resultString")
                    }
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun QuickCommandsCard(repository: Repository) {
    var showAddDialog by remember { mutableStateOf(false) }

    SectionCard(
        icon = Icons.Rounded.Code,
        title = "快捷命令",
        trailing = {
            IconButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "新增命令",
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    ) {
        QuickCommandPanel(repository, showAddDialog, closeAddDialog = { showAddDialog = false })
    }
}

// endregion

// region Shared Components

@Composable
private fun SectionCard(
    icon: ImageVector,
    title: String,
    trailing: @Composable (() -> Unit)? = null,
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
        Column(
            modifier = Modifier.padding(SteelSpacing.md)
        ) {
            // Card header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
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
                if (trailing != null) {
                    trailing()
                }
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
private fun ActionButton(
    text: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        elevation = ButtonDefaults.buttonElevation(0.dp)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SmallActionButton(
    text: String,
    icon: ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        border = ButtonDefaults.outlinedButtonBorder(true)
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 12.sp, color = colorScheme.onSurface)
    }
}

@Composable
private fun GridActionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    text: String,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(8.dp),
        border = ButtonDefaults.outlinedButtonBorder(true),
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
                tint = if (isDestructive) colorScheme.error else colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text,
                fontSize = 11.sp,
                color = colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DebugToggleItem(
    title: String,
    subtitle: String,
    onEnable: () -> Unit,
    onDisable: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var isChecked by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = ButtonDefaults.outlinedButtonBorder(true)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface
                )
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }
            Switch(
                checked = isChecked,
                onCheckedChange = { checked ->
                    isChecked = checked
                    if (checked) onEnable() else onDisable()
                }
            )
        }
    }
}

// endregion
