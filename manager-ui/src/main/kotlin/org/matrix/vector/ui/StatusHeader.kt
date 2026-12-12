package org.matrix.vector.ui

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.matrix.vector.ui.ambience.AmbienceKind
import org.matrix.vector.ui.ambience.AmbienceSettings
import org.matrix.vector.ui.ambience.AmbientSurface

/**
 * The four looks the status header can wear, decoupled from any one app's domain.
 *
 * A host maps its own state onto these: Vector's framework Active/Degraded/Inactive/Checking,
 * LSPatch's Shizuku granted/ungranted. Each drives the container colour and the status word's
 * colour; the badge beside it is gone, because the word itself says the same thing and the row of
 * icons on the right is what a reader reaches for.
 */
enum class StatusTone {
    Active,
    Warning,
    Error,
    Neutral,
}

/**
 * The top-of-app status pane, with a living [AmbientSurface] behind it — the shared hero both
 * managers open on.
 *
 * The pane is full-bleed and runs under the status bar, tinted by [tone], with only its bottom
 * corners rounded so it reads as one pane hanging from the top edge.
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

            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                    if (detail != null) {
                        Spacer(Modifier.width(10.dp))
                        detail(onContainer)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
                }
            }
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
