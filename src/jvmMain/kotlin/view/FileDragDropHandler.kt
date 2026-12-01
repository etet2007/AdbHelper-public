package view

import Repository
import TAG
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.awtTransferable
import command.analyzeHprofFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import log.Logger
import java.awt.datatransfer.DataFlavor
import java.io.File

@OptIn(ExperimentalComposeUiApi::class)
fun createFileDragDropTarget(repository: Repository, scope: CoroutineScope): DragAndDropTarget {
    return object : DragAndDropTarget {
        override fun onDrop(event: DragAndDropEvent): Boolean {
            try {
                Logger.info(TAG, "Action at the target: ${event.action}")
                val droppedFiles =
                    event.awtTransferable.getTransferData(DataFlavor.javaFileListFlavor) as List<*>
                (droppedFiles.first() as? File)?.apply {
                    Logger.info(TAG, "droppedFiles file:$this")

                    if (absolutePath.endsWith(".apk")) {
                        scope.launch(Dispatchers.IO) {
                            repository.printToConsole(repository.executor.install(absolutePath).toString())
                        }
                    } else if (absolutePath.endsWith(".hprof")) {
                        scope.launch(Dispatchers.IO) {
                            repository.printToConsole("开始处理拖拽的 HPROF 文件: ${this@apply.name}")

                            val convertedPath = absolutePath.replace(".hprof", "_mat.hprof")
                            repository.printToConsole("正在转换 HPROF 格式...")
                            val convResult = repository.executor.executeCommand("hprof-conv $absolutePath $convertedPath")
                            repository.printToConsole("转换结果: $convResult")

                            repository.printToConsole("开始分析堆内存...")
                            val analysisResult = repository.executor.analyzeHprofFile(absolutePath)
                            repository.printToConsole(analysisResult.joinToString("\n"))
                        }
                    } else {
                        repository.printToConsole("Not supported")
                    }
                } ?: run {
                    Logger.info(TAG, "droppedFiles null")
                }
            } catch (ex: Exception) {
                Logger.info(TAG, "droppedFiles ex:$ex")
            }
            return true
        }
    }
}
