package io.github.wskeei.swipegap.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.launcherAppId
import io.github.wskeei.swipegap.data.ExcludeData
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.blockMatchAppListFlow
import io.github.wskeei.swipegap.ui.component.AnimatedBooleanContent
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassDropdownMenu
import io.github.wskeei.swipegap.ui.component.AnimatedIconButton
import io.github.wskeei.swipegap.ui.component.AnimationFloatingActionButton
import io.github.wskeei.swipegap.ui.component.AppBarTextField
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppNameText
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.InnerDisableSwitch
import io.github.wskeei.swipegap.ui.component.MenuGroupCard
import io.github.wskeei.swipegap.ui.component.MenuItemCheckbox
import io.github.wskeei.swipegap.ui.component.MenuItemRadioButton
import io.github.wskeei.swipegap.ui.component.MultiTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.TowLineText
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.isFullVisible
import io.github.wskeei.swipegap.ui.component.useListScrollState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.icon.BackCloseIcon
import io.github.wskeei.swipegap.ui.icon.ResetSettings
import io.github.wskeei.swipegap.ui.share.ListPlaceholder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.AppGroupOption
import io.github.wskeei.swipegap.util.AppSortOption
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.systemAppsFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Serializable
data class SubsGlobalGroupExcludeRoute(
    val subsItemId: Long,
    val groupKey: Int,
) : NavKey

@Composable
fun SubsGlobalGroupExcludePage(route: SubsGlobalGroupExcludeRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsItemId = route.subsItemId
    val groupKey = route.groupKey

    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val vm = viewModel { SubsGlobalGroupExcludeVm(route) }
    val subs = vm.subsFlow.collectAsState().value
    val group = vm.groupFlow.collectAsState().value ?: return
    val excludeData = vm.excludeDataFlow.collectAsState().value
    val showAppInfos = vm.showAppInfosFlow.collectAsState().value

    var searchStr by vm.searchStrFlow.asMutableState()
    var editable by vm.editableFlow.asMutableState()

    var showSearchBar by rememberSaveable {
        mutableStateOf(false)
    }
    LaunchedEffect(key1 = showSearchBar, block = {
        if (!showSearchBar) {
            searchStr = ""
        }
    })
    val (scrollBehavior, listState) = useListScrollState(
        vm.resetKey,
        canScroll = { !editable }
    )

    BackHandler(editable, onBack = throttle(vm.viewModelScope.launchAsFn {
        context.justHideSoftInput()
        if (vm.changedValue != null) {
            mainVm.dialogFlow.waitResult(
                title = pageResources.getString(R.string.i18n_pages_notice),
                text = pageResources.getString(R.string.i18n_pages_discard_your_unsaved_changes),
            )
        }
        editable = false
    }))

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                canScroll = !editable,
                navigationIcon = {
                    IconButton(onClick = throttle(vm.viewModelScope.launchAsFn {
                        if (vm.editableFlow.value) {
                            editable = false
                            context.justHideSoftInput()
                        } else {
                            context.hideSoftInput()
                            mainVm.popPage()
                        }
                    })) {
                        BackCloseIcon(backOrClose = !editable)
                    }
                },
                title = {
                    if (showSearchBar) {
                        BackHandler {
                            if (!context.justHideSoftInput()) {
                                showSearchBar = false
                            }
                        }
                        AppBarTextField(
                            value = searchStr,
                            onValueChange = { newValue ->
                                searchStr = newValue.trim()
                            },
                            hint = pageResources.getString(R.string.i18n_pages_search_by_app_name_or_id),
                            modifier = Modifier.autoFocus(),
                        )
                    } else {
                        TowLineText(
                            title = group.name,
                            subtitle = pageResources.getString(R.string.i18n_pages_edit_exclusions),
                            modifier = Modifier.noRippleClickable { vm.resetKey.intValue++ }
                        )
                    }
                },
                actions = {
                    AnimatedBooleanContent(
                        targetState = editable,
                        contentAlignment = Alignment.TopEnd,
                        contentTrue = {
                            PerfIconButton(
                                imageVector = PerfIcon.Save,
                                onClick = throttle(vm.viewModelScope.launchAsFn {
                                    val newExclude = vm.changedValue
                                    if (newExclude != null) {
                                        val subsConfig = (vm.subsConfigFlow.value ?: SubsConfig(
                                            type = SubsConfig.GlobalGroupType,
                                            subsId = subsItemId,
                                            groupKey = groupKey,
                                        )).copy(
                                            exclude = newExclude.stringify()
                                        )
                                        DbSet.subsConfigDao.insert(subsConfig)
                                        toast(pageResources.getString(R.string.i18n_pages_updated))
                                    } else {
                                        toast(pageResources.getString(R.string.i18n_pages_no_changes))
                                    }
                                    context.justHideSoftInput()
                                    editable = false
                                }),
                            )
                        },
                        contentFalse = {
                            Row {
                                AnimatedIconButton(
                                    onClick = {
                                        if (showSearchBar) {
                                            if (searchStr.isEmpty()) {
                                                showSearchBar = false
                                            } else {
                                                searchStr = ""
                                            }
                                        } else {
                                            showSearchBar = true
                                        }
                                    },
                                    id = R.drawable.ic_anim_search_close,
                                    atEnd = showSearchBar,
                                )
                                var expanded by remember { mutableStateOf(false) }
                                PerfIconButton(
                                    imageVector = PerfIcon.Sort,
                                    onClick = {
                                        expanded = true
                                    },
                                )
                                Box(
                                    modifier = Modifier
                                        .wrapContentSize(Alignment.TopStart)
                                ) {
                                    LiquidGlassDropdownMenu(
                                        expanded = expanded,
                                        onDismissRequest = { expanded = false }
                                    ) {
                                        MenuGroupCard(inTop = true, title = pageResources.getString(R.string.i18n_pages_sort)) {
                                            var sortType by vm.sortTypeFlow.asMutableState()
                                            AppSortOption.objects.forEach { option ->
                                                MenuItemRadioButton(
                                                    text = option.label,
                                                    selected = sortType == option,
                                                    onClick = { sortType = option }
                                                )
                                            }
                                        }
                                        MenuGroupCard(title = pageResources.getString(R.string.i18n_pages_grouping)) {
                                            var appGroupType by vm.appGroupTypeFlow.asMutableState()
                                            AppGroupOption.normalObjects.forEach { option ->
                                                val newValue = option.invert(appGroupType)
                                                MenuItemCheckbox(
                                                    enabled = newValue != 0,
                                                    text = option.label,
                                                    checked = option.include(appGroupType),
                                                    onClick = { appGroupType = newValue },
                                                )
                                            }
                                        }
                                        MenuGroupCard(title = pageResources.getString(R.string.i18n_pages_filter)) {
                                            MenuItemCheckbox(
                                                text = pageResources.getString(R.string.i18n_pages_built_in_exclusions),
                                                stateFlow = vm.showInnerDisabledAppFlow,
                                            )
                                            MenuItemCheckbox(
                                                text = pageResources.getString(R.string.i18n_pages_allowlist),
                                                stateFlow = vm.showBlockAppFlow,
                                            )
                                        }
                                    }
                                }
                            }
                        },
                    )
                })
        },
        floatingActionButton = {
            AnimationFloatingActionButton(
                visible = !editable && scrollBehavior.isFullVisible,
                onClick = {
                    editable = !editable
                },
                imageVector = PerfIcon.Edit,
                contentDescription = pageResources.getString(R.string.i18n_pages_edit_exclusion_list)
            )
        }
    ) { contentPadding ->
        if (editable) {
            MultiTextField(
                modifier = Modifier.scaffoldPadding(contentPadding),
                textFlow = vm.excludeTextFlow,
                immediateFocus = true,
                placeholderText = tipText,
            )
        } else {
            LazyColumn(
                modifier = Modifier.scaffoldPadding(contentPadding),
                state = listState,
            ) {
                items(showAppInfos, { it.id }) { appInfo ->

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .itemPadding(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppIcon(appId = appInfo.id)
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            AppNameText(appInfo = appInfo)
                            Text(
                                text = appInfo.id,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val blockMatch =
                            blockMatchAppListFlow.collectAsState().value.contains(appInfo.id)
                        if (blockMatch) {
                            PerfIcon(
                                modifier = Modifier
                                    .padding(2.dp)
                                    .size(20.dp),
                                imageVector = PerfIcon.Block,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        val checked = getGlobalGroupChecked(
                            subs,
                            excludeData,
                            group,
                            appInfo.id
                        )
                        if (checked != null) {
                            PerfSwitch(
                                key = appInfo.id,
                                checked = checked,
                                onCheckedChange = vm.viewModelScope.launchAsFn { newChecked ->
                                    val subsConfig = (vm.subsConfigFlow.value ?: SubsConfig(
                                        type = SubsConfig.GlobalGroupType,
                                        subsId = subsItemId,
                                        groupKey = groupKey,
                                    )).copy(
                                        exclude = excludeData.copy(
                                            appIds = excludeData.appIds.toMutableMap()
                                                .apply {
                                                    set(appInfo.id, !newChecked)
                                                })
                                            .stringify()
                                    )
                                    DbSet.subsConfigDao.insert(subsConfig)
                                },
                                thumbContent = if (excludeData.appIds.contains(appInfo.id)) ({
                                    PerfIcon(
                                        imageVector = ResetSettings,
                                        modifier = Modifier.size(8.dp)
                                    )
                                }) else null,
                            )
                        } else {
                            InnerDisableSwitch()
                        }
                    }
                }
                item(ListPlaceholder.KEY, ListPlaceholder.TYPE) {
                    Spacer(modifier = Modifier.height(EmptyHeight))
                    if (showAppInfos.isEmpty() && searchStr.isNotEmpty()) {
                        EmptyText(text = if (vm.appFilter.showAllAppFlow.collectAsState().value) pageResources.getString(R.string.i18n_pages_no_results) else pageResources.getString(R.string.i18n_pages_no_matches_try_different_filters))
                        Spacer(modifier = Modifier.height(EmptyHeight / 2))
                    }
                }
            }
        }
    }
}

// null - 内置禁用
// true - 启用
// false - 禁用
fun getGlobalGroupChecked(
    subscription: RawSubscription,
    excludeData: ExcludeData,
    group: RawSubscription.RawGlobalGroup,
    appId: String,
): Boolean? {
    if (subscription.getGlobalGroupInnerDisabled(group, appId)) {
        return null
    }
    excludeData.appIds[appId]?.let { return !it }
    if (group.appIdEnable[appId] == true) return true
    if (appId == launcherAppId) {
        return group.matchLauncher ?: false
    }
    if (systemAppsFlow.value.contains(appId)) {
        return group.matchSystemApp ?: false
    }
    return group.matchAnyApp ?: true
}

private val tipText: String get() = pagesText(R.string.i18n_pages_separate_entries_with_a_new_line).trimIndent()