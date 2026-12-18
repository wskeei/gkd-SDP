package io.github.wskeei.swipegap.ui.style

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.util.AndroidTarget

/**
 * AGSL optical meniscus + Fresnel rim specular shader (Android 13 / API 33+).
 * Renders an analytical curved-glass optical highlight with restrained prismatic rim sheen
 * and directional top-left incident light + soft bottom-right bounce reflection.
 */
private const val LIQUID_GLASS_OPTICAL_AGSL = """
    uniform float2 uSize;
    uniform float uRadius;
    uniform float4 uTopColor;
    uniform float4 uBottomColor;
    uniform float uIsDark;
    uniform float uPressBoost;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = uSize * 0.5;
        float2 p = fragCoord - halfSize;
        float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
        float d = sdRoundedBox(p, halfSize, r);

        // Soft vertical body luminosity gradient
        float ny = clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);
        float nx = clamp(fragCoord.x / max(uSize.x, 1.0), 0.0, 1.0);
        float4 body = mix(uTopColor, uBottomColor, smoothstep(0.0, 1.0, ny));

        // Analytical edge proximity for optical lensing meniscus (inner ~10px rim)
        float edgeDist = max(-d, 0.0);
        float meniscus = exp(-edgeDist * 0.24);
        float outerRim = exp(-edgeDist * 0.85);

        // Directional top-left specular + bottom-right subtle bounce
        float topLeftLight = clamp(1.0 - (nx * 0.42 + ny * 0.85), 0.0, 1.0);
        float bottomRightBounce = clamp((nx * 0.45 + ny * 0.78) - 0.55, 0.0, 1.0);

        float specIntensity = mix(0.42, 0.22, uIsDark) + uPressBoost * 0.14;
        float3 specular = float3(1.0) * (
            outerRim * (topLeftLight * 0.95 + bottomRightBounce * 0.30) * specIntensity +
            meniscus * (1.0 - ny) * mix(0.16, 0.08, uIsDark)
        );

        // Subtle cool/warm optical dispersion at the refracting rim
        float3 dispersion = float3(0.76, 0.90, 1.0) * outerRim * topLeftLight * mix(0.10, 0.14, uIsDark);

        // Interactive press bloom across the center of the glass lens
        float centerBloom = (1.0 - length((p / max(halfSize, float2(1.0)))) * 0.6) * uPressBoost * 0.10;

        float3 rgb = clamp(body.rgb + specular + dispersion + float3(centerBloom), 0.0, 1.0);
        float alpha = clamp(body.a + outerRim * 0.10 + uPressBoost * 0.05, 0.0, 1.0);
        return half4(rgb * alpha, alpha);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun rememberOpticalGlassShader(): RuntimeShader? = runCatching {
    RuntimeShader(LIQUID_GLASS_OPTICAL_AGSL)
}.getOrNull()

/**
 * Applies Apple HIG-compliant Liquid Glass material to navigation chrome, floating bars, pills,
 * sheets, and dialogs. Automatically enforces:
 * - Reduce Transparency -> opaque high-contrast surface
 * - No glass-on-glass -> restrained tonal fill when nested inside another glass container
 * - API 33+ AGSL optical meniscus + Fresnel rim sheen, with crisp multi-layer fallback on API 26-32
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = LiquidGlassShapes.Capsule,
    variant: LiquidGlassPolicy.GlassVariant = LiquidGlassPolicy.GlassVariant.Regular,
    tintColor: Color? = null,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    cornerRadiusHint: Dp = 28.dp,
    pressHighlight: Float = 0f,
): Modifier = composed {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val insideGlass = LocalInsideLiquidGlass.current
    val colorScheme = MaterialTheme.colorScheme

    val mode = LiquidGlassPolicy.resolveEffectiveGlassMode(
        requested = variant,
        isInsideGlassContainer = insideGlass,
        reduceTransparency = a11y.reduceTransparency,
    )

    when (mode) {
        is LiquidGlassPolicy.EffectiveGlassMode.OpaqueAccessible -> {
            val fill = when {
                variant == LiquidGlassPolicy.GlassVariant.Tinted && tintColor != null -> tintColor
                else -> palette.opaqueAccessibleFill
            }
            this
                .shadow(
                    elevation = if (elevation > 0.dp) elevation * 0.6f else 0.dp,
                    shape = shape,
                    ambientColor = palette.ambientShadow,
                    spotColor = palette.ambientShadow,
                )
                .clip(shape)
                .background(fill)
                .border(
                    width = 1.dp,
                    color = colorScheme.outlineVariant,
                    shape = shape,
                )
        }

        is LiquidGlassPolicy.EffectiveGlassMode.NestedOnGlass -> {
            val fill = when {
                variant == LiquidGlassPolicy.GlassVariant.Tinted && tintColor != null ->
                    tintColor.copy(alpha = if (palette.isDark) 0.28f else 0.18f)
                else -> palette.nestedOnGlassFill
            }
            this
                .clip(shape)
                .background(fill)
        }

        is LiquidGlassPolicy.EffectiveGlassMode.LiquidGlass -> {
            val topFill = when (mode.variant) {
                LiquidGlassPolicy.GlassVariant.Regular -> palette.regularTopFill
                LiquidGlassPolicy.GlassVariant.Clear -> palette.clearTopFill
                LiquidGlassPolicy.GlassVariant.Tinted -> {
                    val accent = tintColor ?: colorScheme.primary
                    accent.copy(alpha = if (palette.isDark) 0.84f else 0.88f)
                }
            }
            val bottomFill = when (mode.variant) {
                LiquidGlassPolicy.GlassVariant.Regular -> palette.regularBottomFill
                LiquidGlassPolicy.GlassVariant.Clear -> palette.clearBottomFill
                LiquidGlassPolicy.GlassVariant.Tinted -> {
                    val accent = tintColor ?: colorScheme.primary
                    accent.copy(alpha = if (palette.isDark) 0.72f else 0.78f)
                }
            }

            val specularRim = remember(
                palette,
                mode.variant,
                tintColor,
            ) {
                if (mode.variant == LiquidGlassPolicy.GlassVariant.Tinted) {
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.62f),
                            Color.White.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.28f),
                        ),
                    )
                } else {
                    Brush.linearGradient(
                        colors = listOf(
                            palette.specularTopHighlight,
                            palette.specularMidHighlight,
                            palette.specularBottomBounce,
                        ),
                    )
                }
            }

            val shader = if (AndroidTarget.TIRAMISU) {
                remember { rememberOpticalGlassShader() }
            } else {
                null
            }

            val shadowMod = if (elevation > 0.dp) {
                Modifier.shadow(
                    elevation = elevation,
                    shape = shape,
                    ambientColor = palette.ambientShadow,
                    spotColor = palette.ambientShadow,
                )
            } else {
                Modifier
            }

            this
                .then(shadowMod)
                .clip(shape)
                .drawWithCache {
                    val radiusPx = if (shape == CircleShape) {
                        minOf(size.width, size.height) * 0.5f
                    } else {
                        cornerRadiusHint.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
                    }

                    val fallbackBodyBrush = Brush.verticalGradient(
                        colors = listOf(topFill, bottomFill),
                    )
                    val topBevelBrush = Brush.verticalGradient(
                        colors = listOf(
                            palette.innerTopGlow.copy(
                                alpha = (palette.innerTopGlow.alpha + pressHighlight * 0.14f).coerceAtMost(0.95f)
                            ),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.45f).coerceAtLeast(1f),
                    )

                    onDrawBehind {
                        if (AndroidTarget.TIRAMISU && shader != null && size.width > 1f && size.height > 1f) {
                            shader.setFloatUniform("uSize", size.width, size.height)
                            shader.setFloatUniform("uRadius", radiusPx)
                            shader.setFloatUniform(
                                "uTopColor",
                                topFill.red,
                                topFill.green,
                                topFill.blue,
                                topFill.alpha,
                            )
                            shader.setFloatUniform(
                                "uBottomColor",
                                bottomFill.red,
                                bottomFill.green,
                                bottomFill.blue,
                                bottomFill.alpha,
                            )
                            shader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
                            shader.setFloatUniform("uPressBoost", pressHighlight.coerceIn(0f, 1f))
                            drawRect(brush = ShaderBrush(shader))
                        } else {
                            drawRect(brush = fallbackBodyBrush)
                            drawRect(brush = topBevelBrush)
                        }
                    }
                }
                .border(
                    border = BorderStroke(borderWidth, specularRim),
                    shape = shape,
                )
        }
    }
}

/**
 * Floating Liquid Glass container that establishes a glass chrome scope so child controls never
 * stack glass-on-glass.
 */
@Composable
fun LiquidGlassContainer(
    modifier: Modifier = Modifier,
    shape: Shape = LiquidGlassShapes.Capsule,
    variant: LiquidGlassPolicy.GlassVariant = LiquidGlassPolicy.GlassVariant.Regular,
    tintColor: Color? = null,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    cornerRadiusHint: Dp = 28.dp,
    pressHighlight: Float = 0f,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.liquidGlassSurface(
            shape = shape,
            variant = variant,
            tintColor = tintColor,
            elevation = elevation,
            borderWidth = borderWidth,
            cornerRadiusHint = cornerRadiusHint,
            pressHighlight = pressHighlight,
        ),
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(LocalInsideLiquidGlass provides true) {
            content()
        }
    }
}

/**
 * Circular floating Liquid Glass action button used in decoupled TopAppBars and toolbars
 * (Apple iOS 26 circular glass chrome pill).
 */
@Composable
fun LiquidGlassPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    variant: LiquidGlassPolicy.GlassVariant = LiquidGlassPolicy.GlassVariant.Regular,
    tintColor: Color? = null,
    contentColor: Color = LocalContentColor.current,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val a11y = LocalLiquidGlassAccessibility.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = a11y.reduceMotion,
        ),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "glass_pill_scale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "glass_pill_glow",
    )

    LiquidGlassContainer(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.45f
            }
            .clickable(
                enabled = enabled,
                onClick = onClick,
                onClickLabel = onClickLabel,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
            ),
        shape = CircleShape,
        variant = variant,
        tintColor = tintColor,
        elevation = 6.dp,
        pressHighlight = pressGlow,
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Apple iOS 26 Scroll-Edge Effect veil: softly feathers scrolling content behind floating
 * top navigation bars and bottom floating tab bars.
 */
@Composable
fun LiquidGlassScrollEdge(
    fromTop: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val edge = palette.scrollEdgeColor
    val effectiveIntensity = intensity.coerceIn(0f, 1f)
    if (effectiveIntensity <= 0.01f) return

    val topAlpha = if (a11y.reduceTransparency) 0.96f else 0.88f
    val midAlpha = if (a11y.reduceTransparency) 0.72f else 0.48f
    val colors = if (fromTop) {
        listOf(
            edge.copy(alpha = topAlpha * effectiveIntensity),
            edge.copy(alpha = midAlpha * effectiveIntensity),
            Color.Transparent,
        )
    } else {
        listOf(
            Color.Transparent,
            edge.copy(alpha = midAlpha * effectiveIntensity),
            edge.copy(alpha = topAlpha * effectiveIntensity),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(colors)),
    )
}

/**
 * Clean Apple HIG Content Layer card border (subtle crisp hairline, never double-glass).
 */
@Composable
fun liquidGlassContentBorder(): BorderStroke = BorderStroke(
    width = 0.5.dp,
    color = LocalLiquidGlassPalette.current.cardHairlineBorder,
)
