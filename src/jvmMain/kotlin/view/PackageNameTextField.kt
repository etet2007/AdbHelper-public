package view

import Repository
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PackageNameTextField(repository: Repository) {
    Box {
        var dropExpand by remember { mutableStateOf(false) }

        OutlinedTextField(
            value = repository.packageName,
            onValueChange = { repository.changePackageName(it) },
            modifier = Modifier
                .widthIn(min = 260.dp, max = 420.dp)
                .onFocusChanged {
                    if (!it.isFocused) {
                        repository.savePackageName(repository.packageName)
                    }
                },
            textStyle = TextStyle(
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            ),
            singleLine = true,
            shape = RoundedCornerShape(6.dp),
            placeholder = { Text("com.example.app", fontSize = 12.sp) },
            trailingIcon = {
                if (repository.packageNames.isNotEmpty()) {
                    IconButton(onClick = { dropExpand = true }) {
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = "包名历史")
                    }
                }
            }
        )

        DropdownMenu(
            expanded = dropExpand,
            onDismissRequest = { dropExpand = false },
        ) {
            repository.packageNames.filter { it.isNotBlank() }.forEach { pkg ->
                DropdownMenuItem(
                    text = {
                        Text(pkg, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    },
                    onClick = {
                        repository.changePackageName(pkg)
                        dropExpand = false
                    },
                    trailingIcon = {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "删除",
                            Modifier
                                .clickable { repository.deletePackage(pkg) }
                                .then(Modifier.height(16.dp)),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
    }
}
