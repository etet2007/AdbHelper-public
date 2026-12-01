package command

import utils.SharkMemoryAnalyzer
import java.io.File

/**
 * https://developer.android.com/tools/dumpsys?hl=zh-cn#procstats
 * App Summary
 *                        Pss(KB)                        Rss(KB)
 *                         ------                         ------
 *            Java Heap:    28984                          46012
 *          Native Heap:    53156                          62604
 *                 Code:    41212                         206572
 *                Stack:     5480                           5492
 *             Graphics:    29688                          29688
 *        Private Other:    12036
 *               System:    35637
 *              Unknown:                                   18352
 *
 *            TOTAL PSS:   206193            TOTAL RSS:   368720      TOTAL SWAP (KB):        0
 */
fun CommandExecutor.dumpSysMemoryInfo(): MemoryInfo? {
    val resultString =
        executeAdbCommand("shell dumpsys meminfo -s $packageAndProcess | grep -E 'Java Heap:|Native Heap:|Code:|Stack:|Graphics:|TOTAL PSS|TOTAL:' | awk '{print \$1\" \"\$2\" \"\$3}'")
    if (resultString.isNullOrEmpty()) {
        return null
    }
    val memoryDataMap = resultString.associate {
        val row = it.split(":")
        val memoryValue = row[1].substringAfter(" ").substringBefore(" ").toIntOrNull()?.div(1024) ?: 0
        Pair(row[0], memoryValue)
    }
    return memoryDataMap
}

/**
 * 获取完整的 dumpsys meminfo 结果（用于峰值内存记录）
 */
fun CommandExecutor.dumpSysMemoryInfoFull(): Pair<MemoryInfo?, List<String>>? {
    val fullResult = executeAdbCommand("shell dumpsys meminfo -s $packageAndProcess")
    if (fullResult.isEmpty()) {
        return null
    }

    val filteredResult = fullResult.filter { line ->
        line.contains("Java Heap:") || line.contains("Native Heap:") ||
                line.contains("Code:") || line.contains("Stack:") ||
                line.contains("Graphics:") || line.contains("TOTAL PSS") ||
                line.contains("TOTAL:")
    }

    if (filteredResult.isEmpty()) {
        return null
    }

    val memoryDataMap = filteredResult.mapNotNull { line ->
        when {
            line.contains(":") -> {
                val parts = line.split(":")
                if (parts.size >= 2) {
                    val key = parts[0].trim()
                    val valueStr = parts[1].trim().split(" ").firstOrNull()
                    val value = valueStr?.toIntOrNull()?.div(1024) ?: 0
                    key to value
                } else null
            }
            else -> null
        }
    }.toMap()

    return Pair(memoryDataMap, fullResult)
}

fun CommandExecutor.dumpHeap(): List<String> {
    val heapFilePath = "/data/local/tmp/$packageAndProcess.hprof"
    val resultDump = executeAdbCommand("shell am dumpheap $packageAndProcess $heapFilePath")
    logger?.console("[dumpHeap]resultDump:$resultDump")

    logger?.console("[dumpHeap]saveFilePath:$toSaveFile")
    val resultPull = executeAdbCommand("pull $heapFilePath $toSaveFile")
    logger?.console("[dumpHeap]resultPull:$resultPull")

    val hprofFilePath = "${toSaveFile}/${packageAndProcess}.hprof"
    val hprofConvResult = executeCommand("hprof-conv $hprofFilePath ${toSaveFile}/${packageAndProcess}_mat.hprof")

    val resultOpen = executeCommand("open $toSaveFile")
    return resultDump + resultPull + hprofConvResult + resultOpen
}

/**
 * 分析堆转储文件，统计对象个数和检测异常
 */
fun CommandExecutor.analyzeHeapDump(): List<String> {
    val convertedHprofFilePath = "${toSaveFile}/${packageAndProcess}_mat.hprof"
    val originalHprofFilePath = "${toSaveFile}/${packageAndProcess}.hprof"

    val convertedFile = File(convertedHprofFilePath)
    val originalFile = File(originalHprofFilePath)

    val fileToAnalyze = when {
        originalFile.exists() -> {
            logger?.console("[analyzeHeapDump] 使用原始文件: $originalHprofFilePath")
            originalFile
        }
        convertedFile.exists() -> {
            logger?.console("[analyzeHeapDump] 使用转换文件: $convertedHprofFilePath")
            convertedFile
        }
        else -> {
            return listOf("❌ HPROF 文件不存在，请先执行 'dump内存' 操作")
        }
    }

    logger?.console("[analyzeHeapDump] 分析文件: ${fileToAnalyze.name} (${fileToAnalyze.length()} 字节)")

    val sharkResult = SharkMemoryAnalyzer.analyzeHeapDump(fileToAnalyze)

    return if (sharkResult != null) {
        val detailedResult = SharkMemoryAnalyzer.formatAnalysisResult(sharkResult)
        val summaryResult = SharkMemoryAnalyzer.formatSummaryResult(sharkResult)

        val analysisFile = File("${toSaveFile}/${packageAndProcess}_heap_analysis.txt")
        try {
            if (analysisFile.exists()) {
                analysisFile.delete()
                logger?.console("[analyzeHeapDump] 删除现有分析文件: ${analysisFile.path}")
            }

            analysisFile.parentFile?.mkdirs()

            analysisFile.writeText(detailedResult.joinToString("\n"))
            logger?.console("[analyzeHeapDump] 详细分析结果已保存到: ${analysisFile.path}")
            logger?.console("[analyzeHeapDump] 文件大小: ${analysisFile.length()} 字节")
        } catch (e: Exception) {
            logger?.console("[analyzeHeapDump] 保存分析结果失败: ${e.message}")
        }

        summaryResult
    } else {
        logger?.console("[analyzeHeapDump] Shark 分析失败，文件: ${fileToAnalyze.path}, 大小: ${fileToAnalyze.length()}")

        listOf(
            "❌ HPROF 分析失败",
            "",
            "建议:",
            "1. 检查 HPROF 文件是否完整",
            "2. 确认文件是否已正确转换 (hprof-conv)",
            "3. 尝试使用其他工具如 MAT 分析",
            "4. 检查文件权限是否正确"
        )
    }
}

/**
 * 一键执行堆转储和分析
 */
fun CommandExecutor.dumpAndAnalyzeHeap(): List<String> {
    val dumpResult = dumpHeap()

    Thread.sleep(2000)

    val analysisResult = analyzeHeapDump()

    return dumpResult + listOf("", "=== 开始堆内存分析 ===") + analysisResult
}

/**
 * 分析指定路径的 HPROF 文件（用于拖拽功能）
 */
fun CommandExecutor.analyzeHprofFile(hprofFilePath: String): List<String> {
    val hprofFile = File(hprofFilePath)

    if (!hprofFile.exists()) {
        return listOf("HPROF 文件不存在: $hprofFilePath")
    }

    if (!hprofFile.name.endsWith(".hprof")) {
        return listOf("文件格式错误: 只支持 .hprof 文件")
    }

    logger?.console("[analyzeHprofFile] 分析文件: ${hprofFile.name} (${hprofFile.length()} 字节)")

    val sharkResult = SharkMemoryAnalyzer.analyzeHeapDump(hprofFile)

    return if (sharkResult != null) {
        val detailedResult = SharkMemoryAnalyzer.formatAnalysisResult(sharkResult)
        val summaryResult = SharkMemoryAnalyzer.formatSummaryResult(sharkResult)

        val analysisFile = File(hprofFile.parent, "${hprofFile.nameWithoutExtension}_analysis.txt")
        try {
            if (analysisFile.exists()) {
                analysisFile.delete()
                logger?.console("[analyzeHprofFile] 删除现有分析文件: ${analysisFile.path}")
            }

            analysisFile.writeText(detailedResult.joinToString("\n"))
            logger?.console("[analyzeHprofFile] 详细分析结果已保存到: ${analysisFile.path}")

            summaryResult + listOf("", "详细分析结果已保存到: ${analysisFile.path}")
        } catch (e: Exception) {
            logger?.console("[analyzeHprofFile] 保存分析结果失败: ${e.message}")
            summaryResult + listOf("", "⚠️ 保存分析结果失败: ${e.message}")
        }
    } else {
        listOf(
            "❌ HPROF 分析失败",
            "可能原因:",
            "• 文件格式不正确",
            "• 文件已损坏",
            "• 内存不足"
        )
    }
}

fun CommandExecutor.smapAnalysis(): List<String> {
    val pid = getPid()

    if (pid.isEmpty()) {
        return listOf("❌ process not found")
    }

    logger?.console("[smapAnalysis] 开始 SMAP 分析，PID: $pid")

    val possiblePaths = listOf(
        File(System.getProperty("compose.application.resources.dir", "")).resolve("smaps_parser.py"),
        File(System.getProperty("user.dir", "")).resolve("resources/common/smaps_parser.py"),
        File("resources/common/smaps_parser.py"),
        File("smaps_parser.py")
    )

    var resourceFile: File? = null
    for (path in possiblePaths) {
        logger?.console("[smapAnalysis] 检查路径: ${path.absolutePath}")
        if (path.exists()) {
            resourceFile = path
            logger?.console("[smapAnalysis] 找到脚本文件: ${path.absolutePath}")
            break
        }
    }

    if (resourceFile == null) {
        logger?.console("[smapAnalysis] smaps_parser.py 文件未找到")
        possiblePaths.forEach { logger?.console("[smapAnalysis] 已检查: ${it.absolutePath}") }
        logger?.console("[smapAnalysis] compose.application.resources.dir: ${System.getProperty("compose.application.resources.dir", "未设置")}")
        logger?.console("[smapAnalysis] user.dir: ${System.getProperty("user.dir", "未设置")}")

        return listOf("❌ smaps_parser.py 文件未找到，请检查资源文件")
    }

    val pythonCheck = executeCommand("python3 --version")
    logger?.console("[smapAnalysis] Python 版本检查: $pythonCheck")

    if (pythonCheck.any { it.contains("not found") || it.contains("command not found") }) {
        logger?.console("[smapAnalysis] Python3 环境检查失败: $pythonCheck")

        return listOf("❌ Python3 未安装，请先安装 Python3")
    }

    val outputFile = "$toSaveFile/${pid}_smap_analysis.txt"
    val arguments = "-p $pid -o $outputFile"
    val command = "python3 ${resourceFile.absolutePath} $arguments"

    logger?.console("[smapAnalysis] 执行命令: $command")

    val result = executeCommand(command)

    val outputFileObj = File(outputFile)
    if (outputFileObj.exists()) {
        logger?.console("[smapAnalysis] 分析完成，结果文件: $outputFile")

        return listOf("✅ SMAP 分析完成，结果已保存到: $outputFile")
    } else {
        logger?.console("[smapAnalysis] 输出文件未生成，执行结果: $result")

        return listOf("⚠️ SMAP 分析失败，请检查日志")
    }
}
