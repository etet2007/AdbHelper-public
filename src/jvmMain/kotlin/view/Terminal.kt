package view

import Repository
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelProtocolFonts
import theme.SteelSpacing
import java.awt.Cursor

// Terminal dark color palette
private val terminalBackground = Color(0xFF1E1E1E)
private val terminalHeaderBg = Color(0xFF252526)
private val terminalBorder = Color(0xFF333333)
private val terminalText = Color(0xFFCCCCCC)
private val terminalComment = Color(0xFF6A9955)
private val terminalKeyword = Color(0xFF569CD6)
private val terminalDimText = Color(0xFF888888)

@Composable
fun Terminal(repository: Repository) {
    val isExpanded = repository.consoleExpanded
    val terminalHeight = if (isExpanded) repository.consoleHeight else 32.dp
    val density = LocalDensity.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(terminalHeight)
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .background(terminalBackground)
    ) {
        if (isExpanded) {
            // 顶部拖拽手柄：向上拖增大、向下拖减小
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(terminalHeaderBg)
                    .pointerHoverIcon(PointerIcon(Cursor(Cursor.N_RESIZE_CURSOR)))
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val dy = with(density) { dragAmount.y.toDp() }
                            repository.consoleHeight = (repository.consoleHeight - dy)
                                .coerceIn(80.dp, 600.dp)
                        }
                    }
            )
        }
        // Terminal Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = terminalHeaderBg,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: Title + Actions
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        "OUTPUT CONSOLE",
                        fontSize = 10.sp,
                        letterSpacing = 0.8.sp,
                        color = terminalText,
                        fontFamily = FontFamily.Default
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        // Clear button
                        IconButton(
                            onClick = { repository.output.clear() },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = "清除",
                                tint = terminalDimText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        // Copy button
                        IconButton(
                            onClick = {
                                val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                                val content = java.awt.datatransfer.StringSelection(
                                    repository.output.joinToString("\n")
                                )
                                clipboard.setContents(content, null)
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Rounded.ContentCopy,
                                contentDescription = "复制",
                                tint = terminalDimText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Right: Expand/Collapse
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = { repository.consoleExpanded = !repository.consoleExpanded },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            if (repository.consoleExpanded) Icons.Rounded.KeyboardArrowDown
                            else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = if (repository.consoleExpanded) "收起" else "展开",
                            tint = terminalDimText,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Terminal Content
        if (isExpanded) {
            val scrollState = rememberScrollState()

            // Auto-scroll to bottom when new content arrives
            LaunchedEffect(repository.output.size) {
                scrollState.animateScrollTo(0) // output is prepended, scroll to top
            }

            SelectionContainer {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp)
                        .verticalScroll(scrollState)
                ) {
                    val annotatedText = buildTerminalOutput(repository.output)
                    Text(
                        text = annotatedText,
                        fontFamily = SteelProtocolFonts.monospace,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = terminalText
                    )
                }
            }
        }
    }
}

private fun buildTerminalOutput(output: List<String>): AnnotatedString {
    return buildAnnotatedString {
        output.forEachIndexed { index, line ->
            when {
                line.startsWith("#") || line.startsWith("$") -> {
                    withStyle(SpanStyle(color = terminalComment)) {
                        append(line)
                    }
                }
                line.startsWith("Error") || line.startsWith("Exception") || line.contains("FATAL") -> {
                    withStyle(SpanStyle(color = Color(0xFFFF6B68))) {
                        append(line)
                    }
                }
                line.contains("ACTIVITY") || line.contains("Starting:") -> {
                    withStyle(SpanStyle(color = terminalKeyword)) {
                        append(line)
                    }
                }
                line.contains("Success") || line.contains("success") -> {
                    withStyle(SpanStyle(color = Color(0xFF48BB31))) {
                        append(line)
                    }
                }
                else -> {
                    withStyle(SpanStyle(color = terminalText)) {
                        append(line)
                    }
                }
            }
            if (index < output.size - 1) {
                append("\n")
            }
        }
    }
}
