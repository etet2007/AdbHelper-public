import command.isValidApplicationId
import config.LogFilterPreset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import command.CommandExecutor
import command.StreamingProcess
import data.LogLevel
import data.LogcatEntry
import data.parseHilogLine
import data.parseLogcatLine
import kotlinx.coroutines.*
import log.Logger
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

class LogcatManager(
    private val executor: CommandExecutor,
    private val getPackageName: () -> String,
    private val getIsHdc: () -> Boolean,
    private val printToConsole: (String) -> Unit
) {
    companion object {
        private const val TAG = "LogcatManager"
        const val MAX_LOGCAT_LINES = 50_000
        const val LOGCAT_FLUSH_INTERVAL_MS = 100L
        const val PID_REFRESH_INTERVAL_MS = 5_000L
    }

    val logcatEntries = mutableStateListOf<LogcatEntry>()
    val filteredLogcatEntries = mutableStateListOf<LogcatEntry>()
    var isLogcatRunning by mutableStateOf(false)
    var logcatTagFilter by mutableStateOf("")
    var logcatMinLevel by mutableStateOf(LogLevel.VERBOSE)

    val logFilterPresets = mutableStateListOf<LogFilterPreset>()
    var selectedPreset by mutableStateOf<LogFilterPreset?>(null)

    private var logcatProcess: StreamingProcess? = null
    private var logcatPid: String = ""
    private val logcatBuffer = mutableListOf<LogcatEntry>()
    private var flushJob: Job? = null
    private var pidRefreshJob: Job? = null
    private var cachedTagRegex: Regex? = null
    private var cachedTagPattern: String = ""

    private val scope = CoroutineScope(Dispatchers.IO)

    fun startLogcat() {
        if (isLogcatRunning) return
        val packageName = getPackageName()
        val isHdc = getIsHdc()
        scope.launch {
            try {
                val parseLine: (String) -> LogcatEntry? = if (isHdc) ::parseHilogLine else ::parseLogcatLine
                val onLine: (String) -> Unit = onLine@{ line ->
                    val entry = parseLine(line) ?: return@onLine
                    synchronized(logcatBuffer) {
                        logcatBuffer.add(entry)
                    }
                }
                val onError: (String) -> Unit = { error ->
                    Logger.info(TAG, "[Logcat Error] $error")
                }

                logcatPid = if (isValidApplicationId(packageName)) getPidForPackage(packageName, isHdc) else ""

                if (logcatPid.isEmpty() && packageName.isNotEmpty()) {
                    printToConsole("无法获取 $packageName 的 PID，将显示全部日志")
                }

                // 清除旧日志缓冲
                if (isHdc) {
                    executor.executeHdcCommand("shell hilog -r")
                } else {
                    executor.executeAdbCommand("logcat -c")
                }

                isLogcatRunning = true

                logcatProcess = buildLogCommand(logcatPid, isHdc, onLine, onError)

                flushJob = scope.launch {
                    while (isActive) {
                        delay(LOGCAT_FLUSH_INTERVAL_MS)
                        flushLogcatBuffer()
                    }
                }

                if (logcatPid.isNotEmpty()) {
                    pidRefreshJob = scope.launch {
                        while (isActive) {
                            delay(PID_REFRESH_INTERVAL_MS)
                            val newPid = getPidForPackage(packageName, isHdc)

                            if (newPid.isNotEmpty() && newPid != logcatPid) {
                                Logger.info(TAG, "PID changed: $logcatPid -> $newPid")
                                logcatPid = newPid
                                logcatProcess?.stop()
                                logcatProcess = buildLogCommand(logcatPid, isHdc, onLine, onError)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Logger.info(TAG, "startLogcat error: $e")
                isLogcatRunning = false
            }
        }
    }

    private fun getPidForPackage(packageName: String, isHdc: Boolean): String {
        return if (isHdc) {
            executor.executeHdcCommand("shell pidof $packageName")
        } else {
            executor.executeAdbCommand("shell pidof $packageName")
        }.firstOrNull()?.trim() ?: ""
    }

    private fun buildLogCommand(
        pid: String,
        isHdc: Boolean,
        onLine: (String) -> Unit,
        onError: (String) -> Unit
    ): StreamingProcess {
        return if (isHdc) {
            val hilogCmd = if (pid.isNotEmpty()) "shell hilog -P $pid" else "shell hilog"
            executor.startStreamingHdcCommand(hilogCmd, onLine, onError)
        } else {
            val logcatCmd = if (pid.isNotEmpty()) "logcat -v threadtime --pid=$pid" else "logcat -v threadtime"
            executor.startStreamingAdbCommand(logcatCmd, onLine, onError)
        }
    }

    fun stopLogcat() {
        isLogcatRunning = false
        logcatProcess?.stop()
        logcatProcess = null
        flushJob?.cancel()
        flushJob = null
        pidRefreshJob?.cancel()
        pidRefreshJob = null
    }

    fun clearLogcat() {
        logcatEntries.clear()
        filteredLogcatEntries.clear()
        synchronized(logcatBuffer) {
            logcatBuffer.clear()
        }
    }

    fun exportLogcat() {
        scope.launch {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss").format(Date())
            val packageName = getPackageName()
            val file = File(executor.toSaveFile, "logcat_${packageName}_$timestamp.txt")
            val lines = filteredLogcatEntries.map { it.raw }
            file.writeText(lines.joinToString("\n"))
            printToConsole("日志已导出到: ${file.absolutePath}")
        }
    }

    private fun flushLogcatBuffer() {
        val toFlush: List<LogcatEntry>
        synchronized(logcatBuffer) {
            if (logcatBuffer.isEmpty()) return
            toFlush = logcatBuffer.toList()
            logcatBuffer.clear()
        }

        if (logcatEntries.size + toFlush.size > MAX_LOGCAT_LINES) {
            val excess = logcatEntries.size + toFlush.size - MAX_LOGCAT_LINES
            if (excess > 0 && excess <= logcatEntries.size) {
                logcatEntries.removeRange(0, excess)
            }
        }
        logcatEntries.addAll(toFlush)

        val filtered = toFlush.filter { matchesFilter(it) }
        if (filtered.isNotEmpty()) {
            filteredLogcatEntries.addAll(filtered)
        }
    }

    fun applyFilter() {
        filteredLogcatEntries.clear()
        filteredLogcatEntries.addAll(logcatEntries.filter { matchesFilter(it) })
    }

    private fun matchesFilter(entry: LogcatEntry): Boolean {
        if (entry.level.ordinal < logcatMinLevel.ordinal) return false

        if (logcatTagFilter.isNotEmpty()) {
            val regex = getTagRegex(logcatTagFilter) ?: return false
            if (!regex.containsMatchIn(entry.tag) && !regex.containsMatchIn(entry.message)) return false
        }

        return true
    }

    private fun getTagRegex(pattern: String): Regex? {
        if (pattern == cachedTagPattern && cachedTagRegex != null) {
            return cachedTagRegex
        }
        return try {
            val regex = Regex(pattern, RegexOption.IGNORE_CASE)
            cachedTagPattern = pattern
            cachedTagRegex = regex
            regex
        } catch (e: Exception) {
            null
        }
    }

    fun applyFilterPreset(preset: LogFilterPreset) {
        selectedPreset = preset
        logcatTagFilter = preset.effectivePattern
        logcatMinLevel = try {
            LogLevel.valueOf(preset.minLevel)
        } catch (_: Exception) {
            LogLevel.VERBOSE
        }
        applyFilter()
    }

    fun clearFilterPreset() {
        selectedPreset = null
        logcatTagFilter = ""
        logcatMinLevel = LogLevel.VERBOSE
        applyFilter()
    }

    fun addFilterPreset(preset: LogFilterPreset) {
        logFilterPresets.add(preset)
    }

    fun updateFilterPreset(id: String, updated: LogFilterPreset) {
        val index = logFilterPresets.indexOfFirst { it.id == id }
        if (index >= 0) {
            logFilterPresets[index] = updated
        }
    }

    fun deleteFilterPreset(id: String) {
        logFilterPresets.removeAll { it.id == id }
        if (selectedPreset?.id == id) {
            selectedPreset = null
        }
    }
}
