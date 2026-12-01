package view

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelSpacing

// Sidebar dark palette (matches HTML mockup)
private val sidebarBg = Color(0xFF131B2E)
private val sidebarItemHover = Color(0xFF1E293B)
private val sidebarItemActive = Color(0xFF1E293B)
private val sidebarTextDim = Color(0xFF94A3B8)
private val sidebarTextActive = Color(0xFFE2E8F0)
private val sidebarLabel = Color(0xFF64748B)

enum class Screen(val label: String) {
    APP_OPERATIONS("Apps"),
    PERFORMANCE("Performance"),
    LOGCAT("Logcat"),
    FILE_MANAGER("文件管理");

    fun icon(): ImageVector = when (this) {
        APP_OPERATIONS -> Icons.Rounded.Apps
        PERFORMANCE -> Icons.Rounded.Speed
        LOGCAT -> Icons.Rounded.Article
        FILE_MANAGER -> Icons.Rounded.FolderOpen
    }
}

@Composable
fun AppNavigationRail(
    currentScreen: Screen,
    isHdc: Boolean,
    onScreenSelected: (Screen) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(220.dp)
            .background(sidebarBg)
            .padding(top = SteelSpacing.lg, bottom = SteelSpacing.md)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .padding(horizontal = SteelSpacing.md)
                .padding(bottom = SteelSpacing.xl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SteelSpacing.sm)
        ) {
            // App Icon
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF6750A4)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "A",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
            Column {
                Text(
                    "AdbHelper",
                    fontSize = 16.sp,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "DEVELOPER TOOLS",
                    fontSize = 9.sp,
                    letterSpacing = 1.2.sp,
                    color = sidebarLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Section label
        Text(
            "NAVIGATE",
            modifier = Modifier.padding(horizontal = SteelSpacing.lg, vertical = SteelSpacing.xs),
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Bold,
            color = sidebarLabel
        )

        Spacer(Modifier.height(SteelSpacing.xs))

        // Navigation Items
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = SteelSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Screen.entries.filterNot { isHdc && it == Screen.FILE_MANAGER }.forEach { screen ->
                SidebarNavItem(
                    icon = screen.icon(),
                    label = screen.label,
                    isSelected = currentScreen == screen,
                    onClick = { onScreenSelected(screen) }
                )
            }
        }

        // Bottom section
        Column(
            modifier = Modifier.padding(horizontal = SteelSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            SidebarNavItem(
                icon = Icons.Rounded.Settings,
                label = "Settings",
                isSelected = false,
                onClick = { /* TODO */ }
            )
        }
    }
}

@Composable
private fun SidebarNavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) sidebarItemActive else Color.Transparent,
        animationSpec = tween(150)
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) sidebarTextActive else sidebarTextDim,
        animationSpec = tween(150)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = Color.White),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
