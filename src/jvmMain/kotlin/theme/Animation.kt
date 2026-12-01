package theme

import androidx.compose.animation.core.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Steel Protocol Animation System
 *
 * Defines standard animation durations and easing functions for consistent
 * visual feedback throughout the application. Aligns with Material Design 3
 * motion system for smooth, responsive user interactions.
 *
 * Durations follow Material 3 guidelines:
 * - SHORT: 150ms - Quick feedback (switches, toggles)
 * - STANDARD: 300ms - Standard transitions (cards, dialogs)
 * - LONG: 500ms - Smooth, noticeable transitions (page changes)
 */

object SteelAnimations {

    // Animation Durations (Material Design 3 compliant)
    object Durations {
        const val SHORT = 150          // Quick feedback (switches, toggles)
        const val STANDARD = 300       // Standard transitions (cards, dialogs)
        const val LONG = 500           // Smooth transitions (page changes, expansion)
        const val EXTRA_LONG = 750     // Extended transitions (complex reflows)
    }

    // Animation Easing Functions (Material Design 3 Easing)
    object Easings {
        val standard = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
        val standardAccelerate = CubicBezierEasing(0.3f, 0.0f, 1.0f, 1.0f)
        val standardDecelerate = CubicBezierEasing(0.0f, 0.0f, 0.0f, 1.0f)
        val emphasized = CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
        val emphasizedAccelerate = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
        val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    }

    // Transition Specs for Common Animations
    object Specs {
        // Standard transitions
        fun standardTween() = tween<Float>(
            durationMillis = Durations.STANDARD,
            easing = Easings.standard
        )

        // Quick feedback animations
        fun quickTween() = tween<Float>(
            durationMillis = Durations.SHORT,
            easing = Easings.standard
        )

        // Smooth page transitions
        fun smoothTween() = tween<Float>(
            durationMillis = Durations.LONG,
            easing = Easings.standard
        )

        // Emphasized entrance animations
        fun entranceTween() = tween<Float>(
            durationMillis = Durations.STANDARD,
            easing = Easings.emphasizedDecelerate
        )

        // Emphasized exit animations
        fun exitTween() = tween<Float>(
            durationMillis = Durations.SHORT,
            easing = Easings.emphasizedAccelerate
        )
    }

    // Common Animation Scenarios
    object Common {
        /**
         * Fade in/out animation (typically STANDARD duration)
         */
        fun fadeTween() = tween<Float>(
            durationMillis = Durations.STANDARD,
            easing = Easings.standard
        )

        /**
         * Scale animation for expansion/collapse
         */
        fun scaleTween() = tween<Float>(
            durationMillis = Durations.STANDARD,
            easing = Easings.standard
        )

        /**
         * Slide animation for navigation
         */
        fun slideTween() = tween<Float>(
            durationMillis = Durations.LONG,
            easing = Easings.standard
        )

        /**
         * Color transition animation
         */
        fun colorTween() = tween<Float>(
            durationMillis = Durations.STANDARD,
            easing = Easings.standard
        )
    }

    // Spring-based animations for physics-based motion
    object Springs {
        val light: SpringSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioHighBouncy,
            stiffness = Spring.StiffnessLow
        )

        val standard: SpringSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        )

        val responsive: SpringSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        )

        val snappy: SpringSpec<Float> = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessHigh
        )
    }
}

/**
 * Compose helper for creating smooth enter/exit animations
 * Used for composables that need entrance transitions
 */
fun enteranceAnimationSpec(): FiniteAnimationSpec<Float> {
    return tween(
        durationMillis = SteelAnimations.Durations.STANDARD,
        delayMillis = 0,
        easing = SteelAnimations.Easings.emphasizedDecelerate
    )
}

/**
 * Compose helper for exit animations
 */
fun exitAnimationSpec(): FiniteAnimationSpec<Float> {
    return tween(
        durationMillis = SteelAnimations.Durations.SHORT,
        delayMillis = 0,
        easing = SteelAnimations.Easings.emphasizedAccelerate
    )
}
