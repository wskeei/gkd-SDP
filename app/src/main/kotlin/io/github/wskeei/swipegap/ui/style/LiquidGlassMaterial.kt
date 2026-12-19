package io.github.wskeei.swipegap.ui.style

import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.util.AndroidTarget

/**
 * Shared backdrop capture state for Apple Liquid Glass optical sampling.
 * Captures ONLY the underlying content subtree into a GPU RenderNode-backed GraphicsLayer so
 * sibling floating chrome (TabBar, TopAppBar pills, Scroll-Edge, FAB) can sample, blur, boost
 * vibrancy, and refract live scrolling content without self-recursion.
 */
@Stable
class LiquidGlassBackdropState(
    val contentLayer: GraphicsLayer,
) {
    var rootOriginInRoot by mutableStateOf(Offset.Zero)
    var tiltOffset by mutableStateOf(Offset.Zero)
    var isCaptured by mutableStateOf(false)
}

val LocalLiquidGlassBackdrop = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }

/**
 * Creates a [LiquidGlassBackdropState] backed by a Compose [GraphicsLayer] and optional low-power
 * specular tilt highlight sensor (automatically disabled in background, under Reduce Motion,
 * Reduce Transparency, or Power Save Mode).
 */
@Composable
fun rememberLiquidGlassBackdropState(
    enableSpecularTilt: Boolean = true,
): LiquidGlassBackdropState {
    val contentLayer = rememberGraphicsLayer()
    val state = remember(contentLayer) { LiquidGlassBackdropState(contentLayer) }
    val a11y = LocalLiquidGlassAccessibility.current
    val isInspection = LocalInspectionMode.current
    val tiltEnabled = AndroidTarget.S && enableSpecularTilt &&
        !isInspection &&
        LiquidGlassPolicy.shouldEnableTiltHighlight(
            reduceMotion = a11y.reduceMotion,
            reduceTransparency = a11y.reduceTransparency,
            powerSaveMode = a11y.powerSaveMode,
        )

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(context, state, lifecycleOwner, tiltEnabled) {
        if (!tiltEnabled) {
            state.tiltOffset = Offset.Zero
            onDispose {}
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (sensorManager == null || sensor == null) {
                state.tiltOffset = Offset.Zero
                onDispose {}
            } else {
                var filteredX = 0f
                var filteredY = 0f
                var lastEmitNs = 0L
                var registered = false
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        val now = event.timestamp
                        // Throttle to <= 25Hz for minimal battery overhead
                        if (now - lastEmitNs < 40_000_000L) return
                        lastEmitNs = now
                        val nx = (event.values.getOrElse(0) { 0f } / 9.81f).coerceIn(-1f, 1f)
                        val ny = (event.values.getOrElse(1) { 0f } / 9.81f).coerceIn(-1f, 1f)
                        filteredX += (nx - filteredX) * 0.16f
                        filteredY += (ny - filteredY) * 0.16f
                        val next = Offset(filteredX, filteredY)
                        if ((next - state.tiltOffset).getDistanceSquared() > 0.0004f) {
                            state.tiltOffset = next
                        }
                    }

                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
                }

                fun startListening() {
                    if (registered) return
                    registered = runCatching {
                        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                    }.getOrDefault(false)
                }

                fun stopListening() {
                    if (registered) {
                        runCatching { sensorManager.unregisterListener(listener) }
                        registered = false
                    }
                    filteredX = 0f
                    filteredY = 0f
                    lastEmitNs = 0L
                    state.tiltOffset = Offset.Zero
                }

                val lifecycleObserver = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> startListening()
                        Lifecycle.Event.ON_PAUSE,
                        Lifecycle.Event.ON_STOP,
                        Lifecycle.Event.ON_DESTROY -> stopListening()
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
                if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    startListening()
                }
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                    stopListening()
                }
            }
        }
    }
    return state
}

/**
 * Marks the scrolling content layer as the optical backdrop source for sibling Liquid Glass chrome.
 * On API < 31 or when Reduce Transparency / Power Save is active, skips offscreen recording for
 * zero GPU overhead.
 */
fun Modifier.liquidGlassBackdropSource(
    state: LiquidGlassBackdropState,
): Modifier = composed {
    val a11y = LocalLiquidGlassAccessibility.current
    val captureEnabled = AndroidTarget.S && !a11y.reduceTransparency && !a11y.powerSaveMode
    LaunchedEffect(captureEnabled, state) {
        if (!captureEnabled) {
            state.isCaptured = false
        }
    }
    if (!captureEnabled) {
        this
    } else {
        this
            .onGloballyPositioned { coordinates ->
                state.rootOriginInRoot = coordinates.positionInRoot()
            }
            .drawWithContent {
                if (size.width > 1f && size.height > 1f) {
                    state.contentLayer.record {
                        this@drawWithContent.drawContent()
                    }
                    if (!state.isCaptured) {
                        state.isCaptured = true
                    }
                    drawLayer(state.contentLayer)
                } else {
                    drawContent()
                }
            }
    }
}

/**
 * API 33+ AGSL Real-Time Backdrop Refraction + Vibrancy + Adaptive Luminosity + Fresnel Rim shader.
 * Receives the hardware-blurred backdrop texture via `uniform shader uBackdrop`.
 */
private const val LIQUID_GLASS_BACKDROP_REFRACTION_AGSL = """
    uniform shader uBackdrop;
    uniform float2 uSize;
    uniform float uRadius;
    uniform float uGutter;
    uniform float uRimScale;
    uniform float uSaturation;
    uniform float uRefractionPx;
    uniform float uDispersionPx;
    uniform float4 uTopColor;
    uniform float4 uBottomColor;
    uniform float uIsDark;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    float2 sdfNormal(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        float2 corner = max(q, float2(0.0));
        float len = length(corner);
        if (len > 0.0001) return sign(p) * corner / len;
        return q.x > q.y ? float2(sign(p.x), 0.0) : float2(0.0, sign(p.y));
    }

    half4 main(float2 layerCoord) {
        // The filter input extends beyond the view. Geometry stays in the original surface space.
        float2 fragCoord = layerCoord - float2(uGutter);
        float2 halfSize = uSize * 0.5;
        float2 p = fragCoord - halfSize;
        float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
        float d = sdRoundedBox(p, halfSize, r);

        float edgeDist = max(-d, 0.0);
        float refractBand = max(uRefractionPx, 1.0);
        float lensEdge = clamp(1.0 - edgeDist / refractBand, 0.0, 1.0);
        float bend = lensEdge * lensEdge;

        float2 nrm = sdfNormal(p, halfSize, r);
        float2 refractOffset = -nrm * bend * (uRefractionPx * 0.42);
        float2 sampleCoord = clamp(fragCoord + refractOffset, float2(0.5), max(uSize - float2(0.5), float2(0.5)));

        // Restrained RGB chromatic dispersion strictly on outer meniscus (<= 1.2px)
        float2 disp = nrm * bend * uDispersionPx;
        float2 rCoord = clamp(sampleCoord + disp, float2(0.5), max(uSize - float2(0.5), float2(0.5)));
        float2 bCoord = clamp(sampleCoord - disp, float2(0.5), max(uSize - float2(0.5), float2(0.5)));

        half4 sG = uBackdrop.eval(sampleCoord + float2(uGutter));
        float3 bgRgb = float3(sG.rgb) / max(float(sG.a), 0.001);
        // Interior rays coincide. Only the curved rim needs separate red/blue taps.
        if (bend > 0.0) {
            half4 sR = uBackdrop.eval(rCoord + float2(uGutter));
            half4 sB = uBackdrop.eval(bCoord + float2(uGutter));
            bgRgb.r = float(sR.r) / max(float(sR.a), 0.001);
            bgRgb.b = float(sB.b) / max(float(sB.a), 0.001);
        }
        bgRgb = clamp(bgRgb, 0.0, 1.0);

        // Vibrancy / saturation boost so glass stays luminous and never turns muddy grey
        float lum = dot(bgRgb, float3(0.2126, 0.7152, 0.0722));
        bgRgb = clamp(mix(float3(lum), bgRgb, uSaturation), 0.0, 1.0);

        // Vertical Liquid Glass tint veil with local Adaptive Luminosity (WCAG >= 4.5:1)
        float ny = clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);
        float4 body = mix(uTopColor, uBottomColor, smoothstep(0.0, 1.0, ny));
        float adaptiveBoost = mix((1.0 - lum) * 0.22, lum * 0.24, uIsDark);
        float veilAlpha = clamp(body.a + adaptiveBoost, 0.35, 0.92);
        float3 composited = mix(bgRgb, body.rgb, veilAlpha);

        // Directional Fresnel specular rim + subtle tilt-reactive incident light
        float meniscus = exp(-edgeDist * uRimScale * 0.26);
        float outerRim = exp(-edgeDist * uRimScale * 0.90);
        float2 lightDir = normalize(float2(-0.42, -0.88));
        float topLeftLight = clamp(dot(nrm, lightDir) * 0.55 + 0.45, 0.0, 1.0);
        float bottomRightBounce = clamp(dot(nrm, -lightDir), 0.0, 1.0);

        float specIntensity = mix(0.46, 0.26, uIsDark);
        float3 specular = float3(1.0) * (
            outerRim * (topLeftLight * 0.95 + bottomRightBounce * 0.32) * specIntensity +
            meniscus * (1.0 - ny) * mix(0.14, 0.08, uIsDark)
        );

        float3 finalRgb = clamp(composited + specular, 0.0, 1.0);
        return half4(finalRgb, 1.0);
    }
"""

/**
 * API 33+ AGSL Progressive Scroll-Edge Blur shader.
 * Smoothly blends blurred backdrop pixels from 0% opacity at the content boundary to full
 * frosted vibrancy + gentle canvas veil at the screen edge.
 */
private const val LIQUID_GLASS_PROGRESSIVE_EDGE_AGSL = """
    uniform shader uBackdrop;
    uniform float2 uSize;
    uniform float uFromTop;
    uniform float4 uEdgeColor;
    uniform float uSaturation;

    half4 main(float2 fragCoord) {
        float ny = clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);
        float progress = uFromTop > 0.5 ? (1.0 - ny) : ny;

        // Smooth Hermite progressive blur envelope: zero hard seam on content side
        float blurMask = smoothstep(0.02, 0.95, progress);
        if (blurMask <= 0.002) {
            return half4(0.0);
        }

        half4 s = uBackdrop.eval(clamp(fragCoord, float2(0.5), max(uSize - float2(0.5), float2(0.5))));
        float3 bg = clamp(s.rgb / max(float(s.a), 0.001), 0.0, 1.0);
        float lum = dot(bg, float3(0.2126, 0.7152, 0.0722));
        bg = clamp(mix(float3(lum), bg, uSaturation), 0.0, 1.0);

        float veil = smoothstep(0.12, 1.0, progress) * uEdgeColor.a;
        float3 rgb = clamp(mix(bg, uEdgeColor.rgb, veil), 0.0, 1.0);
        return half4(rgb * blurMask, blurMask);
    }
"""

/**
 * Analytical AGSL optical meniscus + Fresnel rim specular shader used when no live backdrop
 * capture source is attached (e.g., standalone previews, dialogs, or fallback frames).
 */
private const val LIQUID_GLASS_OPTICAL_AGSL = """
    uniform float2 uSize;
    uniform float uRadius;
    uniform float4 uTopColor;
    uniform float4 uBottomColor;
    uniform float uIsDark;
    uniform float uPressBoost;
    uniform float2 uTilt;

    float sdRoundedBox(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + float2(r);
        return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = uSize * 0.5;
        float2 p = fragCoord - halfSize;
        float r = clamp(uRadius, 1.0, min(halfSize.x, halfSize.y));
        float d = sdRoundedBox(p, halfSize, r);

        float ny = clamp(fragCoord.y / max(uSize.y, 1.0), 0.0, 1.0);
        float nx = clamp(fragCoord.x / max(uSize.x, 1.0), 0.0, 1.0);
        float4 body = mix(uTopColor, uBottomColor, smoothstep(0.0, 1.0, ny));

        float edgeDist = max(-d, 0.0);
        float meniscus = exp(-edgeDist * 0.24);
        float outerRim = exp(-edgeDist * 0.85);

        float topLeftLight = clamp(1.0 - ((nx - uTilt.x * 0.15) * 0.42 + (ny - uTilt.y * 0.12) * 0.85), 0.0, 1.0);
        float bottomRightBounce = clamp((nx * 0.45 + ny * 0.78) - 0.55, 0.0, 1.0);

        float specIntensity = mix(0.42, 0.22, uIsDark) + uPressBoost * 0.14;
        float3 specular = float3(1.0) * (
            outerRim * (topLeftLight * 0.95 + bottomRightBounce * 0.30) * specIntensity +
            meniscus * (1.0 - ny) * mix(0.16, 0.08, uIsDark)
        );

        float3 dispersion = float3(0.76, 0.90, 1.0) * outerRim * topLeftLight * mix(0.10, 0.14, uIsDark);
        float centerBloom = clamp(1.0 - length(p / max(halfSize, float2(1.0))) * 0.6, 0.0, 1.0) * uPressBoost * 0.10;

        float3 rgb = clamp(body.rgb + specular + dispersion + float3(centerBloom), 0.0, 1.0);
        float alpha = clamp(body.a + outerRim * 0.10 + uPressBoost * 0.05, 0.0, 1.0);
        return half4(rgb * alpha, alpha);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createOpticalGlassShader(): RuntimeShader? = runCatching {
    RuntimeShader(LIQUID_GLASS_OPTICAL_AGSL)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createBackdropRefractionShader(): RuntimeShader? = runCatching {
    RuntimeShader(LIQUID_GLASS_BACKDROP_REFRACTION_AGSL)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createProgressiveEdgeShader(): RuntimeShader? = runCatching {
    RuntimeShader(LIQUID_GLASS_PROGRESSIVE_EDGE_AGSL)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.S)
private fun buildRenderEffectBackdrop(
    blurPx: Float,
    saturationBoost: Float,
): RenderEffect? = runCatching {
    val safeBlur = blurPx.coerceAtLeast(1f)
    val blur = RenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.MIRROR)
    val matrix = ColorMatrix().apply { setSaturation(saturationBoost) }
    val vibrancy = RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(matrix))
    RenderEffect.createChainEffect(vibrancy, blur)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildAgslRefractionRenderEffect(
    shader: RuntimeShader,
    blurPx: Float,
    sampleW: Float,
    sampleH: Float,
    radiusPx: Float,
    gutter: Int,
    sampleScale: Float,
    saturation: Float,
    refractionPx: Float,
    dispersionPx: Float,
    topFill: Color,
    bottomFill: Color,
    isDark: Boolean,
): RenderEffect? = runCatching {
    val safeBlur = blurPx.coerceAtLeast(1f)
    val blur = RenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.MIRROR)
    shader.setFloatUniform("uSize", sampleW, sampleH)
    shader.setFloatUniform("uRadius", radiusPx)
    shader.setFloatUniform("uGutter", gutter.toFloat())
    shader.setFloatUniform("uRimScale", 0.5f / sampleScale)
    shader.setFloatUniform("uSaturation", saturation)
    shader.setFloatUniform("uRefractionPx", refractionPx)
    shader.setFloatUniform("uDispersionPx", dispersionPx)
    shader.setFloatUniform("uTopColor", topFill.red, topFill.green, topFill.blue, topFill.alpha)
    shader.setFloatUniform(
        "uBottomColor",
        bottomFill.red,
        bottomFill.green,
        bottomFill.blue,
        bottomFill.alpha,
    )
    shader.setFloatUniform("uIsDark", if (isDark) 1f else 0f)
    val runtimeEffect = RenderEffect.createRuntimeShaderEffect(shader, "uBackdrop")
    RenderEffect.createChainEffect(runtimeEffect, blur)
}.getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildProgressiveEdgeRenderEffect(
    shader: RuntimeShader,
    blurPx: Float,
    sampleW: Float,
    sampleH: Float,
    fromTop: Boolean,
    edgeColor: Color,
    edgeVeilAlpha: Float,
    saturation: Float,
): RenderEffect? = runCatching {
    val safeBlur = blurPx.coerceAtLeast(1f)
    val blur = RenderEffect.createBlurEffect(safeBlur, safeBlur, Shader.TileMode.MIRROR)
    shader.setFloatUniform("uSize", sampleW, sampleH)
    shader.setFloatUniform("uFromTop", if (fromTop) 1f else 0f)
    shader.setFloatUniform("uEdgeColor", edgeColor.red, edgeColor.green, edgeColor.blue, edgeVeilAlpha)
    shader.setFloatUniform("uSaturation", saturation)
    val runtimeEffect = RenderEffect.createRuntimeShaderEffect(shader, "uBackdrop")
    RenderEffect.createChainEffect(runtimeEffect, blur)
}.getOrNull()

/**
 * A retained viewport, not a bitmap snapshot. Its display list references the live content layer;
 * Android replays the current source (including nested scrolling layers). Re-record only when
 * geometry/position changes. The Android blur stays attached while press, tilt and opacity change.
 */
private class BackdropViewport {
    var relativeOrigin = Offset.Unspecified
}

private fun DrawScope.drawBackdropViewport(
    viewport: BackdropViewport,
    sample: GraphicsLayer,
    source: LiquidGlassBackdropState,
    origin: Offset,
    sampleSize: IntSize,
    base: Color,
    gutter: Int = 0,
) {
    val relative = origin - source.rootOriginInRoot
    val sx = size.width / sampleSize.width
    val sy = size.height / sampleSize.height
    if (relative != viewport.relativeOrigin) {
        sample.record(size = IntSize(sampleSize.width + gutter * 2, sampleSize.height + gutter * 2)) {
            drawRect(base)
            translate(gutter.toFloat(), gutter.toFloat()) {
                scale(1f / sx, 1f / sy, Offset.Zero) {
                    translate(-relative.x, -relative.y) { drawLayer(source.contentLayer) }
                }
            }
        }
        viewport.relativeOrigin = relative
    }
    scale(sx, sy, Offset.Zero) {
        translate(-gutter.toFloat(), -gutter.toFloat()) { drawLayer(sample) }
    }
}

// Both shadow() and clip() introduce graphics layers. An elevated shadow already owns a
// shaped layer; use its clip instead of wrapping all backdrop/child drawing in a second one.
private fun Modifier.clippedGlassShadow(elevation: Dp, shape: Shape, color: Color): Modifier =
    if (elevation > 0.dp) {
        shadow(elevation, shape = shape, clip = true, ambientColor = color, spotColor = color)
    } else {
        clip(shape)
    }

/**
 * Applies Apple HIG-compliant Liquid Glass material to navigation chrome, floating bars, pills,
 * sheets, and dialogs. Automatically enforces:
 * - Reduce Transparency -> opaque high-contrast surface
 * - No glass-on-glass -> restrained tonal fill when nested inside another glass container
 * - API 33+ live backdrop blur + saturation vibrancy + AGSL convex meniscus refraction + adaptive luminosity
 * - API 31-32 live backdrop RenderEffect blur + saturation boost + specular rim
 * - API 26-30 / Power Save / no backdrop source -> crisp multi-layer analytical glass
 */
fun Modifier.liquidGlassSurface(
    shape: Shape = LiquidGlassShapes.Capsule,
    variant: LiquidGlassPolicy.GlassVariant = LiquidGlassPolicy.GlassVariant.Regular,
    opticalRole: LiquidGlassPolicy.OpticalSurfaceRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
    tintColor: Color? = null,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    cornerRadiusHint: Dp = 28.dp,
    pressHighlight: () -> Float = { 0f },
): Modifier = composed {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val insideGlass = LocalInsideLiquidGlass.current
    val backdrop = LocalLiquidGlassBackdrop.current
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
                .clippedGlassShadow(elevation * 0.6f, shape, palette.ambientShadow)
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
            val preset = remember(opticalRole, palette.isDark) {
                LiquidGlassPolicy.resolveOpticalPreset(role = opticalRole, isDark = palette.isDark)
            }
            val blurTier = LiquidGlassPolicy.resolveOpticalBlurTier(
                sdkInt = Build.VERSION.SDK_INT,
                reduceTransparency = a11y.reduceTransparency,
                powerSaveMode = a11y.powerSaveMode,
                isInsideGlassContainer = insideGlass,
                hasBackdropSource = backdrop != null,
            )

            // Slightly more translucent veil when live backdrop blur is active so colors glow through
            val hasLiveBackdrop = blurTier == LiquidGlassPolicy.OpticalBlurTier.AgslRefractionBackdrop ||
                blurTier == LiquidGlassPolicy.OpticalBlurTier.RenderEffectBackdrop
            val topFill = when (mode.variant) {
                LiquidGlassPolicy.GlassVariant.Regular -> if (hasLiveBackdrop) {
                    palette.regularTopFill.copy(alpha = preset.backdropTintAlpha)
                } else {
                    palette.regularTopFill
                }

                LiquidGlassPolicy.GlassVariant.Clear -> if (hasLiveBackdrop) {
                    palette.clearTopFill.copy(alpha = (preset.backdropTintAlpha - 0.14f).coerceAtLeast(0.32f))
                } else {
                    palette.clearTopFill
                }

                LiquidGlassPolicy.GlassVariant.Tinted -> {
                    val accent = tintColor ?: colorScheme.primary
                    accent.copy(alpha = if (hasLiveBackdrop) 0.78f else if (palette.isDark) 0.84f else 0.88f)
                }
            }
            val bottomFill = when (mode.variant) {
                LiquidGlassPolicy.GlassVariant.Regular -> if (hasLiveBackdrop) {
                    palette.regularBottomFill.copy(alpha = (preset.backdropTintAlpha - 0.08f).coerceAtLeast(0.38f))
                } else {
                    palette.regularBottomFill
                }

                LiquidGlassPolicy.GlassVariant.Clear -> if (hasLiveBackdrop) {
                    palette.clearBottomFill.copy(alpha = (preset.backdropTintAlpha - 0.20f).coerceAtLeast(0.28f))
                } else {
                    palette.clearBottomFill
                }

                LiquidGlassPolicy.GlassVariant.Tinted -> {
                    val accent = tintColor ?: colorScheme.primary
                    accent.copy(alpha = if (hasLiveBackdrop) 0.66f else if (palette.isDark) 0.72f else 0.78f)
                }
            }

            val specularRim = remember(palette, mode.variant, tintColor) {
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

            val analyticalShader = if (AndroidTarget.TIRAMISU && !hasLiveBackdrop && !a11y.powerSaveMode) {
                remember { createOpticalGlassShader() }
            } else {
                null
            }
            val refractionShader = if (AndroidTarget.TIRAMISU && blurTier == LiquidGlassPolicy.OpticalBlurTier.AgslRefractionBackdrop) {
                remember { createBackdropRefractionShader() }
            } else {
                null
            }
            val sampleLayer = if (hasLiveBackdrop) rememberGraphicsLayer() else null
            var myOriginInRoot by remember { mutableStateOf(Offset.Zero) }

            val positionMod = if (hasLiveBackdrop) {
                Modifier.onGloballyPositioned { coords ->
                    myOriginInRoot = coords.positionInRoot()
                }
            } else {
                Modifier
            }

            this
                .then(positionMod)
                .clippedGlassShadow(elevation, shape, palette.ambientShadow)
                .drawWithCache {
                    val radiusPx = if (shape == CircleShape) {
                        minOf(size.width, size.height) * 0.5f
                    } else {
                        cornerRadiusHint.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
                    }
                    val blurPx = preset.blurRadiusDp.dp.toPx()
                    val refractionPx = preset.refractionBandDp.dp.toPx()

                    val fallbackBodyBrush = Brush.verticalGradient(
                        colors = listOf(topFill, bottomFill),
                    )
                    val topBevelBrush = Brush.verticalGradient(
                        colors = listOf(
                            palette.innerTopGlow.copy(
                                alpha = palette.innerTopGlow.alpha
                            ),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = (size.height * 0.45f).coerceAtLeast(1f),
                    )

                    val sampleScale = preset.downsampleScale
                    val sampleSize = IntSize(
                        (size.width * sampleScale).toInt().coerceAtLeast(2),
                        (size.height * sampleScale).toInt().coerceAtLeast(2),
                    )
                    // Pull neighboring source pixels into the blur kernel instead of mirroring the
                    // pill's own edge. Six dp is a bounded gutter, not a full-screen capture.
                    val gutter = (6.dp.toPx() * sampleScale).toInt().coerceAtLeast(1)
                    val refractedEffect = if (AndroidTarget.TIRAMISU && refractionShader != null) {
                        buildAgslRefractionRenderEffect(
                            shader = refractionShader,
                            blurPx = blurPx * sampleScale,
                            sampleW = sampleSize.width.toFloat(),
                            sampleH = sampleSize.height.toFloat(),
                            radiusPx = radiusPx * sampleScale,
                            gutter = gutter,
                            sampleScale = sampleScale,
                            saturation = preset.saturationBoost,
                            refractionPx = refractionPx * sampleScale,
                            dispersionPx = preset.dispersionPx * sampleScale,
                            topFill = topFill,
                            bottomFill = bottomFill,
                            isDark = palette.isDark,
                        )
                    } else null
                    val liveEffect = refractedEffect ?: if (AndroidTarget.S && hasLiveBackdrop) {
                        buildRenderEffectBackdrop(blurPx * sampleScale, preset.saturationBoost)
                    } else null
                    if (sampleLayer != null && liveEffect != null) {
                        sampleLayer.renderEffect = liveEffect.asComposeRenderEffect()
                    }
                    val viewport = BackdropViewport()
                    val analyticalBrush = if (AndroidTarget.TIRAMISU && analyticalShader != null) {
                        // Geometry, appearance and palette are uniform for this cache's lifetime.
                        analyticalShader.setFloatUniform("uSize", size.width, size.height)
                        analyticalShader.setFloatUniform("uRadius", radiusPx)
                        analyticalShader.setFloatUniform(
                            "uTopColor",
                            topFill.red,
                            topFill.green,
                            topFill.blue,
                            topFill.alpha,
                        )
                        analyticalShader.setFloatUniform(
                            "uBottomColor",
                            bottomFill.red,
                            bottomFill.green,
                            bottomFill.blue,
                            bottomFill.alpha,
                        )
                        analyticalShader.setFloatUniform("uIsDark", if (palette.isDark) 1f else 0f)
                        ShaderBrush(analyticalShader)
                    } else null
                    var lastShaderPress = Float.NaN
                    var lastShaderTilt = Offset.Unspecified
                    val pressLight = Brush.radialGradient(
                        listOf(Color.White, Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = maxOf(size.width, size.height, 1f) * 0.62f,
                    )
                    val leadingLight = Brush.linearGradient(
                        listOf(Color.White, Color.Transparent), Offset.Zero,
                        Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                    )
                    val trailingLight = Brush.linearGradient(
                        listOf(Color.Transparent, Color.White), Offset.Zero,
                        Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
                    )

                    onDrawBehind {
                        val tilt = backdrop?.tiltOffset ?: Offset.Zero
                        val press = pressHighlight().coerceIn(0f, 1f)
                        if (liveEffect != null && sampleLayer != null && backdrop != null &&
                            backdrop.isCaptured && size.width > 2f && size.height > 2f
                        ) {
                            drawBackdropViewport(viewport, sampleLayer, backdrop, myOriginInRoot,
                                sampleSize, palette.scrollEdgeColor, gutter)
                            if (refractedEffect == null) {
                                drawRect(brush = fallbackBodyBrush)
                                drawRect(brush = topBevelBrush)
                            }
                            // Glancing light follows the device and finger without rebuilding blur.
                            val incident = tilt.x * 0.65f + tilt.y * 0.35f
                            if (incident > 0f) drawRect(leadingLight, alpha = incident * 0.09f)
                            if (incident < 0f) drawRect(trailingLight, alpha = -incident * 0.09f)
                            if (press > 0f) drawRect(pressLight, alpha = press * 0.18f)
                            return@onDrawBehind
                        }

                        // Analytical AGSL / layered gradient fallback (API 26-30, Power Save, or standalone)
                        if (AndroidTarget.TIRAMISU && analyticalShader != null && analyticalBrush != null && size.width > 1f && size.height > 1f) {
                            if (press != lastShaderPress) {
                                analyticalShader.setFloatUniform("uPressBoost", press)
                                lastShaderPress = press
                            }
                            if (tilt != lastShaderTilt) {
                                analyticalShader.setFloatUniform("uTilt", tilt.x, tilt.y)
                                lastShaderTilt = tilt
                            }
                            drawRect(brush = analyticalBrush)
                        } else {
                            drawRect(brush = fallbackBodyBrush)
                            drawRect(brush = topBevelBrush)
                            if (press > 0f) drawRect(pressLight, alpha = press * 0.18f)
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
    opticalRole: LiquidGlassPolicy.OpticalSurfaceRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
    tintColor: Color? = null,
    elevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    cornerRadiusHint: Dp = 28.dp,
    pressHighlight: () -> Float = { 0f },
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.liquidGlassSurface(
            shape = shape,
            variant = variant,
            opticalRole = opticalRole,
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
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "glass_pill_scale",
    )
    val pressGlow by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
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
        opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
        tintColor = tintColor,
        elevation = 6.dp,
        pressHighlight = { pressGlow },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            content()
        }
    }
}

/**
 * Apple iOS 26 Progressive Blur Scroll-Edge Effect:
 * - API 33+ with live backdrop: hardware blur + AGSL Hermite progressive mask (0dp -> 18dp) with
 *   subtle vibrancy and zero hard seam.
 * - API 31-32 with live backdrop: blurred edge strip blended under a soft feather veil.
 * - API < 31 / Reduce Transparency / Power Save: clean 3-stop canvas feather gradient.
 */
@Composable
fun LiquidGlassScrollEdge(
    fromTop: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    intensity: Float = 1f,
    liveIntensity: (() -> Float)? = null,
) {
    val palette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val backdrop = LocalLiquidGlassBackdrop.current
    val edge = palette.scrollEdgeColor
    val effectiveIntensity = intensity.coerceIn(0f, 1f)
    if (effectiveIntensity <= 0.01f) return

    val blurTier = LiquidGlassPolicy.resolveOpticalBlurTier(
        sdkInt = Build.VERSION.SDK_INT,
        reduceTransparency = a11y.reduceTransparency,
        powerSaveMode = a11y.powerSaveMode,
        isInsideGlassContainer = false,
        hasBackdropSource = backdrop != null,
    )
    val preset = remember(palette.isDark) {
        LiquidGlassPolicy.resolveOpticalPreset(
            role = LiquidGlassPolicy.OpticalSurfaceRole.ScrollEdge,
            isDark = palette.isDark,
        )
    }

    val topAlpha = if (a11y.reduceTransparency) 0.96f else 0.86f
    val midAlpha = if (a11y.reduceTransparency) 0.72f else 0.44f
    val fallbackColors = remember(fromTop, edge, topAlpha, midAlpha) {
        if (fromTop) {
            listOf(
                edge.copy(alpha = topAlpha),
                edge.copy(alpha = midAlpha),
                Color.Transparent,
            )
        } else {
            listOf(
                Color.Transparent,
                edge.copy(alpha = midAlpha),
                edge.copy(alpha = topAlpha),
            )
        }
    }

    val useProgressiveAgsl = AndroidTarget.TIRAMISU &&
        blurTier == LiquidGlassPolicy.OpticalBlurTier.AgslRefractionBackdrop &&
        backdrop != null
    val useApi31ProgressiveBlur = AndroidTarget.S &&
        blurTier == LiquidGlassPolicy.OpticalBlurTier.RenderEffectBackdrop &&
        backdrop != null
    val useLiveProgressiveBlur = useProgressiveAgsl || useApi31ProgressiveBlur

    val progressiveShader = if (useProgressiveAgsl) {
        remember { createProgressiveEdgeShader() }
    } else {
        null
    }
    val edgeLayer = if (useLiveProgressiveBlur) rememberGraphicsLayer() else null
    var edgeOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val dstInMaskColors = remember(fromTop) {
        if (fromTop) {
            listOf(
                Color.White,
                Color.White.copy(alpha = 0.55f),
                Color.Transparent,
            )
        } else {
            listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.55f),
                Color.White,
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer {
                // API 31/32 needs group isolation for DstIn: apply the final group opacity
                // on that same layer rather than wrapping it in a second alpha-only layer.
                compositingStrategy = if (useApi31ProgressiveBlur) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.ModulateAlpha
                }
                alpha = (liveIntensity?.invoke() ?: effectiveIntensity).coerceIn(0f, 1f)
            }
            .then(
                if (useLiveProgressiveBlur) {
                    Modifier.onGloballyPositioned { coords ->
                        edgeOriginInRoot = coords.positionInRoot()
                    }
                } else {
                    Modifier
                }
            )
            .drawWithCache {
                val fallbackBrush = Brush.verticalGradient(fallbackColors)
                val maskBrush = Brush.verticalGradient(dstInMaskColors)
                val blurPx = preset.blurRadiusDp.dp.toPx()
                val downsample = preset.downsampleScale
                val sampleSize = IntSize(
                    (size.width * downsample).toInt().coerceAtLeast(2),
                    (size.height * downsample).toInt().coerceAtLeast(2),
                )
                val effect = when {
                    AndroidTarget.TIRAMISU && useProgressiveAgsl && progressiveShader != null -> buildProgressiveEdgeRenderEffect(
                        shader = progressiveShader,
                        blurPx = blurPx * downsample,
                        sampleW = sampleSize.width.toFloat(),
                        sampleH = sampleSize.height.toFloat(),
                        fromTop = fromTop,
                        edgeColor = edge,
                        edgeVeilAlpha = preset.backdropTintAlpha,
                        saturation = preset.saturationBoost,
                    )
                    AndroidTarget.S && useApi31ProgressiveBlur -> buildRenderEffectBackdrop(blurPx * downsample, preset.saturationBoost)
                    else -> null
                }
                if (edgeLayer != null && effect != null) edgeLayer.renderEffect = effect.asComposeRenderEffect()
                val viewport = BackdropViewport()
                onDrawBehind {
                    if (effect != null && edgeLayer != null && backdrop != null &&
                        backdrop.isCaptured && size.width > 2f && size.height > 2f
                    ) {
                        drawBackdropViewport(viewport, edgeLayer, backdrop, edgeOriginInRoot, sampleSize, edge)
                        if (useApi31ProgressiveBlur) {
                            drawRect(brush = fallbackBrush, alpha = 0.55f)
                            drawRect(brush = maskBrush, blendMode = BlendMode.DstIn)
                        }
                        return@onDrawBehind
                    }
                    drawRect(brush = fallbackBrush)
                }
            },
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
