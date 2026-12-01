package view

import Repository
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import command.AppStorageRoot
import command.DeviceDirectoryListing
import command.DeviceDirectoryEntry
import command.appStorageRoots
import command.isValidApplicationId
import command.listDeviceDirectory
import command.nextAvailableDownloadPath
import command.startDeviceDownload
import command.deleteDevicePath
import java.awt.Desktop
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import theme.SteelSpacing

@Composable
fun FileManagerPanel(repository: Repository) {
    val scope = rememberCoroutineScope()
    val packageName = repository.packageName
    var selectedRoot by remember { mutableStateOf<AppStorageRoot?>(null) }
    var listing by remember { mutableStateOf<DeviceDirectoryListing?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DeviceDirectoryEntry?>(null) }
    var activeTransfer by remember { mutableStateOf<command.DeviceDownload?>(null) }
    var transferMessage by remember { mutableStateOf<String?>(null) }
    var downloadedFile by remember { mutableStateOf<File?>(null) }

    fun loadDirectory(path: String) {
        isLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.executor.listDeviceDirectory(path, packageName)
            }
            listing = result
            isLoading = false
        }
    }

    LaunchedEffect(packageName) {
        selectedRoot = null
        listing = null
    }

    val roots = if (isValidApplicationId(packageName)) {
        appStorageRoots(packageName)
    } else {
        emptyList()
    }
    val currentPath = listing?.path ?: selectedRoot?.path
    val canNavigateUp = selectedRoot != null && currentPath != null && currentPath != selectedRoot?.path
    val currentEntries = listing?.entries.orEmpty()
    val listingError = listing?.error

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SteelSpacing.md, vertical = SteelSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("文件管理", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(SteelSpacing.md))
            Text(
                currentPath ?: "选择应用目录",
                modifier = Modifier.weight(1f),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            IconButton(
                onClick = {
                    selectedRoot = null
                    listing = null
                },
                enabled = selectedRoot != null
            ) {
                Icon(Icons.Rounded.Home, contentDescription = "核心目录")
            }
            IconButton(
                onClick = {
                    val rootPath = selectedRoot?.path ?: return@IconButton
                    val parent = currentPath?.substringBeforeLast('/')
                    if (parent != null && parent.length >= rootPath.length) {
                        loadDirectory(parent)
                    }
                },
                enabled = canNavigateUp && !isLoading
            ) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = "返回上级目录")
            }
            IconButton(
                onClick = { currentPath?.let(::loadDirectory) },
                enabled = currentPath != null && !isLoading
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
            }
        }
        HorizontalDivider()

        if (roots.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("请先在顶部工具栏填写有效的应用包名", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Column
        }

        if (selectedRoot == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(SteelSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                Text("应用核心目录", style = MaterialTheme.typography.titleMedium)
                roots.forEach { root ->
                    AssistChip(
                        onClick = {
                            selectedRoot = root
                            listing = null
                            loadDirectory(root.path)
                        },
                        label = { Text("${root.label}  ${root.path}") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                }
            }
            return@Column
        }

        when {
            isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("正在读取目录...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            listingError != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(listingError, color = MaterialTheme.colorScheme.error)
            }
            currentEntries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("目录为空", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(currentEntries, key = { it.path }) { entry ->
                    ListItem(
                        headlineContent = { Text(entry.name) },
                        supportingContent = { Text(entry.path, fontFamily = FontFamily.Monospace) },
                        leadingContent = {
                            Icon(
                                if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null
                            )
                        },
                        trailingContent = {
                            Row {
                                IconButton(
                                    onClick = {
                                        val root = selectedRoot ?: return@IconButton
                                        val destination = nextAvailableDownloadPath(
                                            repository.executor.toSaveFile,
                                            packageName,
                                            root,
                                            entry.path
                                        )
                                        transferMessage = "正在下载 ${entry.name}"
                                        downloadedFile = null
                                        val transfer = try {
                                            repository.executor.startDeviceDownload(entry.path, destination)
                                        } catch (e: Exception) {
                                            transferMessage = "下载失败：${e.message ?: "无法启动 ADB"}"
                                            return@IconButton
                                        }
                                        activeTransfer = transfer
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) { transfer.awaitResult() }
                                            if (activeTransfer === transfer) {
                                                activeTransfer = null
                                                downloadedFile = result.file
                                                transferMessage = result.error ?: "下载完成: ${destination.name}"
                                            }
                                        }
                                    },
                                    enabled = activeTransfer == null
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = "下载 ${entry.name}")
                                }
                                IconButton(onClick = { pendingDelete = entry }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "删除 ${entry.name}")
                                }
                            }
                        },
                        modifier = if (entry.isDirectory) Modifier.clickable { loadDirectory(entry.path) } else Modifier
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    transferMessage?.let { message ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SteelSpacing.md, vertical = SteelSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            if (activeTransfer != null) {
                Button(onClick = {
                    activeTransfer?.stop()
                    activeTransfer = null
                    transferMessage = "已取消下载"
                }) { Text("取消") }
            } else if (downloadedFile != null) {
                Button(onClick = { Desktop.getDesktop().open(downloadedFile!!.parentFile) }) {
                    Text("在 Finder 显示")
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(if (entry.isDirectory) "删除文件夹" else "删除文件") },
            text = {
                Text(
                    if (entry.isDirectory) "将递归删除该文件夹及全部内容：\n${entry.path}"
                    else "将永久删除该文件：\n${entry.path}"
                )
            },
            dismissButton = { Button(onClick = { pendingDelete = null }) { Text("取消") } },
            confirmButton = {
                Button(onClick = {
                    val currentListing = listing
                    pendingDelete = null
                    if (currentListing != null) {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                repository.executor.deleteDevicePath(
                                    entry.path,
                                    packageName,
                                    currentListing.accessMethod,
                                    entry.isDirectory
                                )
                            }
                            loadDirectory(currentListing.path)
                        }
                    }
                }) { Text("删除") }
            }
        )
    }
}
