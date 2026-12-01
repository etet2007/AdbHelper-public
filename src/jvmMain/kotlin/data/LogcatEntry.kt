package data

data class LogcatEntry(
    val timestamp: String,
    val pid: String,
    val tid: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val raw: String
)

enum class LogLevel(val label: String) {
    VERBOSE("V"),
    DEBUG("D"),
    INFO("I"),
    WARN("W"),
    ERROR("E"),
    FATAL("F"),
    UNKNOWN("?");

    companion object {
        fun fromChar(c: Char): LogLevel = when (c) {
            'V' -> VERBOSE
            'D' -> DEBUG
            'I' -> INFO
            'W' -> WARN
            'E' -> ERROR
            'F', 'A' -> FATAL
            else -> UNKNOWN
        }
    }
}

private val logcatPattern = Regex(
    """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFA])\s+(.+?):\s+(.*)$"""
)

// hilog 格式: "08-05 12:36:47.218  1234  5678 I A00000/Tag: message"
// 也可能没有 domain: "08-05 12:36:47.218  1234  5678 I Tag: message"
private val hilogPattern = Regex(
    """^(\d{2}-\d{2}\s+\d{2}:\d{2}:\d{2}\.\d{3})\s+(\d+)\s+(\d+)\s+([VDIWEFA])\s+(?:\w+/)?(.+?):\s+(.*)$"""
)

private fun parseLine(line: String, pattern: Regex): LogcatEntry? {
    val match = pattern.matchEntire(line) ?: return null
    val (timestamp, pid, tid, levelStr, tag, message) = match.destructured
    return LogcatEntry(
        timestamp = timestamp,
        pid = pid,
        tid = tid,
        level = LogLevel.fromChar(levelStr[0]),
        tag = tag.trim(),
        message = message,
        raw = line
    )
}

fun parseLogcatLine(line: String): LogcatEntry? = parseLine(line, logcatPattern)

fun parseHilogLine(line: String): LogcatEntry? = parseLine(line, hilogPattern)
