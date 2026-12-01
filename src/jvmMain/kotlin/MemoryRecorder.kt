import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import command.CommandExecutor
import command.MemoryInfo
import command.dumpSysMemoryInfoFull
import command.toCustomString
import kotlinx.coroutines.*
import log.Logger

class MemoryRecorder(
    private val executor: CommandExecutor,
    private val printToConsole: (String) -> Unit
) {
    companion object {
        private const val TAG = "MemoryRecorder"
    }

    val memoryInfos = mutableListOf<MemoryInfo>()
    val fullMemoryInfos = mutableListOf<Pair<MemoryInfo, List<String>>>()
    var isRecordingPssInfo by mutableStateOf(false)

    private val scope = CoroutineScope(Dispatchers.IO)
    private var recordPssInfoJob: Job? = null

    fun startRecordPssInfo() {
        if (!isRecordingPssInfo) {
            isRecordingPssInfo = true
            recordPssInfoJob = scope.launch {
                while (isActive) {
                    val fullMemoryResult = executor.dumpSysMemoryInfoFull()
                    fullMemoryResult?.let { (memoryInfo, fullResult) ->
                        memoryInfo?.let { info ->
                            memoryInfos.add(info)
                            fullMemoryInfos.add(Pair(info, fullResult))
                            printToConsole(info.toCustomString())
                        }
                    } ?: run {
                        printToConsole("No memory info")
                    }
                    delay(1000)
                }
            }
        }
    }

    fun stopRecordMemory() {
        if (isRecordingPssInfo) {
            isRecordingPssInfo = false
            recordPssInfoJob?.cancel()

            val peakMemoryInfo = memoryInfos.maxByOrNull { it["TOTAL PSS"] ?: 0 }
            val peakFullInfo = fullMemoryInfos.find { it.first == peakMemoryInfo }

            peakMemoryInfo?.let { peak ->
                printToConsole("TOTAL PSS峰值: ${peak.toCustomString()}")

                peakFullInfo?.let { (_, fullResult) ->
                    val timestamp = System.currentTimeMillis()

                    Logger.info(TAG, "=== 峰值内存信息 ===")
                    Logger.info(TAG, "时间戳: $timestamp")
                    Logger.info(TAG, "包名: ${executor.packageName}")
                    Logger.info(TAG, "进程: ${executor.packageAndProcess}")
                    Logger.info(TAG, "峰值 TOTAL PSS: ${peak["TOTAL PSS"]} MB")
                    Logger.info(TAG, "=== 完整 dumpsys meminfo 结果 ===")

                    fullResult.forEach { line ->
                        Logger.info(TAG, line)
                    }

                    Logger.info(TAG, "=== 峰值内存信息结束 ===")
                    printToConsole("峰值内存详情已打印到日志")
                }
            }

            memoryInfos.clear()
            fullMemoryInfos.clear()
        }
    }
}
