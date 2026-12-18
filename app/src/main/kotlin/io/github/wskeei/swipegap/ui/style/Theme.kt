package io.github.wskeei.swipegap.ui.style

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalIsTalkbackEnabled
import io.github.wskeei.swipegap.util.AndroidTarget

@Composable
fun AppTheme(
    invertedTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (LocalInspectionMode.current) {
        val previewDark = isSystemInDarkTheme().let { if (invertedTheme) !it else it }
        CompositionLocalProvider(
            LocalDarkTheme provides previewDark,
            LocalLiquidGlassPalette provides if (previewDark) DarkLiquidGlassPalette else LightLiquidGlassPalette,
            LocalLiquidGlassAccessibility provides LiquidGlassPolicy.AccessibilityState(),
            LocalInsideLiquidGlass provides false,
        ) {
            MaterialTheme(
                colorScheme = if (previewDark) LiquidGlassColors.DarkColorScheme else LiquidGlassColors.LightColorScheme,
                typography = LiquidGlassTypography,
                shapes = LiquidGlassShapes.MaterialShapes,
                content = content,
            )
        }
        return
    }
    val scope = rememberCoroutineScope()
    val enableDarkThemeFlow = remember {
        storeFlow.map { it.enableDarkTheme }.debounce(300).stateIn(
            scope, SharingStarted.Eagerly, storeFlow.value.enableDarkTheme
        )
    }
    val enableDynamicColorFlow = remember {
        storeFlow.map { it.enableDynamicColor }.debounce(300).stateIn(
            scope, SharingStarted.Eagerly, storeFlow.value.enableDynamicColor
        )
    }
    val reduceTransparencyFlow = remember {
        storeFlow.map { it.reduceTransparency }.stateIn(
            scope, SharingStarted.Eagerly, storeFlow.value.reduceTransparency
        )
    }
    val enableDarkTheme by enableDarkThemeFlow.collectAsState()
    val enableDynamicColor by enableDynamicColorFlow.collectAsState()
    val reduceTransparency by reduceTransparencyFlow.collectAsState()
    val systemInDarkTheme = isSystemInDarkTheme()
    val darkTheme = (enableDarkTheme ?: systemInDarkTheme).let {
        if (invertedTheme) !it else it
    }
    val baseScheme = if (darkTheme) {
        LiquidGlassColors.DarkColorScheme
    } else {
        LiquidGlassColors.LightColorScheme
    }
    val colorScheme = when {
        AndroidTarget.S && enableDynamicColor && darkTheme ->
            LiquidGlassColors.harmonizeDynamicColorScheme(baseScheme, dynamicDarkColorScheme(app))
        AndroidTarget.S && enableDynamicColor && !darkTheme ->
            LiquidGlassColors.harmonizeDynamicColorScheme(baseScheme, dynamicLightColorScheme(app))
        else -> baseScheme
    }
    val glassPalette = if (darkTheme) DarkLiquidGlassPalette else LightLiquidGlassPalette
    fun readAnimatorDurationScale(): Float = runCatching {
        Settings.Global.getFloat(
            app.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)

    var systemAnimatorScale by remember { mutableStateOf(readAnimatorDurationScale()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemAnimatorScale = readAnimatorDurationScale()
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        runCatching {
            app.contentResolver.registerContentObserver(uri, false, observer)
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemAnimatorScale = readAnimatorDurationScale()
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            runCatching { app.contentResolver.unregisterContentObserver(observer) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }
    val powerManager = remember {
        app.getSystemService(PowerManager::class.java)
    }
    var powerSaveMode by remember {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }
    DisposableEffect(powerManager) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                powerSaveMode = powerManager?.isPowerSaveMode == true
            }
        }
        val filter = IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        runCatching {
            ContextCompat.registerReceiver(
                app,
                receiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        onDispose {
            runCatching { app.unregisterReceiver(receiver) }
        }
    }
    val glassAccessibility = remember(reduceTransparency, systemAnimatorScale, powerSaveMode) {
        LiquidGlassPolicy.AccessibilityState(
            reduceTransparency = reduceTransparency,
            reduceMotion = LiquidGlassPolicy.resolveReduceMotion(
                userReduceMotion = false,
                systemAnimatorDurationScale = systemAnimatorScale,
            ),
            powerSaveMode = powerSaveMode,
        )
    }

    val activity = LocalActivity.current
    if (activity != null) {
        LaunchedEffect(darkTheme) {
            // https://github.com/gkd-kit/gkd/pull/421
            WindowInsetsControllerCompat(activity.window, activity.window.decorView).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
        val bg = colorScheme.background.toArgb()
        LaunchedEffect(darkTheme, bg) {
            activity.window.decorView.setBackgroundColor(bg)
        }
    }

    var isTalkbackEnabled by remember { mutableStateOf(app.a11yManager.isTouchExplorationEnabled) }
    DisposableEffect(null) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener {
            isTalkbackEnabled = it
        }
        app.a11yManager.addTouchExplorationStateChangeListener(listener)
        onDispose {
            app.a11yManager.removeTouchExplorationStateChangeListener(listener)
        }
    }
    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalIsTalkbackEnabled provides isTalkbackEnabled,
        LocalLiquidGlassPalette provides glassPalette,
        LocalLiquidGlassAccessibility provides glassAccessibility,
        LocalInsideLiquidGlass provides false,
    ) {
        MaterialTheme(
            colorScheme = colorScheme.animation(reduceMotion = glassAccessibility.reduceMotion),
            typography = LiquidGlassTypography,
            shapes = LiquidGlassShapes.MaterialShapes,
            content = content,
        )
    }
}

@Composable
private fun Color.animation(reduceMotion: Boolean): Color {
    if (reduceMotion) return this
    return animateColorAsState(
        targetValue = this,
        animationSpec = tween(durationMillis = 420),
        label = "animation"
    ).value
}

@Composable
private fun ColorScheme.animation(reduceMotion: Boolean): ColorScheme {
    if (reduceMotion) return this
    return copy(
        primary = primary.animation(reduceMotion),
        onPrimary = onPrimary.animation(reduceMotion),
        primaryContainer = primaryContainer.animation(reduceMotion),
        onPrimaryContainer = onPrimaryContainer.animation(reduceMotion),
        inversePrimary = inversePrimary.animation(reduceMotion),
        secondary = secondary.animation(reduceMotion),
        onSecondary = onSecondary.animation(reduceMotion),
        secondaryContainer = secondaryContainer.animation(reduceMotion),
        onSecondaryContainer = onSecondaryContainer.animation(reduceMotion),
        tertiary = tertiary.animation(reduceMotion),
        onTertiary = onTertiary.animation(reduceMotion),
        tertiaryContainer = tertiaryContainer.animation(reduceMotion),
        onTertiaryContainer = onTertiaryContainer.animation(reduceMotion),
        background = background.animation(reduceMotion),
        onBackground = onBackground.animation(reduceMotion),
        surface = surface.animation(reduceMotion),
        onSurface = onSurface.animation(reduceMotion),
        surfaceVariant = surfaceVariant.animation(reduceMotion),
        onSurfaceVariant = onSurfaceVariant.animation(reduceMotion),
        surfaceTint = surfaceTint.animation(reduceMotion),
        inverseSurface = inverseSurface.animation(reduceMotion),
        inverseOnSurface = inverseOnSurface.animation(reduceMotion),
        error = error.animation(reduceMotion),
        onError = onError.animation(reduceMotion),
        errorContainer = errorContainer.animation(reduceMotion),
        onErrorContainer = onErrorContainer.animation(reduceMotion),
        outline = outline.animation(reduceMotion),
        outlineVariant = outlineVariant.animation(reduceMotion),
        scrim = scrim.animation(reduceMotion),
        surfaceBright = surfaceBright.animation(reduceMotion),
        surfaceDim = surfaceDim.animation(reduceMotion),
        surfaceContainer = surfaceContainer.animation(reduceMotion),
        surfaceContainerHigh = surfaceContainerHigh.animation(reduceMotion),
        surfaceContainerHighest = surfaceContainerHighest.animation(reduceMotion),
        surfaceContainerLow = surfaceContainerLow.animation(reduceMotion),
        surfaceContainerLowest = surfaceContainerLowest.animation(reduceMotion),
    )
}
