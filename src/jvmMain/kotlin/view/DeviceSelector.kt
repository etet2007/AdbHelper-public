package view

import Repository
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelSpacing

/**
 * Standalone device selector component.
 * Now primarily used as a utility; main UI uses DeviceStatusCapsule in DeviceToolbar.
 */
@Composable
fun DeviceSelector(repository: Repository) {
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                enabled = !repository.isLoadingDevices,
                shape = RoundedCornerShape(8.dp)
            ) {
                // Status dot
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (repository.selectedDevice != null)
                                androidx.compose.ui.graphics.Color(0xFF10B981)
                            else colorScheme.outline
                        )
                )
                Spacer(Modifier.width(SteelSpacing.xs))
                Text(
                    when {
                        repository.isLoadingDevices -> "搜索中..."
                        repository.selectedDevice != null -> repository.selectedDevice!!.displayName
                        repository.deviceList.isEmpty() -> "未发现设备"
                        else -> "选择设备"
                    },
                    fontSize = 12.sp
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                if (repository.deviceList.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("未发现设备", fontSize = 12.sp) },
                        onClick = { expanded = false },
                        enabled = false
                    )
                } else {
                    repository.deviceList.forEach { device ->
                        val isSelected = device.serial == repository.selectedDevice?.serial
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text(
                                        device.displayName,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (isSelected) colorScheme.primary
                                            else colorScheme.onSurface
                                    )
                                    if (device.androidVersion.isNotEmpty()) {
                                        Text(
                                            "Android ${device.androidVersion}",
                                            fontSize = 10.sp,
                                            color = colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            },
                            onClick = {
                                repository.selectDevice(device)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(SteelSpacing.xs))
        IconButton(
            onClick = { repository.refreshDevices() },
            enabled = !repository.isLoadingDevices,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(Icons.Rounded.Refresh, contentDescription = "刷新设备列表", modifier = Modifier.size(18.dp))
        }
    }
}
