package view

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.unit.dp
import command.WirelessAdbClient
import command.WirelessQrSession
import command.WirelessService
import kotlinx.coroutines.*

@Composable
fun WirelessQrPairingPanel(client: WirelessAdbClient, onConnected: (String) -> Unit) {
    var session by remember { mutableStateOf(WirelessQrSession.create()) }
    val currentSession = session
    val bitmap = remember(session) { session.qrImage().toComposeImageBitmap() }
    var message by remember(session) { mutableStateOf("等待手机扫码…") }
    var active by remember(session) { mutableStateOf(true) }
    var error by remember(session) { mutableStateOf(false) }
    var paired by remember(session) { mutableStateOf(false) }

    LaunchedEffect(session) {
        active = true
        error = false
        paired = false
        message = "等待手机扫码…（二维码两分钟后过期）"
        var scannedPhone: WirelessService? = null
        try {
            val completed = withTimeoutOrNull(120_000) {
                while (isActive) {
                    val services = runInterruptible(Dispatchers.IO) { client.discover() }
                    if (scannedPhone == null) {
                        val service = services.firstOrNull { it.isPairing && it.name == currentSession.serviceName }
                        if (service != null) {
                            message = "已识别扫码手机，正在配对…"
                            val result = runInterruptible(Dispatchers.IO) { client.pairQr(currentSession, service) }
                            check(result.success) { result.message }
                            scannedPhone = service
                            paired = true
                            message = "配对成功，正在等待手机的无线连接服务…"
                        }
                    }
                    val phone = scannedPhone
                    if (phone != null) {
                        message = "配对成功，正在连接手机…"
                        val result = runInterruptible(Dispatchers.IO) { client.connectPairedPhone(phone, services) }
                        val serial = result.connectedSerial
                        if (serial != null) {
                            onConnected(serial)
                            return@withTimeoutOrNull true
                        }
                        message = "配对成功，连接尚未就绪，正在重试…\n${result.message}"
                    }
                    delay(1500)
                }
                false
            }
            if (completed != true) {
                error = true
                message = if (paired) "手机已配对，但尚未连接。可切换「已配对 / 手动连接」搜索手机，或重新扫码。"
                else "二维码已过期，点击「刷新二维码」重试。请确认手机与电脑处于同一 WiFi。"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = true
            message = "${e.message ?: "扫码配对失败"}\n可刷新二维码重试，或切换到配对码方式。"
        } finally {
            active = false
        }
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("手机打开「开发者选项 → 无线调试 → 使用二维码配对设备」，扫描下方二维码。无需输入 IP，也无需安装手机 App。")
        if (active && !paired) {
            Image(bitmap, "无线 ADB 配对二维码", Modifier.size(220.dp))
        }
        if (active) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(message, style = MaterialTheme.typography.bodySmall,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
        OutlinedButton(onClick = { session = WirelessQrSession.create() }) { Text("刷新二维码") }
        Text("请使用系统无线调试里的扫码入口，普通相机、微信或浏览器扫码无法完成此配对。", style = MaterialTheme.typography.bodySmall)
    }
}
