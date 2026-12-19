package org.matrix.vector.manager.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme

/**
 * The expressive scheme with its spec families scaled by three independent multipliers.
 *
 * Material's MotionScheme exposes two families: spatial (windows, panels, navigation) and effects
 * (fade, visibility). The three scales map as follows: [windowScale] to spatial, [transitionScale]
 * to effects, and [animatorScale] to effects again — effects is the family that drives the
 * appear/disappear animations animator scale traditionally governs. A scale of zero is a snap
 * rather than a zero-millisecond tween. Only durations move: delays and easings are unchanged.
 */
class ScaledMotionScheme(
    private val delegate: MotionScheme,
    private val windowScale: Float,
    private val transitionScale: Float,
    private val animatorScale: Float,
) : MotionScheme {

    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.defaultSpatialSpec<T>().scaled(windowScale)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.fastSpatialSpec<T>().scaled(windowScale)

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        delegate.slowSpatialSpec<T>().scaled(windowScale)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.defaultEffectsSpec<T>().scaled(transitionScale * animatorScale)

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.fastEffectsSpec<T>().scaled(transitionScale * animatorScale)

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        delegate.slowEffectsSpec<T>().scaled(transitionScale * animatorScale)

    private fun <T> FiniteAnimationSpec<T>.scaled(scale: Float): FiniteAnimationSpec<T> {
        if (scale <= 0f) return snap()
        if (this !is TweenSpec<T>) return this
        return tween(
            durationMillis = (durationMillis * scale).toInt().coerceAtLeast(1),
            delayMillis = delay,
            easing = easing,
        )
    }
}
