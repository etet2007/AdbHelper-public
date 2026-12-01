package view

import Repository
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelSpacing

@Composable
fun DeviceToolbar(repository: Repository) {
    val colorScheme = MaterialTheme.colorScheme
    var showWirelessDialog by remember { mutableStateOf(false) }
    if (showWirelessDialog && !repository.isHdc) {
        WirelessAdbDialog(
            onDismiss = { showWirelessDialog = false },
            onConnected = { serial ->
                // connect() already verified this endpoint as online. Select synchronously
                // before closing the dialog so an immediate APK drop targets this phone.
                repository.selectDevice(command.DeviceItem(serial, "device"))
                repository.refreshDevices(preferredSerial = serial)
                repository.printToConsole("无线 ADB 已连接 $serial，可以拖入 APK 安装。")
                showWirelessDialog = false
            }
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colorScheme.surfaceContainer,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = SteelSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Device Status Capsule
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                DeviceStatusCapsule(repository)
            }

            // Right: Toggle Chips + Refresh
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
            ) {
                if (!repository.isHdc) {
                    OutlinedButton(
                        onClick = { showWirelessDialog = true },
                        modifier = Modifier.height(28.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WiFi 连接", fontSize = 11.sp)
                    }
                }

                // HDC / ADB toggle chip
                FilterChip(
                    selected = repository.isHdc,
                    onClick = {
                        repository.isHdc = !repository.isHdc
                        repository.executor.isHdc = repository.isHdc
                        repository.refreshDevices()
                    },
                    label = {
                        Text(
                            if (repository.isHdc) "HDC" else "ADB",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.height(28.dp)
                )

                // Remote process toggle chip
                FilterChip(
                    selected = repository.isRemoteProcess,
                    onClick = {
                        repository.isRemoteProcess = !repository.isRemoteProcess
                        repository.executor.isRemoteProcess = repository.isRemoteProcess
                    },
                    label = {
                        Text(
                            ":remote",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Cloud,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    modifier = Modifier.height(28.dp)
                )

                // Refresh button with label
                OutlinedButton(
                    onClick = { repository.refreshDevices() },
                    enabled = !repository.isLoadingDevices,
                    modifier = Modifier.height(28.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("刷新", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusCapsule(repository: Repository) {
    val colorScheme = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }

    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(20.dp),
            color = colorScheme.surfaceContainerHigh,
            border = ButtonDefaults.outlinedButtonBorder(true),
            modifier = Modifier.height(32.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SteelSpacing.xs)
            ) {
                // Status indicator
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (repository.selectedDevice != null)
                                androidx.compose.ui.graphics.Color(0xFF10B981) // Emerald
                            else
                                colorScheme.outline
                        )
                )
                Text(
                    text = when {
                        repository.isLoadingDevices -> "搜索设备中..."
                        repository.selectedDevice != null -> repository.selectedDevice!!.displayName
                        repository.deviceList.isEmpty() -> "未发现设备"
                        else -> "选择设备"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface
                )
                Icon(
                    Icons.Rounded.ArrowDropDown,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = colorScheme.onSurfaceVariant
                )
            }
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
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) colorScheme.primary else colorScheme.onSurface
                                )
                                if (device.androidVersion.isNotEmpty()) {
                                    Text(
                                        "Android ${device.androidVersion}",
                                        fontSize = 11.sp,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        onClick = {
                            repository.selectDevice(device)
                            expanded = false
                        },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (isSelected) colorScheme.primary
                                        else androidx.compose.ui.graphics.Color.Transparent
                                    )
                            )
                        }
                    )
                }
            }
        }
    }
}
