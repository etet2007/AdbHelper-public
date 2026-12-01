package command

import log.Logger
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

class StreamingProcess(
    private val process: Process,
    private val readThread: Thread,
    private val errorThread: Thread
) {
    fun stop() {
        process.destroyForcibly()
        readThread.interrupt()
        errorThread.interrupt()
    }

    // Wait for both readers so the final diagnostic cannot arrive after completion.
    fun awaitExit(): Int {
        val exitCode = process.waitFor()
        readThread.join()
        errorThread.join()
        return exitCode
    }

    val isRunning: Boolean
        get() = process.isAlive
}

class CommandExecutor() {
    companion object {
        const val TAG = "CommandExecutor"
    }

    var packageName = ""

    internal var logger: LoggerInterface? = null

    var isRemoteProcess = false
    var isHdc = false

    var deviceSerial = ""

    var packageAndProcess: String
        get() {
            return "$packageName${if (isRemoteProcess) ":remote" else ""}"
        }
        private set(value) {}

    private fun createProcessBuilder(command: String): ProcessBuilder {
        val shell = System.getenv("SHELL") ?: "/bin/sh"
        val commands: Array<String> = if (shell.contains("zsh")) {
            arrayOf(shell, "-i", "-c", command)  // zsh 使用 -i 而不是 -l
        } else {
            arrayOf("bash", "-l", "-c", command)
        }

        val processBuilder = ProcessBuilder(*commands)
//        val env = processBuilder.environment()
//        val currentPath = env["PATH"] ?: ""
//        if (additionalPaths.isNotEmpty()) {
//            env["PATH"] = "$additionalPaths:$currentPath"
//        }
        return processBuilder
    }

    private fun buildDeviceCommand(tool: String, flag: String, command: String): String {
        return if (deviceSerial.isNotEmpty()) {
            "$tool $flag $deviceSerial $command"
        } else {
            "$tool $command"
        }
    }

    fun executeAdbCommand(command: String): List<String> =
        executeCommand(buildDeviceCommand("adb", "-s", command))

    fun executeCommand(command: String): List<String> {
        val output = mutableListOf<String>()
        try {
            val processBuilder = createProcessBuilder(command)
            val process = processBuilder.start()
            Logger.info(TAG,"[executeCommand]command: $command")

            val reader = BufferedReader(InputStreamReader(process.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.add(line!!)
            }
            process.waitFor()
            process.destroy()
        } catch (e: Exception) {
            Logger.info(TAG,"[executeCommand]e:$e")
        }
        return output
    }

    fun runCommand(
        directory: File = File(System.getProperty("user.dir")),
        vararg arguments: String
    ): String {
        val process = ProcessBuilder(*arguments)
            .directory(directory)
            .start()
            .also { it.waitFor() }

        val output = process.inputStream.bufferedReader().readText()
        if (process.exitValue() != 0) {
            val command = arguments.joinToString(" ")
            val errorOutput = process.errorStream.bufferedReader()
                .readText()
            throw Exception(
                "Failed command: '$command', error output:\n---\n$errorOutput---"
            )
        }
        return output
    }

    fun startStreamingAdbCommand(
        command: String,
        onLine: (String) -> Unit,
        onError: (String) -> Unit = {}
    ): StreamingProcess = startStreamingCommand(buildDeviceCommand("adb", "-s", command), onLine, onError)

    fun executeHdcCommand(command: String): List<String> =
        executeCommand(buildDeviceCommand("hdc", "-t", command))

    fun startStreamingHdcCommand(
        command: String,
        onLine: (String) -> Unit,
        onError: (String) -> Unit = {}
    ): StreamingProcess = startStreamingCommand(buildDeviceCommand("hdc", "-t", command), onLine, onError)

    fun startStreamingCommand(
        command: String,
        onLine: (String) -> Unit,
        onError: (String) -> Unit = {}
    ): StreamingProcess {
        val processBuilder = createProcessBuilder(command)
        val process = processBuilder.start()
        Logger.info(TAG, "[startStreamingCommand]command: $command")

        val readThread = Thread {
            try {
                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    onLine(line!!)
                }
            } catch (_: Exception) {
                // Thread interrupted or stream closed
            }
        }.apply {
            isDaemon = true
            name = "streaming-stdout"
            start()
        }

        val errorThread = Thread {
            try {
                val reader = BufferedReader(InputStreamReader(process.errorStream))
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    onError(line!!)
                }
            } catch (_: Exception) {
                // Thread interrupted or stream closed
            }
        }.apply {
            isDaemon = true
            name = "streaming-stderr"
            start()
        }

        return StreamingProcess(process, readThread, errorThread)
    }

    fun restart(): Unit {
        executeAdbCommand("kill-server")
        executeAdbCommand("start-server")
    }

    fun shell(): List<String> {
        return executeAdbCommand("shell")
    }

    fun version(): List<String> {
        return executeAdbCommand("version")
    }

    fun stopApp(): Unit {
        if (isHdc) {
            executeCommand("hdc shell aa force-stop $packageName")
        } else {
            executeAdbCommand("shell am force-stop $packageName")
        }
    }

    fun restartApp(): Unit {
        if (isHdc) {
            executeCommand("hdc shell aa force-stop $packageName")
            executeCommand("hdc shell aa start -a EntryAbility -b $packageName")
        } else {
            executeAdbCommand("shell am force-stop $packageName")
            executeAdbCommand("shell monkey -p $packageName 1")
        }

    }

    fun killProcess(): Unit {
        executeAdbCommand("root")
        val pid = getPid()
        executeAdbCommand("shell kill $pid")
    }

    fun clear(): List<String> {
        return executeAdbCommand("shell pm clear $packageName")
    }

    fun uninstall(): List<String> {
        return executeAdbCommand("uninstall $packageName")
    }

    fun install(filePath: String): List<String> {
        return executeAdbCommand("install -t -r -d $filePath")
    }

    fun setDebugApp(): Unit {
        if (isHdc) {
            executeCommand("hdc shell aa appdebug -b $packageAndProcess")
        } else {
            executeAdbCommand("shell am set-debug-app -w $packageAndProcess")
        }
    }

    fun openDebugLayout(): Unit {
        executeAdbCommand("shell setprop debug.layout true")
    }

    fun closeDebugLayout(): Unit {
        executeAdbCommand("shell setprop debug.layout false")
    }

    fun openHWUIVisualBars(): Unit {
        executeAdbCommand("shell setprop debug.hwui.profile visual_bars")
    }

    fun closeHWUI(): Unit {
        executeAdbCommand("shell setprop debug.hwui.profile false")
    }

    fun changeAlwaysFinishActivities(): Int {
        val alwaysFinishActivities =
            executeAdbCommand("shell settings get global always_finish_activities").firstOrNull()?.toIntOrNull()
        alwaysFinishActivities?.let {
            val newValue = if (alwaysFinishActivities == 0) {
                1
            } else {
                0
            }
            executeAdbCommand("shell settings put global always_finish_activities $newValue")
            return newValue
        }
        return -1
    }

    fun stopMonkey(): List<String> {
        return executeAdbCommand("shell ps | awk '/com\\.android\\.commands\\.monkey/ { system(\"adb shell kill \" \$2) }'")
    }

    fun openWifi(): List<String> {
        return executeAdbCommand("shell svc wifi enable")
    }

    fun closeWifi(): List<String> {
        return executeAdbCommand("shell svc wifi disable")
    }

    fun scrcpy(): List<String> {
        return executeCommand("scrcpy")
    }

    fun weditor(): List<String> {
        executeCommand("weditor --quit")
        return executeCommand("weditor")
    }

    fun jadxGui(): Unit {
        executeCommand("jadx-gui")
    }

    val toSaveFile = File(System.getProperty("user.home", "")).resolve("Downloads").apply {
        if (!exists()) {
            mkdir()
        }
    }

    /**
     * adb pull /data/local/traces/ ~/Downloads/
     */
    fun pullTraces(): List<String> {
        val pullResult = executeAdbCommand("pull /data/local/traces/ $toSaveFile")
        val removeResult = executeAdbCommand("shell rm -rf /data/local/traces/")
        return pullResult + removeResult + "pullTraces end"
    }

    /**
     * adb pull /storage/emulated/0/Android/data/<package>/files/. ~/Downloads/
     */
    fun pullDataFiles(): List<String> {
        val pullResult = executeAdbCommand("pull /storage/emulated/0/Android/data/$packageName/files/ $toSaveFile")
        return pullResult + "pullDataFiles end"
    }

    fun resetBatteryStats(): List<String> {
        val result = executeAdbCommand("shell dumpsys batterystats --reset")
        return result
    }

    fun dumpBatteryStats(): List<String> {
        val result = executeAdbCommand("shell dumpsys batterystats > batterystats.txt")
        return result
    }

    internal fun getPid(): String {
        val pid = if (isRemoteProcess) {
            executeAdbCommand("shell ps | grep '$packageAndProcess' | awk '{print \$2}'")
        } else {
            executeAdbCommand("shell ps | grep '$packageName' | grep -v 'remote' | awk '{print \$2}'")
        }.first()
        return pid
    }

    fun executePython(scriptPath: String, arguments: String = ""): List<String> {
        return executeCommand("python3 $scriptPath $arguments")
    }

    fun setLogger(logger: LoggerInterface) {
        this.logger = logger
    }
}