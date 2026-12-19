package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.util.coreText
import io.github.wskeei.swipegap.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassGeometry
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure Kotlin presentation and interaction policies shared across self-control overlays.
 */
object OverlayDesignPolicy {
    const val MAX_CUSTOM_MINUTES_DIGITS = 4
    const val COUNTDOWN_WARNING_THRESHOLD_MS = 2L * 60L * 1_000L
    const val COUNTDOWN_CRITICAL_THRESHOLD_MS = 30L * 1_000L

    enum class CountdownUrgency {
        Normal,
        Warning,
        Critical,
    }

    data class ReasonProgress(
        val trimmedLength: Int,
        val minLength: Int,
        val remaining: Int,
        val satisfied: Boolean,
        val fraction: Float,
    )

    private val timeOnlyFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    private val monthDayTimeFormatter = DateTimeFormatter.ofPattern("MM/dd HH:mm", Locale.ROOT)
    private val fullDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.ROOT)

    /**
     * Resolves a trimmed tag name to its canonical existing casing when a case-insensitive match
     * already exists, preventing phantom unselected duplicate tags in the request form.
     */
    fun resolveCanonicalTagName(
        rawInput: String,
        existingTagNames: Collection<String>,
    ): String? {
        val normalized = rawInput.trim()
        if (normalized.isEmpty()) return null
        return existingTagNames.firstOrNull { it.equals(normalized, ignoreCase = true) } ?: normalized
    }

    /**
     * Filters custom duration input to digits only and caps length so `toIntOrNull()` cannot
     * overflow or break layout.
     */
    fun sanitizeCustomMinutesInput(rawInput: String): String {
        return rawInput.filter(Char::isDigit).take(MAX_CUSTOM_MINUTES_DIGITS)
    }

    fun countdownUrgency(remainingMs: Long): CountdownUrgency = when {
        remainingMs <= COUNTDOWN_CRITICAL_THRESHOLD_MS -> CountdownUrgency.Critical
        remainingMs <= COUNTDOWN_WARNING_THRESHOLD_MS -> CountdownUrgency.Warning
        else -> CountdownUrgency.Normal
    }

    fun reasonProgress(
        reasonText: String,
        minLength: Int,
    ): ReasonProgress {
        val safeMin = minLength.coerceAtLeast(0)
        val trimmedLength = reasonText.trim().length
        val remaining = (safeMin - trimmedLength).coerceAtLeast(0)
        val satisfied = trimmedLength >= safeMin
        val fraction = if (safeMin == 0) {
            1f
        } else {
            (trimmedLength.toFloat() / safeMin.toFloat()).coerceIn(0f, 1f)
        }
        return ReasonProgress(
            trimmedLength = trimmedLength,
            minLength = safeMin,
            remaining = remaining,
            satisfied = satisfied,
            fraction = fraction,
        )
    }

    /**
     * Concise, scannable timestamp for overlay headers and elapsed badges.
     */
    fun formatCompactTimestamp(
        epochMs: Long,
        nowEpochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val target = Instant.ofEpochMilli(epochMs).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val targetDate = target.toLocalDate()
        val nowDate = now.toLocalDate()
        return when {
            targetDate == nowDate -> coreText(R.string.i18n_overlay_today, "今天 %1\$s", timeOnlyFormatter.format(target))
            targetDate == nowDate.minusDays(1) -> coreText(R.string.i18n_overlay_yesterday, "昨天 %1\$s", timeOnlyFormatter.format(target))
            target.year == now.year -> monthDayTimeFormatter.format(target)
            else -> fullDateTimeFormatter.format(target)
        }
    }
}

/**
 * Concentric nested panel for content inside a [io.github.wskeei.swipegap.service.LiquidGlassOverlayCard].
 * Follows Apple HIG "no glass-on-glass" and concentric corner geometry (`28dp - 12dp = 16dp`).
 */
@Composable
fun OverlayInsetPanel(
    modifier: Modifier = Modifier,
    padding: Dp = 14.dp,
    accentBorderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val shape = remember {
        LiquidGlassGeometry.concentricShape(
            outerRadius = LiquidGlassShapes.DialogRadius,
            insetPadding = 12.dp,
        )
    }
    val fillColor = when {
        a11y.reduceTransparency -> MaterialTheme.colorScheme.surfaceContainerLow
        palette.isDark -> Color(0xFF232328).copy(alpha = 0.72f)
        else -> Color(0xFFF6F6FA).copy(alpha = 0.86f)
    }
    val borderColor = accentBorderColor
        ?: if (palette.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor)
            .border(
                border = BorderStroke(0.5.dp, borderColor),
                shape = shape,
            )
            .padding(padding),
        content = content,
    )
}

/**
 * High-contrast compact semantic badge pill for overlay headers, modes, and metric deltas.
 */
@Composable
fun OverlayStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            PerfIcon(
                imageVector = leadingIcon,
                tint = contentColor,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * App or rule identity header bar placed at the top of self-control overlays so the user
 * immediately knows what triggered the intervention.
 */
@Composable
fun OverlayAppIdentityHeader(
    title: String,
    badgeText: String,
    modifier: Modifier = Modifier,
    appId: String? = null,
    fallbackIcon: ImageVector = PerfIcon.VerifiedUser,
    subtitle: String? = null,
    badgeContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    badgeContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    badgeIcon: ImageVector? = null,
) {
    val palette = LocalLiquidGlassPalette.current
    val iconShape = RoundedCornerShape(12.dp)
    val iconSurfaceColor = if (palette.isDark) {
        Color.White.copy(alpha = 0.09f)
    } else {
        Color.Black.copy(alpha = 0.05f)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(iconShape)
                .background(iconSurfaceColor)
                .border(
                    width = 0.5.dp,
                    color = palette.cardHairlineBorder,
                    shape = iconShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (!appId.isNullOrBlank()) {
                AppIcon(
                    appId = appId,
                    modifier = Modifier.size(30.dp),
                )
            } else {
                PerfIcon(
                    imageVector = fallbackIcon,
                    tint = badgeContentColor,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        OverlayStatusPill(
            text = badgeText,
            containerColor = badgeContainerColor,
            contentColor = badgeContentColor,
            leadingIcon = badgeIcon,
        )
    }
}

/**
 * Compact, tabular-numeral KPI stat tile for scannable metric strips inside overlays.
 */
@Composable
fun OverlayMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    footnote: String? = null,
) {
    val palette = LocalLiquidGlassPalette.current
    val tileShape = RoundedCornerShape(12.dp)
    val tileBg = if (palette.isDark) {
        Color.White.copy(alpha = 0.06f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }

    Column(
        modifier = modifier
            .clip(tileShape)
            .background(tileBg)
            .border(
                width = 0.5.dp,
                color = palette.cardHairlineBorder,
                shape = tileShape,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!footnote.isNullOrBlank()) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Primary capsule exit button with an integrated smooth countdown progress sweep,
 * paused-inspection support, and explicit Home-failure retry state.
 */
@Composable
fun OverlayCountdownExitButton(
    timeLeftSeconds: Int,
    totalSeconds: Int,
    autoExitPaused: Boolean,
    homeRejected: Boolean,
    homeAccepted: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a11y = LocalLiquidGlassAccessibility.current
    val palette = LocalLiquidGlassPalette.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed,
            reduceMotion = a11y.reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "exit_btn_scale",
    )
    val safeTotal = totalSeconds.coerceAtLeast(1)
    val progressTarget = if (homeRejected || autoExitPaused) {
        1f
    } else {
        (timeLeftSeconds.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, durationMillis = 450),
        label = "exit_btn_progress",
    )
    val baseColor by animateColorAsState(
        targetValue = if (homeRejected) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = LiquidGlassMotion.colorTween(a11y.reduceMotion, 180),
        label = "exit_btn_color",
    )
    val contentColor = if (homeRejected) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .drawBehind {
                drawRect(baseColor.copy(alpha = if (palette.isDark) 0.72f else 0.78f))
                val width = size.width * animatedProgress.coerceIn(0f, 1f)
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                drawRect(baseColor, Offset(left, 0f), Size(width, size.height))
            }
            .border(
                width = 0.75.dp,
                color = Color.White.copy(alpha = 0.30f),
                shape = CircleShape,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = {
                    if (homeRejected) {
                        LiquidGlassHaptics.reject(view)
                    } else {
                        LiquidGlassHaptics.confirm(view)
                    }
                    onClick()
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Text(
                    text = when {
                        homeRejected -> app.getString(R.string.i18n_overlay_could_not_go_home_tap_to_retry_or_go_home_manually)
                        homeAccepted -> app.getString(R.string.i18n_overlay_got_it)
                        autoExitPaused -> app.getString(R.string.i18n_overlay_not_now_go_home)
                        else -> app.getString(R.string.i18n_overlay_not_now_exit)
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!homeRejected && !autoExitPaused) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "${timeLeftSeconds.coerceAtLeast(0)}s",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                            color = contentColor,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun overlaySemanticPositiveColor(): Color {
    return if (LocalLiquidGlassPalette.current.isDark) {
        LiquidGlassColors.DarkGreen
    } else {
        LiquidGlassColors.LightOnGreenContainer
    }
}

@Composable
internal fun overlaySemanticPositiveContainer(): Pair<Color, Color> {
    val isDark = LocalLiquidGlassPalette.current.isDark
    return if (isDark) {
        LiquidGlassColors.DarkGreenContainer to LiquidGlassColors.DarkOnGreenContainer
    } else {
        LiquidGlassColors.LightGreenContainer to LiquidGlassColors.LightOnGreenContainer
    }
}

@Composable
internal fun overlaySemanticWarningColor(): Color {
    return if (LocalLiquidGlassPalette.current.isDark) {
        LiquidGlassColors.DarkOrange
    } else {
        Color(0xFF8C5100)
    }
}

@Composable
internal fun overlaySemanticWarningContainer(): Pair<Color, Color> {
    val isDark = LocalLiquidGlassPalette.current.isDark
    return if (isDark) {
        Color(0xFF3A280B) to Color(0xFFFFCA6B)
    } else {
        Color(0xFFFFF4E0) to Color(0xFF9A5B00)
    }
}
