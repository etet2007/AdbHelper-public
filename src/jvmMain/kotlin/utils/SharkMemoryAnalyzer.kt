package utils

import log.Logger
import shark.*
import java.io.File

/**
 * 使用 Shark 库进行 HPROF 文件分析
 */
object SharkMemoryAnalyzer {
    private const val TAG = "SharkMemoryAnalyzer"

    data class SharkAnalysisResult(
        val totalObjects: Int,
        val totalSize: Long,
        val classStats: List<ClassStat>,
        val suspiciousClasses: List<ClassStat>,
        val analysisTime: Long
    )

    data class ClassStat(
        val className: String,
        val instanceCount: Int,
        val totalSize: Long,
        val avgSize: Long = if (instanceCount > 0) totalSize / instanceCount else 0
    )

    /**
     * 使用 Shark 分析 HPROF 文件
     */
    fun analyzeHeapDump(hprofFile: File): SharkAnalysisResult? {
        if (!hprofFile.exists()) {
            Logger.error(TAG, "HPROF 文件不存在: ${hprofFile.path}")
            return null
        }

        Logger.info(TAG, "使用 Shark 开始分析 HPROF 文件: ${hprofFile.path}")
        Logger.info(TAG, "文件大小: ${hprofFile.length()} 字节")

        val startTime = System.currentTimeMillis()

        try {
            // 使用 Shark 打开 HPROF 文件
            val hprofGraph = Hprof.open(hprofFile).use { hprof ->
                HprofHeapGraph.indexHprof(hprof)
            }

            Logger.info(TAG, "HPROF 文件索引创建成功")

            // 统计所有类的实例
            val classStats = mutableMapOf<String, ClassStat>()
            var totalObjects = 0
            var totalSize = 0L

            // 遍历所有实例
            var instanceCount = 0
            var minInstanceSize = Long.MAX_VALUE
            var maxInstanceSize = 0L

            hprofGraph.instances.forEach { instance ->
                totalObjects++
                instanceCount++
                val className = instance.instanceClassName
                val instanceSize = instance.byteSize.toLong()

                // 统计实例大小范围
                if (instanceSize < minInstanceSize) minInstanceSize = instanceSize
                if (instanceSize > maxInstanceSize) maxInstanceSize = instanceSize

                // 调试输出前几个实例的详细信息
                if (instanceCount <= 3) {
                    Logger.info(TAG, "实例 #$instanceCount: $className, byteSize=${instanceSize}")
                }

                totalSize += instanceSize

                val currentStat = classStats[className]
                if (currentStat != null) {
                    classStats[className] = currentStat.copy(
                        instanceCount = currentStat.instanceCount + 1,
                        totalSize = currentStat.totalSize + instanceSize
                    )
                } else {
                    classStats[className] = ClassStat(
                        className = className,
                        instanceCount = 1,
                        totalSize = instanceSize
                    )
                }
            }

            Logger.info(TAG, "实例统计: 总数=$instanceCount, 最小=${minInstanceSize}B, 最大=${formatSize(maxInstanceSize)}")

            // 遍历所有对象数组
            var objectArrayCount = 0
            hprofGraph.objectArrays.forEach { objectArray ->
                totalObjects++
                objectArrayCount++

                // 获取原始类名并调试输出前几个
                val rawClassName = objectArray.arrayClassName
                if (objectArrayCount <= 5) {
                    Logger.info(TAG, "对象数组 #$objectArrayCount: rawClassName='$rawClassName'")
                }

                // 使用原始类名，不再手动添加[]
                val className = rawClassName
                val arraySize = objectArray.byteSize.toLong()

                totalSize += arraySize

                val currentStat = classStats[className]
                if (currentStat != null) {
                    classStats[className] = currentStat.copy(
                        instanceCount = currentStat.instanceCount + 1,
                        totalSize = currentStat.totalSize + arraySize
                    )
                } else {
                    classStats[className] = ClassStat(
                        className = className,
                        instanceCount = 1,
                        totalSize = arraySize
                    )
                }
            }

            // 遍历所有基本类型数组
            var primitiveArrayCount = 0
            hprofGraph.primitiveArrays.forEach { primitiveArray ->
                totalObjects++
                primitiveArrayCount++

                // 获取原始类名并调试输出前几个
                val rawClassName = primitiveArray.arrayClassName
                if (primitiveArrayCount <= 5) {
                    Logger.info(TAG, "基本类型数组 #$primitiveArrayCount: rawClassName='$rawClassName'")
                }

                // 使用原始类名，不再手动添加[]
                val className = rawClassName
                val arraySize = primitiveArray.byteSize.toLong()

                totalSize += arraySize

                val currentStat = classStats[className]
                if (currentStat != null) {
                    classStats[className] = currentStat.copy(
                        instanceCount = currentStat.instanceCount + 1,
                        totalSize = currentStat.totalSize + arraySize
                    )
                } else {
                    classStats[className] = ClassStat(
                        className = className,
                        instanceCount = 1,
                        totalSize = arraySize
                    )
                }
            }

            Logger.info(TAG, "对象数组总数: $objectArrayCount, 基本类型数组总数: $primitiveArrayCount")

            val analysisTime = System.currentTimeMillis() - startTime

            // 按实例数量排序
            val sortedClassStats = classStats.values.sortedByDescending { it.instanceCount }

            // 查找可疑类
            val suspiciousClasses = findSuspiciousClasses(sortedClassStats)

            Logger.info(TAG, "Shark 分析完成，耗时: ${analysisTime}ms")
            Logger.info(TAG, "总对象数: $totalObjects, 总大小: ${formatSize(totalSize)} (Shark Shallow Heap), 类数量: ${classStats.size}")
            Logger.info(TAG, "注意: 与 MAT 工具可能有细微差异，这是正常的不同实现差异")

            return SharkAnalysisResult(
                totalObjects = totalObjects,
                totalSize = totalSize,
                classStats = sortedClassStats,
                suspiciousClasses = suspiciousClasses,
                analysisTime = analysisTime
            )

        } catch (e: Exception) {
            Logger.error(TAG, "使用 Shark 分析 HPROF 文件时出错: ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    /**
     * 查找可疑的类（可能存在内存泄漏）
     */
    private fun findSuspiciousClasses(classStats: List<ClassStat>): List<ClassStat> {
        val suspicious = mutableListOf<ClassStat>()

        // 阈值设置
        val highInstanceCountThreshold = 1000
        val highSizeThreshold = 10 * 1024 * 1024 // 10MB
        val largeSingleInstanceThreshold = 1024 * 1024 // 1MB

        for (classStat in classStats) {
            val isSuspicious = when {
                // 实例数量异常多
                classStat.instanceCount > highInstanceCountThreshold -> true
                // 总大小异常大
                classStat.totalSize > highSizeThreshold -> true
                // 常见内存泄漏类
                isCommonLeakClass(classStat.className) && classStat.instanceCount > 100 -> true
                // 单个实例过大
                classStat.avgSize > largeSingleInstanceThreshold -> true
                else -> false
            }

            if (isSuspicious) {
                suspicious.add(classStat)
            }
        }

        return suspicious.take(20) // 返回前20个可疑类
    }

    private fun isCommonLeakClass(className: String): Boolean {
        val leakPatterns = listOf(
            "android.view.View",
            "android.app.Activity",
            "android.content.Context",
            "android.graphics.Bitmap",
            "java.util.ArrayList",
            "java.util.HashMap",
            "android.widget.ImageView",
            "android.os.Handler",
            "java.lang.Thread",
            "android.app.Fragment",
            "androidx.fragment.app.Fragment"
        )

        return leakPatterns.any { className.contains(it) }
    }

    /**
     * 判断是否是常见的基础类型，这些类型通常占据排行榜前列但分析价值不大
     */
    private fun isCommonBaseType(className: String): Boolean {
        val baseTypes = listOf(
            "byte",
            "java.lang.Object",
            "int",
            "java.lang.String",
            "long",
            "float",
            "char",
            "double",
            "boolean",
            "short",
            "byte[]",
            "int[]",
            "long[]",
            "float[]",
            "char[]",
            "double[]",
            "boolean[]",
            "short[]",
            "java.lang.Object[]",
            "java.lang.String[]",
            "java.lang.Class",
            "java.lang.Integer",
            "java.lang.Long",
            "java.lang.Float",
            "java.lang.Double",
            "java.lang.Boolean",
            "java.lang.Character",
            "java.lang.Short",
            "java.lang.Byte"
        )

        return baseTypes.any { className == it || className.endsWith(".$it") }
    }

    /**
     * 格式化分析结果为可读字符串
     */
    fun formatAnalysisResult(result: SharkAnalysisResult): List<String> {
        val output = mutableListOf<String>()

        output.add("=== Shark HPROF 堆内存分析结果 ===")
        output.add("分析耗时: ${result.analysisTime}ms")
        output.add("总对象数: ${result.totalObjects}")
        output.add("总内存大小: ${formatSize(result.totalSize)} (Shallow Heap)")
        output.add("类的数量: ${result.classStats.size}")
        output.add("")
        output.add("📝 说明:")
        output.add("• 使用 Shark 库的 byteSize 计算 Shallow Heap")
        output.add("• 包含对象头 + 实例字段 + 数组长度字段（如适用）")
        output.add("• 可能与 MAT 工具有细微差异，原因包括：")
        output.add("  - 对象头大小计算方式不同")
        output.add("  - 内存对齐策略差异")
        output.add("  - HPROF 格式解析实现差异")
        output.add("")

        // 所有类型按内存占用排序（显示前20名，包含基础类型）
        output.add("=== 📊 内存占用完整排行榜 (前20名) ===")
        result.classStats.sortedByDescending { it.totalSize }.take(20).forEachIndexed { index, stat ->
            val percentage = (stat.totalSize.toDouble() / result.totalSize * 100).let {
                if (it < 0.01) "<0.01" else "%.2f".format(it)
            }
            val typeIndicator = if (isCommonBaseType(stat.className)) "[基础]" else ""
            output.add("${index + 1}. ${stat.className} $typeIndicator")
            output.add("   💾 总大小: ${formatSize(stat.totalSize)} (${percentage}%)")
            output.add("   📦 实例数: ${stat.instanceCount}")
            output.add("   📏 平均大小: ${formatSize(stat.avgSize)}")
            output.add("")
        }

        // 业务类型内存占用前10名（过滤基础类型）
        output.add("=== 🎯 业务类型内存占用 TOP10 (已过滤基础类型) ===")
        result.classStats.filterNot { isCommonBaseType(it.className) }
            .sortedByDescending { it.totalSize }.take(10).forEachIndexed { index, stat ->
            val percentage = (stat.totalSize.toDouble() / result.totalSize * 100).let {
                if (it < 0.01) "<0.01" else "%.2f".format(it)
            }
            output.add("${index + 1}. ${stat.className}")
            output.add("   💾 总大小: ${formatSize(stat.totalSize)} (${percentage}%)")
            output.add("   📦 实例数: ${stat.instanceCount}")
            output.add("   📏 平均大小: ${formatSize(stat.avgSize)}")
            output.add("")
        }

        // 业务类型实例数量前10名（过滤基础类型）
        output.add("=== 🎯 业务类型实例数量 TOP10 (已过滤基础类型) ===")
        result.classStats.filterNot { isCommonBaseType(it.className) }
            .sortedByDescending { it.instanceCount }.take(10).forEachIndexed { index, stat ->
            val percentage = (stat.instanceCount.toDouble() / result.totalObjects * 100).let {
                if (it < 0.01) "<0.01" else "%.2f".format(it)
            }
            output.add("${index + 1}. ${stat.className}")
            output.add("   📦 实例数: ${stat.instanceCount} (${percentage}%)")
            output.add("   💾 总大小: ${formatSize(stat.totalSize)}")
            output.add("   📏 平均大小: ${formatSize(stat.avgSize)}")
            output.add("")
        }

        // 平均大小前10名（过滤掉实例数少于10的）
        output.add("=== 📏 单个对象最大排行榜 (前10名，实例数≥10) ===")
        result.classStats.filter { it.instanceCount >= 10 }
            .sortedByDescending { it.avgSize }.take(10).forEachIndexed { index, stat ->
            output.add("${index + 1}. ${stat.className}")
            output.add("   📏 平均大小: ${formatSize(stat.avgSize)}")
            output.add("   📦 实例数: ${stat.instanceCount}")
            output.add("   💾 总大小: ${formatSize(stat.totalSize)}")
            output.add("")
        }

        if (result.suspiciousClasses.isNotEmpty()) {
            output.add("=== ⚠️ 可疑对象检测 (可能存在内存问题) ===")
            result.suspiciousClasses.forEach { classStat ->
                output.add("🔍 ${classStat.className}")
                output.add("   📦 实例数: ${classStat.instanceCount}")
                output.add("   💾 总大小: ${formatSize(classStat.totalSize)}")
                output.add("   📏 平均大小: ${formatSize(classStat.avgSize)}")

                // 给出可能的问题提示
                when {
                    classStat.instanceCount > 1000 -> output.add("   ⚠️ 问题: 实例数量过多，可能存在对象泄漏")
                    classStat.totalSize > 10 * 1024 * 1024 -> output.add("   ⚠️ 问题: 占用内存过大")
                    classStat.avgSize > 1024 * 1024 -> output.add("   ⚠️ 问题: 单个实例过大")
                    isCommonLeakClass(classStat.className) -> output.add("   ⚠️ 问题: 常见内存泄漏类型")
                }
                output.add("")
            }
        } else {
            output.add("=== ✅ 内存检测结果 ===")
            output.add("未发现明显的内存异常对象")
            output.add("")
        }

        // 统计摘要
        output.add("=== 📈 统计摘要 ===")
        val largeObjects = result.classStats.count { it.avgSize > 1024 * 1024 } // >1MB
        val manyInstances = result.classStats.count { it.instanceCount > 1000 } // >1000实例
        val largeTotal = result.classStats.count { it.totalSize > 10 * 1024 * 1024 } // >10MB总大小

        output.add("大对象类型 (平均>1MB): $largeObjects 个")
        output.add("高实例类型 (>1000个): $manyInstances 个")
        output.add("高内存类型 (总计>10MB): $largeTotal 个")
        output.add("")

        // 建议
        output.add("=== 💡 优化建议 ===")
        if (result.suspiciousClasses.isNotEmpty()) {
            output.add("1. 重点关注可疑对象列表中的类")
            output.add("2. 检查是否存在对象未正确释放")
            output.add("3. 考虑使用对象池或缓存策略")
        }
        if (largeObjects > 0) {
            output.add("4. 检查大对象的使用，考虑分批处理或压缩")
        }
        if (manyInstances > 0) {
            output.add("5. 检查高实例数的类，可能存在重复创建")
        }
        if (result.suspiciousClasses.isEmpty() && largeObjects == 0 && manyInstances == 0) {
            output.add("内存使用情况良好，未发现明显问题")
        }

        return output
    }

    /**
     * 格式化简化的分析结果用于控制台显示（只显示关键信息）
     */
    fun formatSummaryResult(result: SharkAnalysisResult): List<String> {
        val output = mutableListOf<String>()

        output.add("=== HPROF 分析摘要 ===")
        output.add("分析耗时: ${result.analysisTime}ms")
        output.add("总对象数: ${result.totalObjects}")
        output.add("总内存: ${formatSize(result.totalSize)} (Shallow)")
        output.add("类数量: ${result.classStats.size}")

        // 只显示前5名内存占用（过滤基础类型）
        output.add("")
        output.add("=== 内存占用 TOP5 (已过滤基础类型) ===")
        result.classStats.filterNot { isCommonBaseType(it.className) }
            .sortedByDescending { it.totalSize }.take(5).forEachIndexed { index, stat ->
            val percentage = (stat.totalSize.toDouble() / result.totalSize * 100).let {
                if (it < 0.01) "<0.01" else "%.1f".format(it)
            }
            output.add("${index + 1}. ${stat.className.substringAfterLast('.')} - ${formatSize(stat.totalSize)} (${percentage}%)")
        }

        // 可疑对象摘要
        if (result.suspiciousClasses.isNotEmpty()) {
            output.add("")
            output.add("⚠️ 发现 ${result.suspiciousClasses.size} 个可疑对象")
            result.suspiciousClasses.take(3).forEach { suspicious ->
                val reason = when {
                    suspicious.instanceCount > 1000 -> "实例过多"
                    suspicious.totalSize > 10 * 1024 * 1024 -> "内存过大"
                    suspicious.avgSize > 1024 * 1024 -> "单个过大"
                    else -> "可疑类型"
                }
                output.add("  • ${suspicious.className.substringAfterLast('.')} ($reason)")
            }
        } else {
            output.add("")
            output.add("✅ 未发现明显内存问题")
        }

        output.add("")
        output.add("详细报告已保存到文件")

        return output
    }

    private fun formatSize(bytes: Long): String {
        return when {
            bytes >= 1024 * 1024 * 1024 -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
            bytes >= 1024 * 1024 -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024 -> String.format("%.2f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }
}
