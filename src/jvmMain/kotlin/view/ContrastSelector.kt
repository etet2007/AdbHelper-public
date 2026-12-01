package view

import Repository
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import theme.SteelSpacing

/**
 * Contrast mode selector component
 * Allows users to switch between normal, medium, and high contrast modes
 */
@Composable
fun ContrastSelector(
    repository: Repository,
    modifier: Modifier = Modifier
) {
    val contrastModes = listOf("normal", "medium", "high")
    val labels = mapOf(
        "normal" to "标准",
        "medium" to "中等",
        "high" to "高"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(SteelSpacing.xs))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        contrastModes.forEach { mode ->
            ContrastButton(
                label = labels[mode] ?: mode,
                isSelected = repository.contrastMode == mode,
                onClick = { repository.contrastMode = mode },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ContrastButton(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(32.dp)
            .clickable(enabled = !isSelected) { onClick() }
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceContainerHighest
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
