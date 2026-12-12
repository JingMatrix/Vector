package org.matrix.vector.manager.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

/**
 * The expressive scheme with every tween duration multiplied by [scale].
 *
 * Only durations move: delays, easings and spring stiffnesses stay as Material defines them,
 * because this answers "how long is a transition" and not "how does one move". A scale of zero is
 * a snap rather than a zero-millisecond tween, so a reader who asked for no motion gets one frame.
 */
class ScaledMotionScheme(
    private val delegate: MotionScheme,
    private val scale: Float,
) : MotionScheme {

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.defaultSpatialSpec<T>().scaled()

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.fastSpatialSpec<T>().scaled()

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.slowSpatialSpec<T>().scaled()

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.defaultEffectsSpec<T>().scaled()

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.fastEffectsSpec<T>().scaled()

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.slowEffectsSpec<T>().scaled()

    private fun <T> FiniteAnimationSpec<T>.scaled(): FiniteAnimationSpec<T> {
        if (scale <= 0f) return snap()
        if (this !is TweenSpec<T>) return this
        return tween(
            durationMillis = (durationMillis * scale).toInt().coerceAtLeast(1),
            delayMillis = delay,
            easing = easing,
        )
    }
}
