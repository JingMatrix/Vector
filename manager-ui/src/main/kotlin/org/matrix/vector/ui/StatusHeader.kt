package org.matrix.vector.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import org.matrix.vector.ui.ambience.AmbienceKind
import org.matrix.vector.ui.ambience.AmbienceSettings
import org.matrix.vector.ui.ambience.AmbientSurface

/**
 * The four looks the status header can wear, decoupled from any one app's domain.
 *
 * A host maps its own state onto these: Vector's framework Active/Degraded/Inactive/Checking,
 * LSPatch's Shizuku granted/ungranted. Each drives the container colour, the badge's shape and
 * motion, and its glyph.
 */
enum class StatusTone {
    Active,
    Warning,
    Error,
    Neutral,
}

/**
 * The top-of-app status pane, with a living [AmbientSurface] behind it.
 *
 * There is no app bar above it and no separate status row. The pane is full-bleed and runs under
 * the status bar, tinted by [tone], with only its bottom corners rounded so it reads as one pane
 * hanging from the top edge.
 */
@Composable
fun StatusHeader(
    brand: String,
    statusWord: String,
    tone: StatusTone,
    ambience: AmbienceKind,
    modifier: Modifier = Modifier,
    ambienceSettings: AmbienceSettings = AmbienceSettings.Ephemeral,
    statusContentDescription: String = statusWord,
    onOpenStatus: (() -> Unit)? = null,
    appearanceLabel: String? = null,
    onOpenAppearance: (() -> Unit)? = null,
    languageLabel: String? = null,
    onOpenLanguage: (() -> Unit)? = null,
    onBrandTap: (() -> Unit)? = null,
    detail: (@Composable (contentColor: Color) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme

    val container by
        animateColorAsState(
            when (tone) {
                StatusTone.Active -> colors.primaryContainer
                StatusTone.Warning -> colors.tertiaryContainer
                StatusTone.Error -> colors.errorContainer
                StatusTone.Neutral -> colors.surfaceContainer
            },
            animationSpec = tween(420),
            label = "headerContainer",
        )
    val onContainer by
        animateColorAsState(
            when (tone) {
                StatusTone.Active -> colors.onPrimaryContainer
                StatusTone.Warning -> colors.onTertiaryContainer
                StatusTone.Error -> colors.onErrorContainer
                StatusTone.Neutral -> colors.onSurfaceVariant
            },
            animationSpec = tween(420),
            label = "headerOnContainer",
        )

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(container, container.copy(alpha = 0.82f).compositeOverSurface())
                    )
                )
    ) {
        AmbientSurface(
            kind = ambience,
            tint = onContainer,
            modifier = Modifier.matchParentSize(),
            settings = ambienceSettings,
        )

        Column(
            modifier =
                Modifier.windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 20.dp)
        ) {
            Spacer(Modifier.height(66.dp))

            Row(verticalAlignment = Alignment.Top) {
                Box(modifier = Modifier.height(HEADLINE_ROW), contentAlignment = Alignment.Center) {
                    StatusIndicator(
                        tone = tone,
                        tint = onContainer,
                        onClick = onOpenStatus,
                        contentDescription = statusContentDescription,
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                            val brandModifier =
                                if (onBrandTap == null) Modifier
                                else
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onBrandTap,
                                    )
                            Text(
                                text = brand,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Normal,
                                color = onContainer.copy(alpha = 0.62f),
                                modifier = brandModifier,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = statusWord,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = onContainer,
                            )
                        }
                        if (onOpenStatus != null || onOpenAppearance != null || onOpenLanguage != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (onOpenStatus != null) {
                                    IconButton(
                                        onClick = onOpenStatus,
                                        modifier = Modifier.size(ICON_BUTTON),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Settings,
                                            contentDescription = statusContentDescription,
                                            tint = onContainer,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                                if (onOpenAppearance != null) {
                                    IconButton(
                                        onClick = onOpenAppearance,
                                        modifier = Modifier.size(ICON_BUTTON),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Palette,
                                            contentDescription = appearanceLabel,
                                            tint = onContainer,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                                if (onOpenLanguage != null) {
                                    IconButton(
                                        onClick = onOpenLanguage,
                                        modifier = Modifier.size(ICON_BUTTON),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Language,
                                            contentDescription = languageLabel,
                                            tint = onContainer,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (detail != null) {
                        Spacer(Modifier.height(2.dp))
                        detail(onContainer)
                    }
                }
            }
        }
    }
}

/**
 * The status badge: a shape that changes with [tone], a breath while Active, and — only when it is
 * a door to somewhere ([onClick] non-null) — the tone's own glyph. No gear, no morph: the badge
 * reports a state and nothing else.
 */
@Composable
private fun StatusIndicator(
    tone: StatusTone,
    tint: Color,
    onClick: (() -> Unit)?,
    contentDescription: String,
) {
    val corner by
        animateFloatAsState(
            when (tone) {
                StatusTone.Active -> 34f
                StatusTone.Warning -> 42f
                else -> 50f
            },
            animationSpec = tween(420),
            label = "indicatorCorner",
        )

    val breathing = rememberInfiniteTransition(label = "indicatorBreath")
    val pulse by
        breathing.animateFloat(
            initialValue = 1f,
            targetValue = 1.05f,
            animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
            label = "indicatorPulse",
        )

    val icon =
        when (tone) {
            StatusTone.Active -> Icons.Rounded.Settings
            StatusTone.Warning -> Icons.Rounded.PriorityHigh
            StatusTone.Error -> Icons.Rounded.Close
            StatusTone.Neutral -> null
        }

    val base =
        Modifier.size(52.dp)
            .scale(if (tone == StatusTone.Active) pulse else 1f)
            .clip(RoundedCornerShape(percent = corner.toInt()))
            .background(tint.copy(alpha = RESTING_FILL))
    Box(
        modifier =
            (if (onClick == null) base else base.clickable(onClick = onClick)).semantics {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun Color.compositeOverSurface(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return Color(
        red = red * alpha + surface.red * (1 - alpha),
        green = green * alpha + surface.green * (1 - alpha),
        blue = blue * alpha + surface.blue * (1 - alpha),
        alpha = 1f,
    )
}

private val ICON_BUTTON = 38.dp
private val HEADLINE_ROW = ICON_BUTTON * 2
private const val RESTING_FILL = 0.15f
