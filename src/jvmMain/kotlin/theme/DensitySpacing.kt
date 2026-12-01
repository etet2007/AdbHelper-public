package theme

import androidx.compose.ui.unit.dp

/**
 * Density-aware Spacing System
 *
 * Extends SteelSpacing with three density modes:
 * - COMPACT: 80% of normal spacing (more information density)
 * - NORMAL: Standard Steel Protocol spacing (96% compliance baseline)
 * - COMFORTABLE: 120% of normal spacing (maximum readability)
 *
 * Use through DensitySpacing.current() to automatically respect user preference
 */
enum class DensityMode {
    COMPACT,
    NORMAL,
    COMFORTABLE
}

object DensitySpacing {

    // Current density mode (should be controlled via Repository)
    private var currentMode = DensityMode.NORMAL

    fun setMode(mode: DensityMode) {
        currentMode = mode
    }

    fun getMode(): DensityMode = currentMode

    /**
     * Get spacing for current density mode
     */
    fun current(): SpacingVariant = when (currentMode) {
        DensityMode.COMPACT -> CompactSpacing
        DensityMode.NORMAL -> NormalSpacing
        DensityMode.COMFORTABLE -> ComfortableSpacing
    }

    /**
     * Get spacing for specific density mode
     */
    fun getSpacing(mode: DensityMode): SpacingVariant = when (mode) {
        DensityMode.COMPACT -> CompactSpacing
        DensityMode.NORMAL -> NormalSpacing
        DensityMode.COMFORTABLE -> ComfortableSpacing
    }

    interface SpacingVariant {
        val base: androidx.compose.ui.unit.Dp
        val xxs: androidx.compose.ui.unit.Dp
        val xs: androidx.compose.ui.unit.Dp
        val sm: androidx.compose.ui.unit.Dp
        val md: androidx.compose.ui.unit.Dp
        val lg: androidx.compose.ui.unit.Dp
        val xl: androidx.compose.ui.unit.Dp
        val xxl: androidx.compose.ui.unit.Dp
    }

    object NormalSpacing : SpacingVariant {
        override val base = 4.dp
        override val xxs = 2.dp
        override val xs = 4.dp
        override val sm = 8.dp
        override val md = 16.dp
        override val lg = 24.dp
        override val xl = 32.dp
        override val xxl = 48.dp
    }

    object CompactSpacing : SpacingVariant {
        override val base = 3.2.dp
        override val xxs = 1.6.dp
        override val xs = 3.2.dp
        override val sm = 6.4.dp
        override val md = 12.8.dp
        override val lg = 19.2.dp
        override val xl = 25.6.dp
        override val xxl = 38.4.dp
    }

    object ComfortableSpacing : SpacingVariant {
        override val base = 4.8.dp
        override val xxs = 2.4.dp
        override val xs = 4.8.dp
        override val sm = 9.6.dp
        override val md = 19.2.dp
        override val lg = 28.8.dp
        override val xl = 38.4.dp
        override val xxl = 57.6.dp
    }
}
