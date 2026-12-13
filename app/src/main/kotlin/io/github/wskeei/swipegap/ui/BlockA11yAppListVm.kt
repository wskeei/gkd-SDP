package io.github.wskeei.swipegap.ui

import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import io.github.wskeei.swipegap.store.blockA11yAppListFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.asMutableStateFlow
import io.github.wskeei.swipegap.ui.share.useAppFilter
import io.github.wskeei.swipegap.util.AppListString
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.findOption

class BlockA11yAppListVm : BaseViewModel() {
    val sortTypeFlow = storeFlow.asMutableStateFlow(
        getter = { AppSortOption.objects.findOption(it.a11yAppSort) },
        setter = {
            storeFlow.value.copy(a11yAppSort = it.value)
        }
    )
    val appGroupTypeFlow = storeFlow.asMutableStateFlow(
        getter = { it.a11yAppGroupType },
        setter = {
            storeFlow.value.copy(a11yAppGroupType = it)
        }
    )
    val appFilter = useAppFilter(
        appGroupTypeFlow = appGroupTypeFlow,
        sortTypeFlow = sortTypeFlow,
    )
    val searchStrFlow = appFilter.searchStrFlow

    val showSearchBarFlow = MutableStateFlow(false)
    val appInfosFlow = appFilter.appListFlow

    val resetKey = mutableIntStateOf(0)
    val editableFlow = MutableStateFlow(false)

    val textFlow = MutableStateFlow("")
    val textChanged get() = blockA11yAppListFlow.value != AppListString.decode(textFlow.value)

    val indicatorSizeFlow = textFlow.debounce(500).map {
        AppListString.decode(it).size
    }.stateInit(0)

    init {
        showSearchBarFlow.launchCollect {
            if (!it) {
                searchStrFlow.value = ""
            }
        }
        editableFlow.launchOnChange {
            if (it) {
                showSearchBarFlow.value = false
                textFlow.value = AppListString.encode(blockA11yAppListFlow.value, append = true)
            }
        }
        appInfosFlow.launchOnChange {
            resetKey.intValue++
        }
    }
}