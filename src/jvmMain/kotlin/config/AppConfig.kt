package config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import kotlinx.serialization.encodeToString
import log.Logger
import java.lang.Exception

@Serializable
data class QuickCommand(
    val id: String = System.currentTimeMillis().toString(),
    val name: String,
    val command: String
)

@Serializable
data class LogFilterPreset(
    val id: String = System.currentTimeMillis().toString(),
    val name: String,
    val packageName: String = "",
    val tagPattern: String = "",
    val minLevel: String = "VERBOSE",
    val keyword: String = "",
) {
    /** 合并 tagPattern 和 keyword 为统一正则（兼容旧配置迁移） */
    val effectivePattern: String
        get() = when {
            tagPattern.isNotEmpty() && keyword.isNotEmpty() -> "$tagPattern|${Regex.escape(keyword)}"
            tagPattern.isNotEmpty() -> tagPattern
            keyword.isNotEmpty() -> Regex.escape(keyword)
            else -> ""
        }
}

@Serializable
data class AppConfig(
    val command: String = "",
    val opsEnv: String = "",
    val packageNames: List<String> = emptyList(),
    val quickCommands: List<QuickCommand> = emptyList(),
    val logFilterPresets: List<LogFilterPreset> = emptyList(),
    val contrastMode: String = "normal", // normal, medium, high
    val densityMode: String = "normal", // compact, normal, comfortable
)

private val json = Json {
    encodeDefaults = true
    ignoreUnknownKeys = true
}
const val TAG = "AppConfig"
fun readAppConfig() : AppConfig? {
    val documentsDir = File(System.getProperty("user.home"), "Documents")
    val appDir = File(documentsDir, "AdbHelper")
    Logger.info(TAG, "[readAppConfig]$appDir")
    if (!appDir.exists()) {
        appDir.mkdirs()
    }
    val file = File(appDir, "config")
    return if (file.exists()) {
        try {
            val content = file.readText()
            json.decodeFromString(content)
        } catch (e: Exception) {
            AppConfig()
        }
    } else {
        AppConfig()
    }
}

fun writeAppConfig(config: AppConfig) {
    val documentsDir = File(System.getProperty("user.home"), "Documents")
    val appDir = File(documentsDir, "AdbHelper")
    if (!appDir.exists()) {
        appDir.mkdirs()
    }
    val file = File(appDir, "config")
    val content = json.encodeToString(config)
    file.writeText(content)
}
