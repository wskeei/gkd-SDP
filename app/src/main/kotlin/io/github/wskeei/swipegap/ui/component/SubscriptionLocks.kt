package io.github.wskeei.swipegap.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import io.github.wskeei.swipegap.util.FocusLockUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** Observe active ancestors/descendants and wake only when a lock actually expires. */
@Composable
internal fun rememberProtectedSubscriptions(): State<Set<Long>> = produceState(emptySet()) {
    FocusLockUtils.allConstraintsFlow.collectLatest { constraints ->
        while (true) {
            val now = System.currentTimeMillis()
            val active = constraints.filter { it.lockEndTime > now }
            value = active.mapTo(mutableSetOf()) { it.subsId }
            val next = active.minOfOrNull { it.lockEndTime } ?: break
            delay((next - now).coerceAtLeast(1))
        }
    }
}
