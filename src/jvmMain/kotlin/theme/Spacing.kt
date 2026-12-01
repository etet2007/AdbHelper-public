package theme

import androidx.compose.ui.unit.dp

/**
 * Steel Protocol Spacing System
 *
 * Aligns with design-dark.md and design-light.md specifications.
 * All dimensions are multiples of 4px base unit for consistent rhythm.
 *
 * This provides a centralized source of truth for spacing values
 * used throughout the application, ensuring consistency and making
 * future adjustments easier.
 */
object SteelSpacing {
    // Base unit: 4px
    val base = 4.dp

    // Named increments
    val xxs = 2.dp      // Half unit (use sparingly)
    val xs = 4.dp       // 1x base
    val sm = 8.dp       // 2x base
    val md = 16.dp      // 4x base (default padding)
    val lg = 24.dp      // 6x base
    val xl = 32.dp      // 8x base
    val xxl = 48.dp     // 12x base

    // Component-specific spacing
    object Component {
        val padding = md            // Standard component padding (16dp)
        val paddingSmall = sm       // Small padding (8dp)
        val paddingLarge = lg       // Large padding (24dp)
        val gap = xs                // Gap between elements (4dp)
        val gapSmall = 2.dp         // Very tight gap (2dp)
        val gapLarge = md           // Large gap (16dp)
    }

    // Layout-specific spacing
    object Layout {
        val marginHorizontal = md   // Horizontal margins (16dp)
        val marginVertical = sm     // Vertical margins (8dp)
        val sidebarPadding = md     // Sidebar internal padding (16dp)
        val toolbarHeight = 48.dp   // Primary toolbar height
        val toolbarHeightSmall = 32.dp // Secondary toolbar height
    }

    // Typography-specific spacing
    object Typography {
        val lineSpacingTight = 1.2f
        val lineSpacingNormal = 1.5f
        val lineSpacingRelaxed = 1.75f
    }
}
