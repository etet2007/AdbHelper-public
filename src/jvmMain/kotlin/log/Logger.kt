package log

import org.slf4j.LoggerFactory

/**
 * logback.xml
 */
object Logger {
    private val loggerCache = mutableMapOf<String, org.slf4j.Logger>()
    private val defaultLogger = getCachedLogger("adbHelper")

    fun debug(tag: String? = null, message: String) {
        val logger = tag?.let { getCachedLogger(it) } ?: defaultLogger
        logger.debug(message)
    }

    fun info(tag: String? = null, message: String) {
        val logger = tag?.let { getCachedLogger(it) } ?: defaultLogger
        logger.info(message)
    }

    fun warn(tag: String? = null, message: String) {
        val logger = tag?.let { getCachedLogger(it) } ?: defaultLogger
        logger.warn(message)
    }

    fun error(tag: String? = null, message: String) {
        val logger = tag?.let { getCachedLogger(it) } ?: defaultLogger
        logger.error(message)
    }

    private fun getCachedLogger(tag: String): org.slf4j.Logger {
        return loggerCache.getOrPut(tag) { LoggerFactory.getLogger(tag) }
    }
}