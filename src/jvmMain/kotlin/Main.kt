import config.QuickCommand
import config.readAppConfig
import config.writeAppConfig
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import command.CommandExecutor
import command.DeviceItem
import command.LoggerInterface
import command.getDeviceList
import command.getHdcDeviceList
import command.isValidApplicationId
import config.AppConfig
import kotlinx.coroutines.*
import log.Logger
import theme.App
import view.AppMenuBar
import view.AppNavigationRail
import view.DeviceToolbar
import view.FileManagerPanel
import view.LogcatPanel
import view.Screen
import view.pages.AppOperationsPage
import view.pages.PerformancePage

const val TAG = "main"
fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1300.dp, 750.dp))
    val repository = remember { Repository() }
    val scope = rememberCoroutineScope()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        Logger.error(TAG, "$thread throwable:\n${throwable.stackTraceToString()}")
    }
    Runtime.getRuntime().addShutdownHook(Thread {

    })

    Window(
        state = windowState,
        title = "ADB helper",
        onCloseRequest = ::exitApplication
    ) {
        AppMenuBar(repository, scope)
        App(repository)
    }
}

@Composable
fun MainScreen(repository: Repository) {
    var currentScreen by remember { mutableStateOf(Screen.APP_OPERATIONS) }

    LaunchedEffect(repository.isHdc) {
        if (repository.isHdc && currentScreen == Screen.FILE_MANAGER) {
            currentScreen = Screen.APP_OPERATIONS
        }
    }

    Row(Modifier.fillMaxSize()) {
        // Sidebar Navigation
        AppNavigationRail(currentScreen, repository.isHdc) { currentScreen = it }

        // Main content area
        Column(Modifier.fillMaxSize()) {
            // Top Toolbar
            DeviceToolbar(repository)

            // Page content with keep-alive strategy
            Box(Modifier.fillMaxSize()) {
                Screen.entries.forEach { screen ->
                    key(screen) {
                        Box(
                            if (screen == currentScreen) Modifier.fillMaxSize()
                            else Modifier.requiredSize(0.dp).clipToBounds()
                        ) {
                            when (screen) {
                                Screen.APP_OPERATIONS -> AppOperationsPage(repository)
                                Screen.PERFORMANCE -> PerformancePage(repository)
                                Screen.LOGCAT -> LogcatPanel(repository)
                                Screen.FILE_MANAGER -> FileManagerPanel(repository)
                            }
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(true) {
        onDispose {
            repository.logcat.stopLogcat()
            writeAppConfig(
                AppConfig(
                    repository.command,
                    repository.opsEnv,
                    repository.packageNames,
                    repository.quickCommands.toList(),
                    repository.logcat.logFilterPresets.toList(),
                    repository.contrastMode,
                    repository.densityMode
                )
            )
        }
    }
}

class Repository {
    val executor = CommandExecutor()
    val output = mutableStateListOf("")
    var packageName by mutableStateOf("")
    val packageNames = mutableStateListOf<String>()
    val hasValidPackageName: Boolean
        get() = isValidApplicationId(packageName)

    var command by mutableStateOf("")
    var opsEnv by mutableStateOf("")
    var isRemoteProcess by mutableStateOf(false)
    var isHdc by mutableStateOf(false)

    // 设备管理
    val deviceList = mutableStateListOf<DeviceItem>()
    var selectedDevice by mutableStateOf<DeviceItem?>(null)
    var isLoadingDevices by mutableStateOf(false)
    private val deviceRefreshGeneration = java.util.concurrent.atomic.AtomicInteger()

    // 快捷命令
    val quickCommands = mutableStateListOf<QuickCommand>()

    // 主题和外观
    var contrastMode by mutableStateOf("normal") // normal, medium, high
    var densityMode by mutableStateOf("normal") // compact, normal, comfortable

    // Output console 尺寸（跨页面共享，顶部拖拽调整）
    var consoleExpanded by mutableStateOf(true)
    var consoleHeight by mutableStateOf(200.dp)
    private val scope = CoroutineScope(Dispatchers.IO)
    var job: Job? = null

    // 委托管理器
    val logcat = LogcatManager(
        executor = executor,
        getPackageName = { packageName },
        getIsHdc = { isHdc },
        printToConsole = { printToConsole(it) }
    )

    val memoryRecorder = MemoryRecorder(
        executor = executor,
        printToConsole = { printToConsole(it) }
    )

    companion object {
        const val TAG = "Main"
    }

    init {
        Logger.info(TAG, "Repository [init]")
        val appConfig = readAppConfig()
        appConfig?.let {
            command = it.command
            opsEnv = it.opsEnv
            packageNames.clear()
            packageNames.addAll(it.packageNames)
            quickCommands.clear()
            quickCommands.addAll(it.quickCommands)
            logcat.logFilterPresets.clear()
            logcat.logFilterPresets.addAll(it.logFilterPresets)
            contrastMode = it.contrastMode
            densityMode = it.densityMode
        }
        executor.setLogger(object : LoggerInterface {
            override fun console(message: String) {
                Logger.info(CommandExecutor.TAG, message)
                printToConsole(message)
            }
        })
        // 将耗时的命令调用移到后台，避免阻塞主线程
        scope.launch {
            try {
                printToConsole(executor.version().toString())
            } catch (e: Exception) {
                Logger.info(TAG, "version() error: $e")
            }
            refreshDevices()
        }
    }

    fun refreshDevices(preferredSerial: String? = null) {
        val generation = deviceRefreshGeneration.incrementAndGet()
        val useHdc = isHdc
        isLoadingDevices = true
        scope.launch {
            try {
                val devices = if (useHdc) executor.getHdcDeviceList() else executor.getDeviceList()
                javax.swing.SwingUtilities.invokeLater {
                    if (generation == deviceRefreshGeneration.get() && useHdc == isHdc) {
                        deviceList.clear()
                        deviceList.addAll(devices)
                        val preferred = devices.firstOrNull { it.serial == preferredSerial && it.state == "device" }
                        if (preferred != null) {
                            selectDevice(preferred)
                        } else if (selectedDevice == null || devices.none { it.serial == selectedDevice?.serial }) {
                            selectDevice(devices.firstOrNull { it.state == "device" })
                        }
                    }
                }
            } catch (e: Exception) {
                Logger.info(TAG, "refreshDevices error: $e")
            } finally {
                javax.swing.SwingUtilities.invokeLater {
                    if (generation == deviceRefreshGeneration.get()) isLoadingDevices = false
                }
            }
        }
    }

    fun selectDevice(device: DeviceItem?) {
        selectedDevice = device
        executor.deviceSerial = device?.serial ?: ""
    }

    fun executeQuickCommand(cmd: QuickCommand) {
        if ("{packageName}" in cmd.command && !hasValidPackageName) {
            printToConsole("请先输入有效的应用包名")
            return
        }
        val resolved = cmd.command
            .replace("{packageName}", packageName)
            .replace("{opsEnv}", opsEnv)
            .replace("{deviceSerial}", executor.deviceSerial)

        scope.launch {
            val result = if (isHdc) {
                executor.executeHdcCommand(convertAdbToHdc(resolved))
            } else if (resolved.startsWith("adb ")) {
                executor.executeAdbCommand(resolved.removePrefix("adb "))
            } else {
                executor.executeCommand(resolved)
            }
            printToConsole(result)
        }
    }

    private fun convertAdbToHdc(command: String): String {
        val cmd = command.trim()
        val startServiceRegex = Regex("""^adb\s+shell\s+am\s+startservice\s+-a\s+(\S+)(.*)$""")
        val match = startServiceRegex.find(cmd)
        if (match != null) {
            val action = match.groupValues[1]
            val extras = match.groupValues[2].trim()
            val lastDot = action.lastIndexOf('.')
            if (lastDot > 0) {
                val bundleName = action.substring(0, lastDot)
                val abilityName = action.substring(lastDot + 1)
                val hdcExtras = extras.replace(Regex("""-e\s+"""), "--ps ")
                return "shell aa start -b $bundleName -a $abilityName $hdcExtras".trim()
            }
        }
        if (cmd.startsWith("adb shell ")) {
            return cmd.removePrefix("adb shell ")
                .let { "shell $it" }
        }
        if (cmd.startsWith("adb ")) {
            return cmd.removePrefix("adb ")
        }
        return cmd
    }

    fun addQuickCommand(cmd: QuickCommand) {
        quickCommands.add(cmd)
    }

    fun updateQuickCommand(id: String, updated: QuickCommand) {
        val index = quickCommands.indexOfFirst { it.id == id }
        if (index >= 0) {
            quickCommands[index] = updated
        }
    }

    fun deleteQuickCommand(id: String) {
        quickCommands.removeAll { it.id == id }
    }

    fun changePackageName(name: String) {
        packageName = name
        executor.packageName = packageName
    }

    fun printToConsole(input: String) {
        output.add(0, input)
    }

    fun printToConsole(input: List<String>) {
        output.add(0, input.toString())
    }

    fun deletePackage(name: String) {
        packageNames.remove(name)
        if (packageName == name) {
            changePackageName("")
        }
    }

    fun savePackageName(name: String) {
        if (!packageNames.contains(name) && isValidApplicationId(name)) {
            packageNames.add(name)
        }
    }
}
