package view

import Repository
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import theme.SteelSpacing

/**
 * Density Selector Component
 *
 * Allows users to select between three spacing density modes:
 * - Compact (80% of normal spacing): Information-dense layout
 * - Normal (100% of spacing): Standard Steel Protocol baseline
 * - Comfortable (120% of normal spacing): Maximum readability
 */
@Composable
fun DensitySelector(repository: Repository, modifier: Modifier = Modifier) {
    val densityOptions = listOf(
        "compact" to "紧凑",
        "normal" to "标准",
        "comfortable" to "舒适"
    )

    Row(
        modifier = modifier.height(32.dp),
        horizontalArrangement = Arrangement.spacedBy(SteelSpacing.xs)
    ) {
        densityOptions.forEach { (mode, label) ->
            Button(
                onClick = { repository.densityMode = mode },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (repository.densityMode == mode) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    contentColor = if (repository.densityMode == mode) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                ),
                contentPadding = PaddingValues(4.dp)
            ) {
                Text(
                    label,
                    style = TextStyle(fontSize = 11.sp),
                    maxLines = 1
                )
            }
        }
    }
}
