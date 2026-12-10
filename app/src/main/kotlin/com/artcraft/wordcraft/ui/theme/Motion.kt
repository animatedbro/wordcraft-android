package com.artcraft.wordcraft.ui.theme

import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Material 3 motion tokens and reduced-motion helper.
 * Honors system animator duration scale so users with "Remove animations"
 * experience instant, non-disorienting transitions.
 */
object WordCraftMotion {
    const val DURATION_SHORT_2 = 100
    const val DURATION_MEDIUM_1 = 200
    const val DURATION_MEDIUM_2 = 250
    const val DURATION_MEDIUM_4 = 350

    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val StandardEasing = FastOutSlowInEasing

    fun <T> snappySpring(reducedMotion: Boolean): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        }

    fun <T> standardTween(
        reducedMotion: Boolean,
        durationMillis: Int = DURATION_MEDIUM_1
    ): FiniteAnimationSpec<T> =
        if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            tween(durationMillis = durationMillis, easing = StandardEasing)
        }

    fun barEnter(reducedMotion: Boolean, fromBottom: Boolean = false): EnterTransition {
        if (reducedMotion) return fadeIn(tween(0))
        val sign = if (fromBottom) 1 else -1
        return fadeIn(tween(DURATION_MEDIUM_1, easing = EmphasizedDecelerate)) +
            slideInVertically(
                animationSpec = tween(DURATION_MEDIUM_2, easing = EmphasizedDecelerate),
                initialOffsetY = { fullHeight -> sign * (fullHeight / 2) }
            )
    }

    fun barExit(reducedMotion: Boolean, toBottom: Boolean = false): ExitTransition {
        if (reducedMotion) return fadeOut(tween(0))
        val sign = if (toBottom) 1 else -1
        return fadeOut(tween(DURATION_SHORT_2)) +
            slideOutVertically(
                animationSpec = tween(DURATION_MEDIUM_1, easing = StandardEasing),
                targetOffsetY = { fullHeight -> sign * (fullHeight / 2) }
            )
    }
}

@Composable
fun rememberReducedMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            ) == 0f
        }.getOrDefault(false)
    }
}
