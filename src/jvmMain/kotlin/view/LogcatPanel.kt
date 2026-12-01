package view

import config.LogFilterPreset
import LogcatManager
import Repository
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import data.LogLevel
import data.LogcatEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import theme.SteelSpacing
import theme.SteelProtocolFonts

private fun logLevelColor(level: LogLevel): Color = when (level) {
    LogLevel.VERBOSE -> Color(0xFF999999)
    LogLevel.DEBUG -> Color(0xFF4A9EDB)
    LogLevel.INFO -> Color(0xFF48BB31)
    LogLevel.WARN -> Color(0xFFBBBB23)
    LogLevel.ERROR -> Color(0xFFFF6B68)
    LogLevel.FATAL -> Color(0xFFFF0000)
    LogLevel.UNKNOWN -> Color(0xFF999999)
}

@Composable
fun LogcatPanel(repository: Repository) {
    val scope = rememberCoroutineScope()
    val logcat = repository.logcat

    // 过滤防抖
    var pendingFilter by remember { mutableStateOf(logcat.logcatTagFilter) }

    LaunchedEffect(pendingFilter) {
        delay(300)
        logcat.logcatTagFilter = pendingFilter
        logcat.applyFilter()
    }

    // 预设管理
    var showPresetDialog by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<LogFilterPreset?>(null) }
    var showPresetMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        // 工具栏第一行
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SteelSpacing.sm, vertical = SteelSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 启停按钮
            IconButton(onClick = {
                if (logcat.isLogcatRunning) {
                    logcat.stopLogcat()
                } else {
                    logcat.startLogcat()
                }
            }) {
                if (logcat.isLogcatRunning) {
                    Icon(Icons.Rounded.Close, contentDescription = "停止", tint = Color.Red)
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "启动", tint = Color(0xFF48BB31))
                }
            }
            // 清除
            IconButton(onClick = { logcat.clearLogcat() }) {
                Icon(Icons.Rounded.Delete, contentDescription = "清除")
            }
            // 导出
            TextButton(onClick = { logcat.exportLogcat() }) {
                Text("导出", fontSize = 12.sp)
            }

            Spacer(Modifier.width(SteelSpacing.md))

            // 日志级别选择
            Text("级别:", fontSize = 12.sp)
            Spacer(Modifier.width(SteelSpacing.xs))
            LogLevelSelector(
                currentLevel = logcat.logcatMinLevel,
                onLevelSelected = {
                    logcat.logcatMinLevel = it
                    logcat.applyFilter()
                }
            )

            Spacer(Modifier.weight(1f))

            // 预设选择器
            Box {
                OutlinedButton(onClick = { showPresetMenu = true }) {
                    Text(
                        logcat.selectedPreset?.name ?: "无预设",
                        fontSize = 12.sp
                    )
                }
                DropdownMenu(
                    expanded = showPresetMenu,
                    onDismissRequest = { showPresetMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("无预设") },
                        onClick = {
                            showPresetMenu = false
                            logcat.clearFilterPreset()
                            pendingFilter = ""
                        }
                    )
                    Divider()
                    // 当前包名关联的预设 + 通用预设
                    val relevantPresets = logcat.logFilterPresets.filter {
                        it.packageName.isEmpty() || it.packageName == repository.packageName
                    }
                    relevantPresets.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${preset.name}${if (preset.packageName.isEmpty()) " (通用)" else ""}",
                                    fontSize = 12.sp
                                )
                            },
                            onClick = {
                                showPresetMenu = false
                                logcat.applyFilterPreset(preset)
                                pendingFilter = preset.effectivePattern
                            }
                        )
                    }
                    Divider()
                    DropdownMenuItem(
                        text = { Text("管理预设...", fontSize = 12.sp) },
                        onClick = {
                            showPresetMenu = false
                            showPresetDialog = true
                        }
                    )
                }
            }
        }

        // 工具栏第二行：正则过滤
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SteelSpacing.sm, vertical = SteelSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = pendingFilter,
                onValueChange = { pendingFilter = it },
                placeholder = { Text("正则过滤 (匹配 tag 和 message)", fontSize = 12.sp) },
                modifier = Modifier.weight(1f),
                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
                singleLine = true
            )
            Spacer(Modifier.width(SteelSpacing.sm))
            val countText by remember {
                derivedStateOf {
                    "${logcat.filteredLogcatEntries.size}/${logcat.logcatEntries.size}"
                }
            }
            Text(
                countText,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.widthIn(min = 80.dp),
                maxLines = 1
            )
            Spacer(Modifier.width(SteelSpacing.xs))
            // 保存当前过滤为预设
            IconButton(
                onClick = { editingPreset = LogFilterPreset(name = "", packageName = repository.packageName) },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "保存为预设", modifier = Modifier.size(18.dp))
            }
        }

        Divider()

        // 日志列表
        LogcatList(
            entries = logcat.filteredLogcatEntries,
            highlightPattern = logcat.logcatTagFilter,
            isRunning = logcat.isLogcatRunning
        )
    }

    // 预设管理对话框
    if (showPresetDialog) {
        PresetManageDialog(
            presets = logcat.logFilterPresets,
            onEdit = { preset ->
                showPresetDialog = false
                editingPreset = preset
            },
            onDelete = { id -> logcat.deleteFilterPreset(id) },
            onDismiss = { showPresetDialog = false }
        )
    }

    // 新增/编辑预设对话框
    editingPreset?.let { preset ->
        PresetEditDialog(
            title = if (preset.name.isEmpty()) "新增预设" else "编辑预设",
            initial = preset.copy(
                tagPattern = if (preset.name.isEmpty()) logcat.logcatTagFilter else preset.tagPattern,
                minLevel = if (preset.name.isEmpty()) logcat.logcatMinLevel.name else preset.minLevel
            ),
            onConfirm = { updated ->
                if (preset.name.isEmpty()) {
                    logcat.addFilterPreset(updated)
                } else {
                    logcat.updateFilterPreset(preset.id, updated)
                }
                editingPreset = null
            },
            onDismiss = { editingPreset = null }
        )
    }
}

@Composable
private fun LogLevelSelector(
    currentLevel: LogLevel,
    onLevelSelected: (LogLevel) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val levels = listOf(
        LogLevel.VERBOSE, LogLevel.DEBUG, LogLevel.INFO,
        LogLevel.WARN, LogLevel.ERROR, LogLevel.FATAL
    )

    Box {
        FilterChip(
            selected = currentLevel != LogLevel.VERBOSE,
            onClick = { expanded = true },
            label = { Text(currentLevel.label, fontSize = 12.sp, color = logLevelColor(currentLevel)) }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            levels.forEach { level ->
                DropdownMenuItem(
                    text = { Text(level.label, color = logLevelColor(level)) },
                    onClick = {
                        expanded = false
                        onLevelSelected(level)
                    }
                )
            }
        }
    }
}

@Composable
private fun LogcatList(
    entries: List<LogcatEntry>,
    highlightPattern: String,
    isRunning: Boolean
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // 自动滚动到底部
    var autoScroll by remember { mutableStateOf(true) }

    // 检测用户是否手动向上滚动
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            val lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val totalItems = listState.layoutInfo.totalItemsCount
            autoScroll = lastVisibleIndex >= totalItems - 3
        }
    }

    // 新条目到达时自动滚动
    LaunchedEffect(entries.size) {
        if (autoScroll && entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.size - 1)
        }
    }

    // 缓存高亮正则
    val highlightRegex = remember(highlightPattern) {
        if (highlightPattern.isEmpty()) null
        else try { Regex(highlightPattern, RegexOption.IGNORE_CASE) } catch (_: Exception) { null }
    }

    SelectionContainer {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = SteelSpacing.xs)
        ) {
            items(entries.size, key = { it }) { index ->
                val entry = entries[index]
                LogcatRow(entry, highlightRegex)
            }
        }
    }

    // 回到底部按钮
    if (!autoScroll && isRunning) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            FloatingActionButton(
                onClick = {
                    autoScroll = true
                    scope.launch {
                        if (entries.isNotEmpty()) {
                            listState.animateScrollToItem(entries.size - 1)
                        }
                    }
                },
                modifier = Modifier.padding(SteelSpacing.md).size(36.dp)
            ) {
                Text("↓", fontSize = 16.sp)
            }
        }
    }
}

@Composable
private fun LogcatRow(entry: LogcatEntry, highlightRegex: Regex?) {
    val levelColor = logLevelColor(entry.level)
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = Color.Gray, fontSize = 11.sp)) {
            append(entry.timestamp)
        }
        append(" ")
        withStyle(
            SpanStyle(
                color = levelColor,
                fontSize = 11.sp,
                fontWeight = if (entry.level == LogLevel.FATAL) FontWeight.Bold else FontWeight.Normal
            )
        ) {
            append(entry.level.label)
        }
        append(" ")
        withStyle(SpanStyle(color = levelColor, fontSize = 11.sp)) {
            append(entry.tag)
        }
        append(": ")
        if (highlightRegex != null) {
            appendHighlightedRegex(entry.message, highlightRegex)
        } else {
            withStyle(SpanStyle(fontSize = 11.sp)) {
                append(entry.message)
            }
        }
    }

    Text(
        text = text,
        fontFamily = SteelProtocolFonts.monospace,
        modifier = Modifier.fillMaxWidth().padding(vertical = SteelSpacing.xxs)
    )
}

private fun AnnotatedString.Builder.appendHighlightedRegex(text: String, regex: Regex) {
    var lastEnd = 0
    for (match in regex.findAll(text)) {
        if (match.range.first > lastEnd) {
            withStyle(SpanStyle(fontSize = 11.sp)) {
                append(text.substring(lastEnd, match.range.first))
            }
        }
        withStyle(SpanStyle(fontSize = 11.sp, background = Color(0x60FFFF00))) {
            append(match.value)
        }
        lastEnd = match.range.last + 1
    }
    if (lastEnd < text.length) {
        withStyle(SpanStyle(fontSize = 11.sp)) {
            append(text.substring(lastEnd))
        }
    }
}

// === 预设管理对话框 ===

@Composable
private fun PresetManageDialog(
    presets: List<LogFilterPreset>,
    onEdit: (LogFilterPreset) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("管理过滤预设") },
        text = {
            Column(Modifier.widthIn(min = 300.dp)) {
                if (presets.isEmpty()) {
                    Text("暂无预设", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    presets.forEach { preset ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = SteelSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(preset.name, fontSize = 14.sp)
                                Text(
                                    buildString {
                                        if (preset.packageName.isNotEmpty()) append("包名: ${preset.packageName}  ")
                                        val pattern = preset.effectivePattern
                                        if (pattern.isNotEmpty()) append("正则: $pattern  ")
                                        if (preset.minLevel != "VERBOSE") append("级别≥${preset.minLevel}")
                                    },
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onEdit(preset) }) {
                                Text("编辑", fontSize = 12.sp)
                            }
                            TextButton(onClick = { onDelete(preset.id) }) {
                                Text("删除", fontSize = 12.sp, color = Color.Red)
                            }
                        }
                        Divider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
private fun PresetEditDialog(
    title: String,
    initial: LogFilterPreset,
    onConfirm: (LogFilterPreset) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var packageName by remember { mutableStateOf(initial.packageName) }
    var pattern by remember { mutableStateOf(initial.effectivePattern) }
    var minLevel by remember { mutableStateOf(initial.minLevel) }
    var levelExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("预设名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(SteelSpacing.sm))
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("关联包名 (空=通用)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(SteelSpacing.sm))
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("正则过滤") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(SteelSpacing.sm))

                // 日志级别下拉
                Box {
                    OutlinedTextField(
                        value = minLevel,
                        onValueChange = {},
                        label = { Text("最低日志级别") },
                        readOnly = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    // 透明覆盖层使整个输入框可点击
                    Box(
                        Modifier.matchParentSize().background(Color.Transparent)
                            .let { mod ->
                                mod
                            }
                    ) {
                        TextButton(
                            onClick = { levelExpanded = true },
                            modifier = Modifier.fillMaxSize()
                        ) {}
                    }
                    DropdownMenu(expanded = levelExpanded, onDismissRequest = { levelExpanded = false }) {
                        listOf("VERBOSE", "DEBUG", "INFO", "WARN", "ERROR", "FATAL").forEach { level ->
                            DropdownMenuItem(
                                text = { Text(level) },
                                onClick = {
                                    minLevel = level
                                    levelExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        initial.copy(
                            name = name,
                            packageName = packageName,
                            tagPattern = pattern,
                            minLevel = minLevel,
                            keyword = ""
                        )
                    )
                },
                enabled = name.isNotBlank()
            ) {
                Text("确认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
