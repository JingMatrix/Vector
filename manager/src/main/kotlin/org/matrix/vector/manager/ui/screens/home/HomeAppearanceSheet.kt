package org.matrix.vector.manager.ui.screens.home

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.BubbleChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import org.matrix.vector.manager.R
import org.matrix.vector.manager.di.ServiceLocator
import org.matrix.vector.manager.ui.theme.LocalizedOverlay
import org.matrix.vector.ui.ChoiceRow
import org.matrix.vector.ui.ColorWheel
import org.matrix.vector.ui.SheetAction
import org.matrix.vector.ui.SheetHeading
import org.matrix.vector.ui.ToggleRow
import org.matrix.vector.ui.ambience.AmbienceKind
import org.matrix.vector.ui.navigation.LocalNavigator
import org.matrix.vector.ui.net.DohSettingSection
import org.matrix.vector.ui.theme.SeedScheme
import org.matrix.vector.ui.theme.ThemeMode
import org.matrix.vector.ui.R as UiR

/** What the slider in [AnimateScaleDialog] is editing. */
private enum class AnimateWhich { Window, Transition, Animator }

/** How long the enter/exit animation takes, matching Material's own sheets. */
private const val SHEET_ANIMATION_MS = 280

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeAppearanceSheet(onDismiss: () -> Unit) {
    val settings = ServiceLocator.settings
    val navigator = LocalNavigator.current
    val themeMode by settings.themeMode.collectAsStateWithLifecycle()
    val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
    val amoled by settings.amoledBlack.collectAsStateWithLifecycle()
    val seed by settings.seedColor.collectAsStateWithLifecycle()
    val ambience by settings.headerAmbience.collectAsStateWithLifecycle()
    val floating by settings.floatingNav.collectAsStateWithLifecycle()
    val contributorOrder by settings.contributorOrder.collectAsStateWithLifecycle()
    val resolvedDark =
        when (ThemeMode.from(themeMode)) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    val windowMonths by settings.activityWindowMonths.collectAsStateWithLifecycle()
    val openExternally by settings.openLinksExternally.collectAsStateWithLifecycle()
    val splash by settings.splashEnabled.collectAsStateWithLifecycle()
    val motionSystem by settings.motionSystem.collectAsStateWithLifecycle()
    val windowScale by settings.windowAnimationScale.collectAsStateWithLifecycle()
    val transitionScale by settings.transitionAnimationScale.collectAsStateWithLifecycle()
    val animatorScale by settings.animatorDurationScale.collectAsStateWithLifecycle()

    var animateWhich by remember { mutableStateOf<AnimateWhich?>(null) }
    var closing by remember { mutableStateOf(false) }

    // The dialog hosts the sheet, and the sheet leaves by sliding down rather than by the
    // predictive-back scale-down ModalBottomSheet applies. Closing is a two-step: flip the flag
    // to false, let the exit animation play, then dismiss the host.
    LaunchedEffect(closing) {
        if (closing) {
            delay(SHEET_ANIMATION_MS.toLong())
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = { closing = true },
        properties =
            DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true),
    ) {
        LocalizedOverlay {
            BackHandler(enabled = true) { closing = true }
            Box(modifier = Modifier.fillMaxSize()) {
                // Scrim: tap to close, never interactive when the sheet is already leaving.
                Box(
                    modifier =
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f))
                            .clickable(enabled = !closing) { closing = true }
                )
                AnimatedVisibility(
                    visible = !closing,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Column(
                        modifier =
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp)
                    ) {
                        // Drag handle, purely visual — the sheet itself is dismissed by the scrim
                        // or by back, since without a ModalBottomSheet there is no drag.
                        Box(
                            modifier =
                                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier =
                                    Modifier.width(36.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                                alpha = 0.4f
                                            )
                                        )
                            )
                        }

                        SheetHeading(stringResource(R.string.appearance_theme), Icons.Rounded.Palette)
                        BrightnessSelector(
                            selected = ThemeMode.from(themeMode),
                            onSelect = { settings.setThemeMode(it.key) },
                        )

                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        SheetHeading(stringResource(R.string.appearance_color), Icons.Rounded.Colorize)
                        ColorSection(
                            dynamicColor = dynamicColor,
                            seed = seed,
                            dark = resolvedDark,
                            onDynamic = settings::setDynamicColor,
                            onSeed = settings::setSeedColor,
                        )
                        ToggleRow(
                            title = stringResource(R.string.appearance_amoled),
                            icon = Icons.Rounded.DarkMode,
                            subtitle = stringResource(R.string.appearance_amoled_summary),
                            checked = amoled,
                            onCheckedChange = settings::setAmoledBlack,
                        )

                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        SheetHeading(stringResource(R.string.appearance_motion), Icons.Rounded.Animation)
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        ) {
                            listOf(true, false).forEachIndexed { index, system ->
                                SegmentedButton(
                                    selected = motionSystem == system,
                                    onClick = { settings.setMotionSystem(system) },
                                    shape =
                                        SegmentedButtonDefaults.itemShape(index = index, count = 2),
                                ) {
                                    Text(
                                        stringResource(
                                            if (system) R.string.appearance_motion_system
                                            else R.string.appearance_motion_custom
                                        )
                                    )
                                }
                            }
                        }
                        if (!motionSystem) {
                            SheetAction(
                                title = stringResource(R.string.animation_window_scale),
                                icon = Icons.Rounded.Animation,
                                subtitle = "%.2fx".format(windowScale),
                                onClick = { animateWhich = AnimateWhich.Window },
                            )
                            SheetAction(
                                title = stringResource(R.string.animation_transition_scale),
                                icon = Icons.Rounded.Animation,
                                subtitle = "%.2fx".format(transitionScale),
                                onClick = { animateWhich = AnimateWhich.Transition },
                            )
                            SheetAction(
                                title = stringResource(R.string.animation_animator_scale),
                                icon = Icons.Rounded.Animation,
                                subtitle = "%.2fx".format(animatorScale),
                                onClick = { animateWhich = AnimateWhich.Animator },
                            )
                        }

                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        SheetHeading(stringResource(R.string.settings_ambience), Icons.Rounded.Waves)
                        ChoiceRow {
                            AmbienceKind.entries.forEach { kind ->
                                FilterChip(
                                    selected = AmbienceKind.from(ambience) == kind,
                                    onClick = { settings.setHeaderAmbience(kind.key) },
                                    label = { Text(stringResource(kind.labelRes())) },
                                )
                            }
                        }

                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        SheetHeading(stringResource(R.string.settings_activity), Icons.Rounded.History)
                        ChoiceRow {
                            listOf(1, 3, 6, 12, 0).forEach { months ->
                                FilterChip(
                                    selected = windowMonths == months,
                                    onClick = { settings.setActivityWindowMonths(months) },
                                    label = {
                                        Text(
                                            if (months == 0) {
                                                stringResource(R.string.settings_window_all)
                                            } else {
                                                pluralStringResource(
                                                    R.plurals.settings_window_months,
                                                    months,
                                                    months,
                                                )
                                            }
                                        )
                                    },
                                )
                            }
                        }
                        ChoiceRow {
                            ContributorOrder.entries.forEach { option ->
                                FilterChip(
                                    selected = ContributorOrder.from(contributorOrder) == option,
                                    onClick = { settings.setContributorOrder(option.key) },
                                    label = { Text(stringResource(option.labelRes)) },
                                )
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        SheetHeading(stringResource(R.string.settings_navigation), Icons.Rounded.Dashboard)
                        ToggleRow(
                            title = stringResource(R.string.settings_floating_nav),
                            icon = Icons.Rounded.BubbleChart,
                            subtitle = stringResource(R.string.settings_floating_nav_summary),
                            checked = floating,
                            onCheckedChange = settings::setFloatingNav,
                        )
                        SheetAction(
                            title = stringResource(UiR.string.settings_rearrange_panels),
                            icon = Icons.Rounded.Reorder,
                            onClick = {
                                navigator.editingPanels = true
                                closing = true
                            },
                            subtitle = stringResource(UiR.string.settings_rearrange_panels_summary),
                        )

                        HorizontalDivider(Modifier.padding(vertical = 8.dp))

                        DohSettingSection(settings, ServiceLocator.dns.status, ServiceLocator.dns::retry)

                        ToggleRow(
                            title = stringResource(R.string.settings_open_externally),
                            icon = Icons.Rounded.OpenInBrowser,
                            subtitle = stringResource(R.string.settings_open_externally_summary),
                            checked = openExternally,
                            onCheckedChange = settings::setOpenLinksExternally,
                        )
                        ToggleRow(
                            title = stringResource(R.string.settings_splash),
                            icon = Icons.Rounded.Animation,
                            subtitle = stringResource(R.string.settings_splash_summary),
                            checked = splash,
                            onCheckedChange = settings::setSplashEnabled,
                        )
                    }
                }
            }
        }
    }

    animateWhich?.let { which ->
        AnimateScaleDialog(
            which = which,
            current =
                when (which) {
                    AnimateWhich.Window -> windowScale
                    AnimateWhich.Transition -> transitionScale
                    AnimateWhich.Animator -> animatorScale
                },
            onCancel = { animateWhich = null },
            onConfirm = { value ->
                when (which) {
                    AnimateWhich.Window -> settings.setWindowAnimationScale(value)
                    AnimateWhich.Transition -> settings.setTransitionAnimationScale(value)
                    AnimateWhich.Animator -> settings.setAnimatorDurationScale(value)
                }
                animateWhich = null
            },
        )
    }
}

@Composable
private fun AnimateScaleDialog(
    which: AnimateWhich,
    current: Float,
    onCancel: () -> Unit,
    onConfirm: (Float) -> Unit,
) {
    var value by remember(current) { mutableStateOf(current) }
    val title =
        stringResource(
            when (which) {
                AnimateWhich.Window -> R.string.animation_window_scale
                AnimateWhich.Transition -> R.string.animation_transition_scale
                AnimateWhich.Animator -> R.string.animation_animator_scale
            }
        )
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = {
            Column {
                Text("%.2fx".format(value), style = MaterialTheme.typography.headlineSmall)
                Slider(
                    value = value,
                    onValueChange = { value = (it * 100).toInt() / 100f },
                    valueRange = 0f..1.5f,
                    steps = 149,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text(stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun BrightnessSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape =
                    SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                icon = {},
                label = {
                    Icon(
                        mode.icon(),
                        contentDescription = stringResource(mode.labelRes()),
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun ColorSection(
    dynamicColor: Boolean,
    seed: Int,
    dark: Boolean,
    onDynamic: (Boolean) -> Unit,
    onSeed: (Int) -> Unit,
) {
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var wheelOpen by remember { mutableStateOf(false) }
    val custom = !dynamicColor && seed !in SeedScheme.PRESETS

    Row(
        modifier =
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (supportsDynamic) {
            SourceSwatch(
                selected = dynamicColor,
                onClick = {
                    onDynamic(true)
                    wheelOpen = false
                },
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(R.string.appearance_dynamic_color),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        SeedScheme.PRESETS.forEach { preset ->
            val presetScheme = remember(preset, dark) { SeedScheme.of(preset, dark) }
            SourceSwatch(
                selected = !dynamicColor && seed == preset,
                fill = presetScheme.primary,
                onClick = {
                    onDynamic(false)
                    onSeed(preset)
                    wheelOpen = false
                },
            ) {}
        }

        SourceSwatch(
            selected = custom,
            fill = if (custom) MaterialTheme.colorScheme.primary else null,
            onClick = {
                onDynamic(false)
                wheelOpen = !wheelOpen
            },
        ) {
            if (!custom) {
                Icon(
                    Icons.Rounded.Colorize,
                    contentDescription = stringResource(R.string.appearance_custom_color),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    AnimatedVisibility(visible = wheelOpen && !dynamicColor) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val (chroma, hue) = remember(seed) { with(SeedScheme) { Color(seed).toWheel() } }
            ColorWheel(
                hue = hue,
                chroma = chroma,
                dark = dark,
                onChange = { h, c -> onSeed(SeedScheme.wheelColor(h, c).toArgb()) },
                modifier = Modifier.padding(vertical = 8.dp).fillMaxWidth(0.72f),
            )
            Text(
                text = with(SeedScheme) { Color(seed).toHex() },
                style = MaterialTheme.typography.labelLarge,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
    }

    TonalPreview(dynamicColor = dynamicColor, seed = seed, dark = dark)
}

@Composable
private fun SourceSwatch(
    selected: Boolean,
    onClick: () -> Unit,
    fill: Color? = null,
    content: @Composable () -> Unit,
) {
    val ring by
        animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            label = "swatch ring",
        )
    Box(
        modifier =
            Modifier.size(44.dp)
                .border(width = 2.dp, color = ring, shape = CircleShape)
                .padding(4.dp)
                .clip(CircleShape)
                .background(fill ?: MaterialTheme.colorScheme.surfaceContainerHighest)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint =
                    if (fill != null) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TonalPreview(dynamicColor: Boolean, seed: Int, dark: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val swatches =
        if (dynamicColor) {
            listOf(
                scheme.primary,
                scheme.onPrimaryContainer,
                scheme.primaryContainer,
                scheme.secondary,
                scheme.secondaryContainer,
                scheme.tertiary,
                scheme.tertiaryContainer,
                scheme.surfaceContainerHighest,
                scheme.surfaceContainer,
                scheme.surface,
            )
        } else {
            remember(seed, dark) {
                val ramp = SeedScheme.Ramp(with(SeedScheme) { Color(seed).toWheel().second }, 48f)
                SeedScheme.PREVIEW_TONES.map { ramp[it] }
            }
        }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        swatches.forEachIndexed { index, colour ->
            Box(
                modifier =
                    Modifier.weight(1f)
                        .height(28.dp)
                        .clip(
                            when (index) {
                                0 -> RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)
                                swatches.lastIndex ->
                                    RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp)
                                else -> RectangleShape
                            }
                        )
                        .background(colour)
            )
        }
    }
}

private fun ThemeMode.icon() =
    when (this) {
        ThemeMode.System -> Icons.Rounded.BrightnessAuto
        ThemeMode.Light -> Icons.Rounded.LightMode
        ThemeMode.Dark -> Icons.Rounded.DarkMode
    }

private fun ThemeMode.labelRes(): Int =
    when (this) {
        ThemeMode.System -> R.string.appearance_theme_system
        ThemeMode.Light -> R.string.appearance_theme_light
        ThemeMode.Dark -> R.string.appearance_theme_dark
    }

private fun AmbienceKind.labelRes(): Int =
    when (this) {
        AmbienceKind.Snow -> R.string.ambience_snow
        AmbienceKind.Maze -> R.string.ambience_maze
        AmbienceKind.Circuit -> R.string.ambience_circuit
        AmbienceKind.Matrix -> R.string.ambience_matrix
        AmbienceKind.None -> R.string.ambience_none
    }
