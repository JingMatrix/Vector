package org.matrix.vector.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * The three scales Developer Options exposes, applied only to Vector's own animations.
 *
 * [system] reads the device's own `Settings.Global.*_animation_scale`, so Vector follows whatever
 * the reader has set for the whole phone. [custom] uses the three values carried here, chosen in
 * the appearance sheet. Only durations move; delays and easings stay as Material defines them.
 *
 * A scale of zero is a snap rather than a zero-millisecond tween, and an [EnterTransition] with a
 * zero scale is [EnterTransition.None] — matching what Android itself does when a transition scale
 * is set to zero.
 */
data class AnimationScale(
    val system: Boolean = true,
    val window: Float = DEFAULT_WINDOW,
    val transition: Float = DEFAULT_TRANSITION,
    val animator: Float = DEFAULT_ANIMATOR,
) {
    enum class Kind { Window, Transition, Animator }

    /**
     * The resolved factor for [kind].
     *
     * [context] is only consulted in system mode. Reading `Settings.Global` per composition is
     * cheap and is what makes a change in Developer Options visible on the next frame rather than
     * on the next cold start.
     */
    fun factor(context: Context, kind: Kind): Float =
        if (system) {
            when (kind) {
                Kind.Window -> systemScale(context, Settings.Global.WINDOW_ANIMATION_SCALE)
                Kind.Transition -> systemScale(context, Settings.Global.TRANSITION_ANIMATION_SCALE)
                Kind.Animator -> systemScale(context, Settings.Global.ANIMATOR_DURATION_SCALE)
            }
        } else {
            when (kind) {
                Kind.Window -> window
                Kind.Transition -> transition
                Kind.Animator -> animator
            }
        }

    private fun systemScale(context: Context, key: String): Float =
        runCatching {
                Settings.Global.getFloat(context.contentResolver, key, 1f)
            }
            .getOrDefault(1f)

    companion object {
        const val DEFAULT_WINDOW = 0.5f
        const val DEFAULT_TRANSITION = 0.0f
        const val DEFAULT_ANIMATOR = 0.5f
    }
}

val LocalAnimationScale = compositionLocalOf { AnimationScale() }

/** [TweenSpec] with its duration multiplied, or a snap when the scale is zero. */
private fun <T> tweenScaled(baseMs: Int, scale: Float) =
    if (scale <= 0f) snap<T>()
    else tween<T>(durationMillis = (baseMs * scale).toInt().coerceAtLeast(1))

@Composable
fun scaledAnimateFloatAsState(
    targetValue: Float,
    kind: AnimationScale.Kind = AnimationScale.Kind.Animator,
    label: String = "scaledFloat",
) = scaledAnimateFloatAsState(targetValue, DEFAULT_MS, kind, label)

@Composable
fun scaledAnimateFloatAsState(
    targetValue: Float,
    baseMs: Int,
    kind: AnimationScale.Kind = AnimationScale.Kind.Animator,
    label: String = "scaledFloat",
) = animateFloatAsState(
    targetValue = targetValue,
    animationSpec = tweenScaled<Float>(baseMs, factor(kind)),
    label = label,
)

@Composable
fun scaledAnimateColorAsState(
    targetValue: Color,
    kind: AnimationScale.Kind = AnimationScale.Kind.Animator,
    label: String = "scaledColor",
) = scaledAnimateColorAsState(targetValue, DEFAULT_MS, kind, label)

@Composable
fun scaledAnimateColorAsState(
    targetValue: Color,
    baseMs: Int,
    kind: AnimationScale.Kind = AnimationScale.Kind.Animator,
    label: String = "scaledColor",
) = animateColorAsState(
    targetValue = targetValue,
    animationSpec = tweenScaled<Color>(baseMs, factor(kind)),
    label = label,
)

@Composable
private fun factor(kind: AnimationScale.Kind): Float {
    val context = LocalContext.current
    val scale = LocalAnimationScale.current
    return remember(scale, kind, context) { scale.factor(context, kind) }
}

@Composable
fun ScaledAnimatedVisibility(
    visible: Boolean,
    kind: AnimationScale.Kind = AnimationScale.Kind.Transition,
    enter: EnterTransition = EnterTransition.None,
    exit: ExitTransition = ExitTransition.None,
    label: String = "scaledVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    val context = LocalContext.current
    val scale = LocalAnimationScale.current
    val f = remember(scale, kind, context) { scale.factor(context, kind) }
    val (realEnter, realExit) =
        remember(f, enter, exit) {
            if (f <= 0f) EnterTransition.None to ExitTransition.None else enter to exit
        }
    AnimatedVisibility(
        visible = visible,
        enter = realEnter,
        exit = realExit,
        label = label,
        content = content,
    )
}

@Composable
fun <T> ScaledCrossfade(
    targetState: T,
    kind: AnimationScale.Kind = AnimationScale.Kind.Transition,
    label: String = "scaledCrossfade",
    content: @Composable (T) -> Unit,
) {
    val context = LocalContext.current
    val scale = LocalAnimationScale.current
    val f = remember(scale, kind, context) { scale.factor(context, kind) }
    Crossfade(
        targetState = targetState,
        animationSpec = tweenScaled<Float>(DEFAULT_MS, f),
        label = label,
        content = content,
    )
}

private const val DEFAULT_MS = 300
