package io.github.wskeei.swipegap.ui

import kotlinx.coroutines.flow.MutableStateFlow
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.component.ShowGroupState
import io.github.wskeei.swipegap.ui.share.BaseViewModel

class SubsGlobalGroupListVm(val route: SubsGlobalGroupListRoute) : BaseViewModel() {
    val subsRawFlow = mapSafeSubs(route.subsItemId)

    val subsConfigsFlow = DbSet.subsConfigDao.queryGlobalGroupTypeConfig(route.subsItemId)
        .stateInit(emptyList())

    val isSelectedModeFlow = MutableStateFlow(false)
    val selectedDataSetFlow = MutableStateFlow(emptySet<ShowGroupState>())
    val focusGroupFlow = route.focusGroupKey?.let {
        MutableStateFlow<Triple<Long, String?, Int>?>(
            Triple(
                route.subsItemId,
                null,
                route.focusGroupKey
            )
        )
    }
}