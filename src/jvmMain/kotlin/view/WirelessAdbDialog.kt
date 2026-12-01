package view

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import command.WirelessAdbClient
import command.WirelessService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible

@Composable
fun WirelessAdbDialog(onDismiss: () -> Unit, onConnected: (String) -> Unit) {
    val client = remember { WirelessAdbClient() }
    val scope = rememberCoroutineScope()
    var services by remember { mutableStateOf(emptyList<WirelessService>()) }
    var pairingAddress by remember { mutableStateOf("") }
    var connectionAddress by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var pairingMode by remember { mutableStateOf(true) }
    var qrMode by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    fun runAction(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        isError = false
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                isError = true
                message = e.message ?: "操作失败，请重试。"
            } finally { busy = false }
        }
    }

    suspend fun discover() {
        services = runInterruptible(Dispatchers.IO) { client.discover() }
        if (services.isEmpty()) {
            message = "暂未发现设备。请开启手机无线调试；首次连接时保持配对码窗口打开，然后重新搜索。也可手动填写地址。"
        }
    }

    suspend fun connect(address: String) {
        val result = runInterruptible(Dispatchers.IO) { client.connect(address) }
        message = result.message
        isError = !result.success
        result.connectedSerial?.let(onConnected)
    }

    LaunchedEffect(qrMode) { if (!qrMode) runAction { discover() } }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.width(620.dp).heightIn(max = 680.dp),
        title = { Text("连接安卓手机 · WiFi ADB") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("电脑与手机连接同一 WiFi。在手机「开发者选项 → 无线调试」中开启功能。Android 11 及以上支持首次无线配对。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = qrMode, enabled = !busy, onClick = { qrMode = true }, label = { Text("扫码连接") })
                    FilterChip(selected = !qrMode && pairingMode, enabled = !busy, onClick = { qrMode = false; pairingMode = true }, label = { Text("配对码") })
                    FilterChip(selected = !qrMode && !pairingMode, enabled = !busy, onClick = { qrMode = false; pairingMode = false }, label = { Text("已配对 / 手动连接") })
                }
                if (qrMode) {
                    WirelessQrPairingPanel(client, onConnected)
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("局域网设备", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = { runAction { discover() } }, enabled = !busy) { Text("搜索设备") }
                    }
                    services.forEach { service ->
                        OutlinedCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(service.endpoint.address, style = MaterialTheme.typography.bodyMedium)
                                    Text(if (service.isPairing) "等待配对" else "无线连接服务（需先配对）", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton(enabled = !busy, onClick = {
                                    if (service.isPairing) {
                                        pairingMode = true
                                        pairingAddress = service.endpoint.address
                                        code = ""
                                        message = "已填入配对地址，请输入手机上的六位配对码。"
                                        isError = false
                                    } else {
                                        connectionAddress = service.endpoint.address
                                        runAction { connect(service.endpoint.address) }
                                    }
                                }) { Text(if (service.isPairing) "填入配对" else "连接") }
                            }
                        }
                    }
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (message.isNotBlank()) Text(
                        message, style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                    HorizontalDivider()
                    if (pairingMode) {
                        Text("首次连接：输入配对码", style = MaterialTheme.typography.titleSmall)
                        Text("手机点击「使用配对码配对设备」，填写弹窗中的地址与六位码。", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = pairingAddress, onValueChange = { pairingAddress = it },
                            label = { Text("配对 IP:端口") }, placeholder = { Text("192.168.1.8:37123") },
                            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = code, onValueChange = { code = it.take(6) },
                                label = { Text("六位配对码") }, visualTransformation = PasswordVisualTransformation(),
                                singleLine = true, enabled = !busy, modifier = Modifier.weight(1f)
                            )
                            Button(enabled = !busy && pairingAddress.isNotBlank() && code.length == 6, onClick = {
                                val address = pairingAddress
                                val secret = code
                                code = ""
                                runAction {
                                    val result = runInterruptible(Dispatchers.IO) { client.pair(address, secret) }
                                    message = result.message
                                    isError = !result.success
                                    if (result.success) {
                                        // Pairing success remains visible even if discovery is unavailable.
                                        services = runInterruptible(Dispatchers.IO) { runCatching { client.discover() }.getOrDefault(emptyList()) }
                                        pairingMode = false
                                        val host = command.WirelessEndpoint.parse(address).host
                                        services.filter { !it.isPairing && it.endpoint.host == host }.singleOrNull()?.let {
                                            connectionAddress = it.endpoint.address
                                        }
                                    }
                                }
                            }) { Text("配对") }
                        }
                    } else {
                        Text("已配对：连接手机", style = MaterialTheme.typography.titleSmall)
                        Text("使用「无线调试」主页的 IP 地址和端口，与上面的配对端口不同。已开启传统 TCP/IP ADB 的设备也可填写 IP:5555。", style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = connectionAddress, onValueChange = { connectionAddress = it },
                            label = { Text("连接 IP:端口") }, placeholder = { Text("192.168.1.8:41234") },
                            singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth()
                        )
                        Button(enabled = !busy && connectionAddress.isNotBlank(), onClick = {
                            val address = connectionAddress
                            runAction { connect(address) }
                        }) { Text("连接并选中手机") }
                    }
                }
                Text("连接成功后可直接将 APK 拖入主界面安装。搜索不到时，可检查访客 WiFi 隔离或手动输入当前地址。", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("关闭") } }
    )
}
