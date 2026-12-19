package io.github.wskeei.swipegap.util

import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale
import java.util.ServiceLoader

// No Activity or Configuration is retained. Framework resources follow runtime locale changes.
@Volatile private var currentResources: (() -> Resources)? = null

internal fun installCoreTextResolver(resources: () -> Resources) {
    currentResources = resources
}

internal fun coreTextLocale(): Locale =
    currentResources?.invoke()?.configuration?.locales?.get(0) ?: Locale.SIMPLIFIED_CHINESE

/** The source template is used only in host-side policy tests, which run without an Application. */
fun coreText(@StringRes id: Int, testFallback: String, vararg args: Any?): String {
    val res = currentResources?.invoke()
    if (res != null) return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
    return if (args.isEmpty()) testFallback else String.format(Locale.ROOT, testFallback, *args)
}

/** Production always uses Android Resources. Only plain JVM tests provide the SPI below. */
internal fun localizedCoreText(@StringRes id: Int, vararg args: Any?): String {
    val res = currentResources?.invoke()
    if (res != null) return if (args.isEmpty()) res.getString(id) else res.getString(id, *args)
    val pattern = hostStrings.string(id)
    return if (args.isEmpty()) pattern else String.format(Locale.ROOT, pattern, *args)
}

internal interface HostCoreStrings {
    fun string(id: Int): String
}

private val hostStrings: HostCoreStrings by lazy {
    ServiceLoader.load(HostCoreStrings::class.java, HostCoreStrings::class.java.classLoader)
        .firstOrNull() ?: error("SwipeGap Application has not been initialized")
}
