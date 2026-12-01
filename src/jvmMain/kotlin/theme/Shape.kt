package theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Steel Protocol Shape System
 *
 * Aligns with design-dark.md and design-light.md specifications:
 * - sm: 4px (0.25rem) - Selection highlights, small components
 * - DEFAULT: 8px (0.5rem) - Buttons, inputs, standard components
 * - md: 12px (0.75rem) - Cards, containers
 * - lg: 16px (1rem) - Larger containers, modals
 * - xl: 24px (1.5rem) - Full-width rounded elements
 * - full: 9999px - Fully rounded pills
 */
val SteelProtocolShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),    // For small interactive elements
    small = RoundedCornerShape(8.dp),         // For buttons, chips, fields
    medium = RoundedCornerShape(12.dp),       // For cards, containers
    large = RoundedCornerShape(16.dp),        // For dialogs, modals
    extraLarge = RoundedCornerShape(24.dp)    // For large containers
)

// Named shape constants for easy reference and consistency
object ShapeTokens {
    val xs = RoundedCornerShape(4.dp)
    val sm = RoundedCornerShape(8.dp)
    val md = RoundedCornerShape(12.dp)
    val lg = RoundedCornerShape(16.dp)
    val xl = RoundedCornerShape(24.dp)
    val full = RoundedCornerShape(9999.dp)
}
