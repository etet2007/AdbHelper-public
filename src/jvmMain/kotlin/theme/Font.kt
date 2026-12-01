package theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/**
 * Steel Protocol typography system fonts.
 *
 * Aligns with design-dark.md and design-light.md specifications:
 * - Inter for all UI text (system default)
 * - JetBrains Mono for terminal outputs, logs, and device identifiers
 */
object SteelProtocolFonts {
    /**
     * JetBrains Mono for terminal and code display.
     * Falls back to system monospace if JetBrains Mono is not available.
     */
    val monospace: FontFamily = FontFamily.Monospace
}
