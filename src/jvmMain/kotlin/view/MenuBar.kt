package view

import Repository
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import theme.SteelSpacing
import java.awt.Desktop
import java.io.File

@Composable
fun FrameWindowScope.AppMenuBar(
    repository: Repository,
    scope: CoroutineScope
) {
    var showPreferences by remember { mutableStateOf(false) }

    MenuBar {
        Menu("Tools", mnemonic = 't') {
            Item("ScreenCopy", onClick = {
                repository.printToConsole("execute scrcpy (https://github.com/Genymobile/scrcpy)")
                scope.launch(Dispatchers.IO) {
                    repository.printToConsole(repository.executor.scrcpy().joinToString("\n"))
                }
            }, shortcut = KeyShortcut(Key.S, ctrl = true))
            Item("weditor", onClick = {
                repository.printToConsole("execute weditor (https://github.com/alibaba/web-editor)")
                scope.launch(Dispatchers.IO) {
                    repository.printToConsole(repository.executor.weditor().joinToString("\n"))
                }
            }, shortcut = KeyShortcut(Key.W, ctrl = true))
            Item("jadx-gui", onClick = {
                repository.printToConsole("execute jadx-gui (https://github.com/skylot/jadx)")
                scope.launch(Dispatchers.IO) {
                    repository.executor.jadxGui()
                }
            }, shortcut = KeyShortcut(Key.J, ctrl = true))

            Item("Open log directory", onClick = {
                scope.launch(Dispatchers.IO) {
                    try {
                        val desktop = Desktop.getDesktop()
                        val logDir = File("${System.getProperty("user.home")}/.adbHelper/logs")
                        if (desktop.isSupported(Desktop.Action.OPEN)) {
                            desktop.open(logDir)
                        }
                    } catch (e: Exception) {
                        // Silently ignore
                    }
                }
            }, shortcut = KeyShortcut(Key.L, ctrl = true))
        }

        Menu("Preferences", mnemonic = 'p') {
            Item("Appearance", onClick = {
                showPreferences = true
            }, shortcut = KeyShortcut(Key.Comma, ctrl = true))
        }
    }

    if (showPreferences) {
        PreferencesDialog(repository) {
            showPreferences = false
        }
    }
}

@Composable
private fun PreferencesDialog(
    repository: Repository,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Preferences")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SteelSpacing.md)
            ) {
                Text(
                    "Appearance",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SteelSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Contrast Mode:",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.width(100.dp)
                    )
                    ContrastSelector(
                        repository = repository,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = SteelSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Density:",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.width(100.dp)
                    )
                    DensitySelector(
                        repository = repository,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
