package io.github.wskeei.swipegap.ui.share

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.wskeei.swipegap.MainViewModel

val LocalMainViewModel = staticCompositionLocalOf<MainViewModel> {
    error("not found MainViewModel")
}

val LocalDarkTheme = staticCompositionLocalOf { false }

val LocalIsTalkbackEnabled = staticCompositionLocalOf {
    false
}
