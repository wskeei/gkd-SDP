package io.github.wskeei.swipegap.a11y

/** Mixed batches fall back to root. For a single event kind, keep the last two for node checks. */
internal inline fun <reified T : Any> List<T>.querySourceCandidates(
    sameAs: (T, T) -> Boolean,
): Array<T>? {
    if (isEmpty()) return null
    val first = first()
    if (size == 1) return arrayOf(first)

    // sameAs is equality of type, app ID and class name; comparing against one event suffices.
    for (index in 1 until size) {
        if (!sameAs(first, this[index])) return null
    }
    return arrayOf(this[size - 2], last())
}
