package io.github.wskeei.swipegap.ui

import androidx.annotation.StringRes
import io.github.wskeei.swipegap.app

/** Resolve at use time for non-Compose dialog callbacks and view models. */
internal fun pagesText(@StringRes id: Int, vararg args: Any?): String =
    if (args.isEmpty()) app.getString(id) else app.getString(id, *args)
