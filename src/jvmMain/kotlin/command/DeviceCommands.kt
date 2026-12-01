package command

fun CommandExecutor.getDevices(): List<String> {
    return executeAdbCommand("devices").filter { it.isNotEmpty() && !it.startsWith("*") }
}

fun CommandExecutor.getDeviceList(): List<DeviceItem> {
    val output = executeCommand("adb devices")
    val devices = output
        .filter { it.contains("\t") }
        .mapNotNull { line ->
            val parts = line.split("\t")
            if (parts.size >= 2) {
                val serial = parts[0].trim()
                val state = parts[1].trim()
                if (state == "device") {
                    val model = executeCommand("adb -s $serial shell getprop ro.product.model")
                        .firstOrNull()?.trim() ?: ""
                    val version = executeCommand("adb -s $serial shell getprop ro.build.version.release")
                        .firstOrNull()?.trim() ?: ""
                    DeviceItem(serial, state, model, version)
                } else {
                    DeviceItem(serial, state)
                }
            } else null
        }
    return devices
}

fun CommandExecutor.getHdcDeviceList(): List<DeviceItem> {
    val output = executeCommand("hdc list targets")
    return output
        .filter { it.isNotBlank() && it != "[Empty]" }
        .map { serial -> DeviceItem(serial.trim(), "device") }
}

fun CommandExecutor.getDeviceInfo(): List<String> {
    val model = executeAdbCommand("shell getprop ro.product.model").firstOrNull()
    val release = executeAdbCommand("shell getprop ro.build.version.release").firstOrNull()
    val sdk = executeAdbCommand("shell getprop ro.build.version.sdk").firstOrNull()
    val regex = Regex("inet ([0-9.]+)/")
    val ipAddr = executeAdbCommand("shell ip addr show wlan0").joinToString()
    val matchResult = regex.find(ipAddr)
    val ip = matchResult?.groupValues?.get(1)
    return listOf("model:$model", "Android $release", "Api:$sdk", "ip:$ip")
}
