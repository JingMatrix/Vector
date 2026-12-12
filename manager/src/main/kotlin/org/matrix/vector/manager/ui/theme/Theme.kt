package org.matrix.vector.manager.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import org.matrix.vector.ui.theme.SeedScheme
import org.matrix.vector.ui.theme.ThemeMode
import org.matrix.vector.ui.theme.toAmoled
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import org.matrix.vector.manager.di.ServiceLocator
import androidx.compose.runtime.CompositionLocalProvider
import org.matrix.vector.ui.theme.AnimationScale
import org.matrix.vector.ui.theme.LocalAnimationScale

@Composable
fun VectorTheme(content: @Composable () -> Unit) {
    val settings = ServiceLocator.settings
    val modeKey by settings.themeMode.collectAsState()
    val dynamicRequested by settings.dynamicColor.collectAsState()
    val amoled by settings.amoledBlack.collectAsState()
    val seed by settings.seedColor.collectAsState()

    val dark =
        when (ThemeMode.from(modeKey)) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }

    val context = LocalContext.current
    // Dynamic colour is this app's default; the seed below applies before Android 12, or whenever
    // the user would rather choose the colour themselves than inherit their wallpaper's.
    val dynamic = dynamicRequested && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var scheme =
        when {
            dynamic && dark -> dynamicDarkColorScheme(context)
            dynamic -> dynamicLightColorScheme(context)
            else -> remember(seed, dark) { SeedScheme.of(seed, dark) }
        }
    if (dark && amoled) scheme = scheme.toAmoled()

    val motionSystem by settings.motionSystem.collectAsState()
    val windowScale by settings.windowAnimationScale.collectAsState()
    val transitionScale by settings.transitionAnimationScale.collectAsState()
    val animatorScale by settings.animatorDurationScale.collectAsState()
    CompositionLocalProvider(
        LocalAnimationScale provides
            AnimationScale(
                system = motionSystem,
                window = windowScale,
                transition = transitionScale,
                animator = animatorScale,
            )
    ) {
    MaterialExpressiveTheme(
        colorScheme = scheme,
        // System hands the stock expressive scheme through unchanged; Custom scales the two
        // spec families independently, at the reader's three values.
        motionScheme =
            if (motionSystem) MotionScheme.expressive()
            else
                ScaledMotionScheme(
                    MotionScheme.expressive(),
                    windowScale,
                    transitionScale,
                    animatorScale,
                ),
        content = content,
    )
    }
}
