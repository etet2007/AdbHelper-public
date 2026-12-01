package view

import config.QuickCommand
import Repository
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.PointerMatcher
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.onClick
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelSpacing

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun QuickCommandPanel(repository: Repository, showAddDialog: Boolean, closeAddDialog: () -> Unit) {
    var editingCommand by remember { mutableStateOf<QuickCommand?>(null) }

    val colorScheme = MaterialTheme.colorScheme

    Column(verticalArrangement = Arrangement.spacedBy(SteelSpacing.sm)) {
        val commands = repository.quickCommands
        if (commands.any { "{opsEnv}" in it.command }) {
            OutlinedTextField(
                value = repository.opsEnv,
                onValueChange = { repository.opsEnv = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("opsEnv") },
                singleLine = true,
                shape = RoundedCornerShape(6.dp)
            )
        }
        if (commands.isEmpty()) {
            Text(
                "点击 + 添加快捷命令",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }
        val rows = commands.chunked(2)
        rows.forEach { rowCmds ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                rowCmds.forEach { cmd ->
                    QuickCommandBlock(
                        modifier = Modifier.weight(1f),
                        cmd = cmd,
                        onClick = { repository.executeQuickCommand(cmd) },
                        onEdit = { editingCommand = cmd },
                        onDelete = { repository.deleteQuickCommand(cmd.id) }
                    )
                }
                // Fill empty space if odd number
                if (rowCmds.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    if (showAddDialog) {
        QuickCommandDialog(
            title = "新增快捷命令",
            initialName = "",
            initialCommand = "",
            onConfirm = { name, command ->
                repository.addQuickCommand(QuickCommand(name = name, command = command))
                closeAddDialog()
            },
            onDismiss = closeAddDialog
        )
    }

    editingCommand?.let { cmd ->
        QuickCommandDialog(
            title = "编辑快捷命令",
            initialName = cmd.name,
            initialCommand = cmd.command,
            onConfirm = { name, command ->
                repository.updateQuickCommand(cmd.id, cmd.copy(name = name, command = command))
                editingCommand = null
            },
            onDismiss = { editingCommand = null }
        )
    }

}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickCommandBlock(
    modifier: Modifier = Modifier,
    cmd: QuickCommand,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var showContextMenu by remember { mutableStateOf(false) }
    val colorScheme = MaterialTheme.colorScheme

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .onClick(
                    matcher = PointerMatcher.mouse(PointerButton.Secondary),
                    onClick = { showContextMenu = true }
                ),
            shape = RoundedCornerShape(6.dp),
            border = ButtonDefaults.outlinedButtonBorder(true),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = colorScheme.onSurface
            )
        ) {
            Text(
                cmd.name,
                fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth()
            )
        }
        DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text("编辑") },
                onClick = {
                    showContextMenu = false
                    onEdit()
                }
            )
            DropdownMenuItem(
                text = { Text("删除", color = colorScheme.error) },
                onClick = {
                    showContextMenu = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun QuickCommandDialog(
    title: String,
    initialName: String,
    initialCommand: String,
    onConfirm: (name: String, command: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var command by remember { mutableStateOf(initialCommand) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("按钮名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(Modifier.height(SteelSpacing.sm))
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    label = { Text("命令") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                    maxLines = 5,
                    shape = RoundedCornerShape(8.dp)
                )
                Spacer(Modifier.height(SteelSpacing.sm))
                Text(
                    "占位符: {packageName} {opsEnv} {deviceSerial}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name, command) },
                enabled = name.isNotBlank() && command.isNotBlank()
            ) {
                Text("确认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
