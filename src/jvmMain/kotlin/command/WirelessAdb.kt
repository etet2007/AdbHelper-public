package command

import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** IPv4 endpoint shown by Android's wireless debugging screen. No implicit port. */
@ConsistentCopyVisibility
data class WirelessEndpoint private constructor(val host: String, val port: Int) {
    val address: String get() = "$host:$port"

    companion object {
        fun parse(value: String): WirelessEndpoint {
            val match = Regex("""(\d{1,3}(?:\.\d{1,3}){3}):(\d{1,5})""").matchEntire(value.trim())
            require(match != null) { "请输入手机显示的 IPv4 地址和端口，例如 192.168.1.8:37123" }
            val host = match.groupValues[1]
            require(host.split('.').all { it.toInt() in 0..255 }) { "IP 地址无效" }
            val port = match.groupValues[2].toInt()
            require(port in 1..65535) { "端口必须在 1–65535 之间" }
            return WirelessEndpoint(host, port)
        }
    }
}

data class WirelessService(val name: String, val endpoint: WirelessEndpoint, val isPairing: Boolean)

fun parseWirelessServices(output: String): List<WirelessService> = output.lineSequence().mapNotNull { line ->
    // Service instance names can contain spaces, e.g. Bonjour's "phone (2)".
    val match = Regex("""^(.+?)\s+(_adb-tls-(?:pairing|connect)\._tcp)\.?\s+(\S+)$""")
        .matchEntire(line.trim()) ?: return@mapNotNull null
    val endpoint = runCatching { WirelessEndpoint.parse(match.groupValues[3]) }.getOrNull() ?: return@mapNotNull null
    WirelessService(match.groupValues[1], endpoint, match.groupValues[2] == "_adb-tls-pairing._tcp")
}.distinct().toList()

data class AdbResult(val exitCode: Int, val output: String, val timedOut: Boolean = false)
data class WirelessActionResult(val success: Boolean, val message: String, val connectedSerial: String? = null)

/** Global ADB commands deliberately do not inherit the currently selected -s device. */
class WirelessAdbClient(
    private val runAdb: (List<String>, String?) -> AdbResult = ::runWirelessAdb
) {
    fun discover(): List<WirelessService> {
        val result = runAdb(listOf("mdns", "services"), null)
        check(result.exitCode == 0 && !result.timedOut) { failure(result) }
        return parseWirelessServices(result.output)
    }

    fun pair(address: String, code: String): WirelessActionResult {
        val endpoint = WirelessEndpoint.parse(address)
        require(Regex("[0-9]{6}").matches(code)) { "请输入手机显示的六位配对码" }
        return pairWithSecret(endpoint, code)
    }

    fun pairQr(session: WirelessQrSession, service: WirelessService): WirelessActionResult {
        require(service.isPairing && service.name == session.serviceName) { "二维码配对服务与当前二维码不匹配，请重新扫码。" }
        return pairWithSecret(service.endpoint, session.secret)
    }

    private fun pairWithSecret(endpoint: WirelessEndpoint, secret: String): WirelessActionResult {
        // stdin keeps the short-lived secret out of the process command line and logs.
        val result = runAdb(listOf("pair", endpoint.address), "$secret\n")
        val success = result.exitCode == 0 && !result.timedOut &&
            result.output.contains("Successfully paired to")
        return WirelessActionResult(success, if (success) "配对成功。请连接下方同一手机的连接服务，或填写无线调试主页的连接地址。" else failure(result))
    }

    fun connectPairedPhone(phone: WirelessService, services: List<WirelessService>): WirelessActionResult {
        // mDNS can retain a refused port alongside a renamed live service.
        // Only try connection endpoints on the host that just completed pairing.
        val candidates = services.filter { !it.isPairing && it.endpoint.host == phone.endpoint.host }
            .distinctBy { it.endpoint }
        var result = WirelessActionResult(false, "配对成功，正在等待手机的无线连接服务…")
        for (candidate in candidates) {
            result = connect(candidate.endpoint.address)
            if (result.success) return result
        }
        return result
    }

    fun connect(address: String): WirelessActionResult {
        val endpoint = WirelessEndpoint.parse(address)
        val result = runAdb(listOf("connect", endpoint.address), null)
        val accepted = result.output.lineSequence().any {
            it.trim() == "connected to ${endpoint.address}" || it.trim() == "already connected to ${endpoint.address}"
        }
        if (result.exitCode != 0 || result.timedOut || !accepted) {
            return WirelessActionResult(false, failure(result))
        }
        val devices = runAdb(listOf("devices"), null)
        if (devices.exitCode != 0 || devices.timedOut) {
            return WirelessActionResult(false, failure(devices))
        }
        val onlineSerials = devices.output.lineSequence().mapNotNull {
            val fields = it.trim().split(Regex("\\s+"))
            fields.firstOrNull()?.takeIf { fields.size >= 2 && fields[1] == "device" }
        }.toSet()
        val selectedSerial = if (endpoint.address in onlineSerials) endpoint.address else {
            // ADB can already have auto-connected this phone under its mDNS service name.
            // Match the full advertised endpoint, not just an arbitrary online phone.
            runCatching { discover() }.getOrDefault(emptyList())
                .filter { !it.isPairing && it.endpoint == endpoint }
                .flatMap { listOf("${it.name}._adb-tls-connect._tcp", "${it.name}._adb-tls-connect._tcp.") }
                .firstOrNull { it in onlineSerials }
        }
        return if (selectedSerial != null) WirelessActionResult(true, "已连接 ${endpoint.address}，可以拖入 APK 安装。", selectedSerial)
        else WirelessActionResult(false, "连接尚未就绪，请确认手机已允许调试，稍后重试。\n${devices.output.trim()}")
    }

    private fun failure(result: AdbResult): String = when {
        result.timedOut -> "ADB 操作超时。请确认同一 WiFi、无线调试已开启，并检查 IP 和端口是否变化。"
        result.output.isBlank() -> "ADB 操作失败（退出码 ${result.exitCode}）。请确认已安装新版 Android SDK Platform Tools。"
        else -> result.output.trim() + "\n请确认无线调试已开启、配对码未过期，且使用了正确的配对或连接端口。"
    }
}

internal fun runWirelessAdb(arguments: List<String>, input: String?): AdbResult {
    // Match the existing application's shell PATH setup, but pass all values as positional
    // arguments instead of interpolating user input into shell source.
    val shell = System.getenv("SHELL") ?: "/bin/sh"
    val options = if (shell.endsWith("zsh")) "-ic" else "-lc"
    val process = try {
        ProcessBuilder(listOf(shell, options, "exec adb \"\$@\"", "adb-helper") + arguments)
            .redirectErrorStream(true).start()
    } catch (e: Exception) {
        return AdbResult(-1, "无法启动 adb：${e.message}")
    }
    val output = StringBuilder()
    val reader = thread(isDaemon = true, name = "wireless-adb-output") {
        try { process.inputStream.bufferedReader().useLines { lines -> lines.forEach { output.appendLine(it) } } }
        catch (_: Exception) { /* Closed on timeout. */ }
    }
    return try {
        process.outputStream.bufferedWriter().use { writer -> if (input != null) writer.write(input) }
        val finished = process.waitFor(20, TimeUnit.SECONDS)
        if (!finished) process.destroyForcibly()
        reader.join(1000)
        AdbResult(if (finished) process.exitValue() else -1, if (reader.isAlive) "" else output.toString(), !finished)
    } catch (e: InterruptedException) {
        Thread.currentThread().interrupt()
        AdbResult(-1, "ADB 操作已取消")
    } catch (e: Exception) {
        AdbResult(-1, "ADB 执行失败：${e.message}")
    } finally {
        process.destroyForcibly()
        process.inputStream.close()
    }
}
