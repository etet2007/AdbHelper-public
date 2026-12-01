package command

data class DeviceItem(
    val serial: String,
    val state: String,
    val model: String = "",
    val androidVersion: String = ""
) {
    val displayName: String
        get() = if (model.isNotEmpty()) "$model ($serial)" else serial
}
