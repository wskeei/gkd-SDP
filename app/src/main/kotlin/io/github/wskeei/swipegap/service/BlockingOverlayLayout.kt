package io.github.wskeei.swipegap.service

import android.os.Build
import android.view.WindowManager

// The opaque surface fills the window. Only its interactive content consumes insets.
internal fun WindowManager.LayoutParams.coverDisplayEdges() {
    if (Build.VERSION.SDK_INT >= 30) {
        setFitInsetsTypes(0)
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
    } else if (Build.VERSION.SDK_INT >= 28) {
        layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
}
