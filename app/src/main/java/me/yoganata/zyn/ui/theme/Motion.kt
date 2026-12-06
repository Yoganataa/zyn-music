package me.yoganata.zyn.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** Material 3 emphasized easing for entering and settling content. */
val MotionEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Material 3 emphasized easing for content that leaves the screen. */
val MotionEasingAccelerate: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

/**
 * Motion tokens for one device profile. Lite mode keeps short fades for small
 * content and 8 dp slides for full-screen content, but drops scale and
 * full-screen alpha: that layer measured as the expensive part on the target
 * device. [Off] keeps the same call sites so the UI does not fork when the user
 * disables animations.
 */
@Immutable
data class Motion(
    val short: Int,
    val medium: Int,
    val long: Int,
    val slide: Int,
    val scale: Float,
    val lite: Boolean
) {
    val enabled: Boolean get() = medium > 0

    fun <T> spec(
        durationMs: Int = medium,
        easing: Easing = MotionEasing
    ): FiniteAnimationSpec<T> = tween(durationMillis = durationMs, easing = easing)

    companion object {
        val Full = Motion(short = 150, medium = 250, long = 350, slide = 24, scale = 0.96f, lite = false)
        val Lite = Motion(short = 100, medium = 120, long = 150, slide = 8, scale = 1f, lite = true)
        val Off = Motion(short = 0, medium = 0, long = 0, slide = 0, scale = 1f, lite = true)
    }
}

val LocalMotion = staticCompositionLocalOf { Motion.Full }
