package command

import java.io.File

enum class StorageAccessMethod(val label: String) {
    ADB_SHELL("ADB shell"),
    RUN_AS("run-as")
}

data class AppStorageRoot(
    val label: String,
    val path: String
)

data class DeviceDirectoryEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean
)

data class DeviceDirectoryListing(
    val path: String,
    val entries: List<DeviceDirectoryEntry> = emptyList(),
    val error: String? = null,
    val accessMethod: StorageAccessMethod = StorageAccessMethod.ADB_SHELL
)

fun appStorageRoots(packageName: String): List<AppStorageRoot> = listOf(
    AppStorageRoot("内部存储", "/data/data/$packageName"),
    AppStorageRoot("外部私有", "/sdcard/Android/data/$packageName"),
    AppStorageRoot("外部媒体", "/sdcard/Android/media/$packageName"),
    AppStorageRoot("外部 OBB", "/sdcard/Android/obb/$packageName")
)

fun isValidApplicationId(packageName: String): Boolean =
    Regex("""^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$""").matches(packageName)

fun parseDeviceDirectoryListing(
    path: String,
    lines: List<String>,
    accessMethod: StorageAccessMethod = StorageAccessMethod.ADB_SHELL
): DeviceDirectoryListing {
    val error = lines.firstOrNull { line ->
        line.contains("Permission denied", ignoreCase = true) ||
            line.contains("No such file or directory", ignoreCase = true) ||
            line.startsWith("ls:")
    }
    if (error != null) {
        return DeviceDirectoryListing(path = path, error = error, accessMethod = accessMethod)
    }

    val normalizedPath = path.trimEnd('/')
    val entries = lines.mapNotNull { line ->
        val isDirectory = line.endsWith('/')
        val name = line.removeSuffix("/")
        if (name.isBlank() || name == "." || name == "..") {
            null
        } else {
            DeviceDirectoryEntry(
                name = name,
                path = "$normalizedPath/$name",
                isDirectory = isDirectory
            )
        }
    }
    return DeviceDirectoryListing(path = path, entries = entries, accessMethod = accessMethod)
}

fun nextStorageAccessMethod(
    current: StorageAccessMethod,
    output: List<String>
): StorageAccessMethod? = when {
    current == StorageAccessMethod.ADB_SHELL && output.any {
        it.contains("Permission denied", ignoreCase = true)
    } -> StorageAccessMethod.RUN_AS
    else -> null
}

fun nextAvailableDownloadPath(
    downloadsDirectory: File,
    packageName: String,
    root: AppStorageRoot,
    remotePath: String,
    exists: (File) -> Boolean = File::exists
): File {
    val relativePath = remotePath.removePrefix(root.path).trimStart('/')
    val base = downloadsDirectory
        .resolve("AdbHelper")
        .resolve(packageName)
        .resolve(root.label)
        .resolve(relativePath)
    val parent = base.parentFile
    val name = base.name
    val extensionIndex = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
    val stem = name.substring(0, extensionIndex)
    val extension = name.substring(extensionIndex)
    var index = 0
    var candidate = base
    while (exists(candidate)) {
        index += 1
        candidate = parent.resolve("${stem} (${index})${extension}")
    }
    return candidate
}

fun CommandExecutor.listDeviceDirectory(path: String, packageName: String): DeviceDirectoryListing {
    val adbOutput = executeAdbCommand("shell ls -1Ap ${shellQuote(path)} 2>&1")
    val accessMethod = nextStorageAccessMethod(StorageAccessMethod.ADB_SHELL, adbOutput)
    if (accessMethod == StorageAccessMethod.RUN_AS && path.startsWith("/data/data/$packageName")) {
        return parseDeviceDirectoryListing(
            path = path,
            lines = executeAdbCommand("shell run-as $packageName ls -1Ap ${shellQuote(path)} 2>&1"),
            accessMethod = StorageAccessMethod.RUN_AS
        )
    }
    return parseDeviceDirectoryListing(
        path = path,
        lines = adbOutput
    )
}

fun CommandExecutor.deleteDevicePath(
    path: String,
    packageName: String,
    accessMethod: StorageAccessMethod,
    isDirectory: Boolean
): List<String> {
    val removeCommand = if (isDirectory) "rm -rf" else "rm -f"
    val command = if (accessMethod == StorageAccessMethod.RUN_AS) {
        "shell run-as $packageName $removeCommand ${shellQuote(path)} 2>&1"
    } else {
        "shell $removeCommand ${shellQuote(path)} 2>&1"
    }
    return executeAdbCommand(command)
}

data class DeviceDownloadResult(val file: File? = null, val error: String? = null)

class DeviceDownload internal constructor(
    private val process: StreamingProcess,
    private val destination: File,
    private val output: StringBuffer
) {
    fun stop() = process.stop()

    fun awaitResult(): DeviceDownloadResult {
        val exitCode = process.awaitExit()
        val result = when {
            exitCode != 0 -> DeviceDownloadResult(
                error = "下载失败（退出码 $exitCode）：${output.toString().trim().ifEmpty { "ADB 未返回错误详情" }}"
            )
            !destination.exists() -> DeviceDownloadResult(error = "下载失败：未生成目标文件 ${destination.path}")
            else -> DeviceDownloadResult(file = destination)
        }
        result.error?.let { log.Logger.warn(CommandExecutor.TAG, it) }
        return result
    }
}

fun CommandExecutor.startDeviceDownload(
    remotePath: String,
    destination: File
): DeviceDownload {
    val parent = destination.parentFile
    check(parent == null || parent.isDirectory || parent.mkdirs()) {
        "无法创建下载目录：${parent?.path}"
    }
    val output = StringBuffer()
    val captureOutput: (String) -> Unit = { line ->
        synchronized(output) {
            output.appendLine(line)
            // Keep the latest diagnostics without retaining unbounded progress output.
            if (output.length > 16384) output.delete(0, output.length - 16384)
        }
    }
    val process = startStreamingAdbCommand(
        command = "pull ${shellQuote(remotePath)} ${shellQuote(destination.path)}",
        onLine = captureOutput,
        onError = captureOutput
    )
    return DeviceDownload(process, destination, output)
}

private fun shellQuote(value: String): String = "'${value.replace("'", "'\"'\"'")}'"
