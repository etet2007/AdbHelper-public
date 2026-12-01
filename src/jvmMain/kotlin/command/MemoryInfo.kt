package command

typealias MemoryInfo = Map<String, Int>

fun MemoryInfo.toCustomString(): String {
    return entries.joinToString(" ") {
        val totalPssKey = "TOTAL PSS"
        val totalPssKey2 = "TOTAL"
        val isTotal = it.key == totalPssKey || it.key == totalPssKey2
        val totalPss = get(totalPssKey) ?: get(totalPssKey2) ?: 0
        val proportion = if (!isTotal) "(${it.value.times(100).div(totalPss)}%)" else ""
        "${it.key}=${it.value}$proportion"
    }
}
