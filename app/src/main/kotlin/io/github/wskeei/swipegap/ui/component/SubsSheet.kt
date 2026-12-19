package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.ui.ActionLogRoute
import io.github.wskeei.swipegap.ui.SubsAppListRoute
import io.github.wskeei.swipegap.ui.SubsCategoryRoute
import io.github.wskeei.swipegap.ui.SubsGlobalGroupListRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.FocusLockUtils
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.checkSubsUpdate
import io.github.wskeei.swipegap.util.deleteSubscription
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubsMutex

@Composable
fun SubsSheet(
    vm: ViewModel,
    sheetSubsIdFlow: MutableStateFlow<Long?>
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsItems by subsItemsFlow.collectAsState()
    val (subsId, setSubsId) = remember { mutableStateOf(sheetSubsIdFlow.value) }
    val subsItem = subsItems.find { it.id == subsId }
    if (subsItem == null) {
        LaunchedEffect(null) {
            sheetSubsIdFlow.collect {
                setSubsId(it)
            }
        }
    } else {
        val mainVm = LocalMainViewModel.current
        val subsIdToRaw by subsMapFlow.collectAsState()
        var swipeEnabled by remember { mutableStateOf(false) }
        val sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { swipeEnabled }
        )
        LaunchedEffect(null) {
            sheetSubsIdFlow.collect {
                if (it == null && sheetState.isVisible) {
                    launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        if (!sheetState.isVisible) {
                            setSubsId(null)
                        }
                    }
                } else {
                    setSubsId(it)
                }
            }
        }
        val scrollState = rememberScrollState()
        remember {
            derivedStateOf {
                scrollState.value == 0
            }
        }.let { a ->
            LaunchedEffect(a.value) {
                swipeEnabled = a.value
            }
        }
        LiquidGlassModalBottomSheet(
            onDismissRequest = {
                sheetSubsIdFlow.value = null
            },
            sheetState = sheetState,
        ) {
            val subscription = subsIdToRaw[subsItem.id]
            val showName = subscription?.displayName ?: pageResources.getString(R.string.i18n_pages_id_value, subsItem.id.toString())
            val childModifier = remember {
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = itemHorizontalPadding, vertical = 8.dp)
            }
            Column(
                modifier = Modifier
                    .verticalScroll(
                        state = scrollState,
                        enabled = sheetState.currentValue == SheetValue.Expanded
                    )
                    .fillMaxWidth(),
            ) {
                Text(
                    text = showName,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = childModifier
                )
                if (subscription != null) {
                    Column(
                        modifier = childModifier.clearAndSetSemantics {
                            contentDescription =
                                pageResources.getString(R.string.i18n_pages_author_version_v_updated, subscription.author ?: pageResources.getString(R.string.i18n_pages_unknown), subscription.version.toString(), subsItem.mtimeStr)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_author_698bea),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "v${subscription.version}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer)
                                    .padding(horizontal = 2.dp),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            if (!subsItem.isLocal) {
                                Text(
                                    text = subscription.author ?: pageResources.getString(R.string.i18n_pages_unknown),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                                        if (subscription.author == null) {
                                            it.copy(alpha = 0.5f)
                                        } else {
                                            it
                                        }
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            } else {
                                Text(
                                    text = META.appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                            Text(
                                text = subsItem.mtimeStr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (subscription.globalGroups.isNotEmpty() || subsItem.isLocal) {
                        Row(
                            modifier = Modifier
                                .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_view_global_rules), onClick = throttle {
                                    setSubsId(null)
                                    sheetSubsIdFlow.value = null
                                    mainVm.navigatePage(SubsGlobalGroupListRoute(subsItem.id))
                                })
                                .then(childModifier),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_global_rules),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = if (subscription.globalGroups.isNotEmpty()) pageResources.getString(R.string.i18n_pages_global_rules_40d146, subscription.globalGroups.size.toString()) else pageResources.getString(R.string.i18n_pages_none),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                                        if (subscription.globalGroups.isEmpty()) {
                                            it.copy(alpha = 0.5f)
                                        } else {
                                            it
                                        }
                                    },
                                )
                            }
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                            )
                        }
                    }
                    if (subscription.appGroups.isNotEmpty() || subsItem.isLocal) {
                        Row(
                            modifier = Modifier
                                .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_view_app_rules), onClick = throttle {
                                    setSubsId(null)
                                    sheetSubsIdFlow.value = null
                                    mainVm.navigatePage(SubsAppListRoute(subsItem.id))
                                })
                                .then(childModifier),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_app_rules_da6a6d),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = if (subscription.appGroups.isNotEmpty()) pageResources.getString(R.string.i18n_pages_apps_rules, subscription.apps.size.toString(), subscription.appGroups.size.toString()) else pageResources.getString(R.string.i18n_pages_none),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                                        if (subscription.appGroups.isEmpty()) {
                                            it.copy(alpha = 0.5f)
                                        } else {
                                            it
                                        }
                                    },
                                )
                            }
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                            )
                        }

                    }
                    if (subscription.categories.isNotEmpty() || subsItem.isLocal) {
                        Row(
                            modifier = Modifier
                                .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_view_rule_categories), onClick = throttle {
                                    setSubsId(null)
                                    sheetSubsIdFlow.value = null
                                    mainVm.navigatePage(SubsCategoryRoute(subsItem.id))
                                })
                                .then(childModifier),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_rule_categories),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = if (subscription.categories.isNotEmpty()) pageResources.getString(R.string.i18n_pages_categories, subscription.categories.size.toString()) else pageResources.getString(R.string.i18n_pages_none),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                                        if (subscription.categories.isEmpty()) {
                                            it.copy(alpha = 0.5f)
                                        } else {
                                            it
                                        }
                                    },
                                )
                            }
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                            )
                        }
                    }
                    if (!subsItem.isLocal && subsItem.updateUrl != null) {
                        Row(
                            modifier = Modifier
                                .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_edit_subscription_link), onClick = throttle {
                                    if (updateSubsMutex.mutex.isLocked) {
                                        toast(pageResources.getString(R.string.i18n_pages_refreshing_subscriptions_please_wait))
                                        return@throttle
                                    }
                                    mainVm.viewModelScope.launchTry {
                                        val url =
                                            mainVm.inputSubsLinkOption.getResult(initValue = subsItem.updateUrl)
                                                ?: return@launchTry
                                        mainVm.addOrModifySubs(url, subsItem)
                                    }
                                })
                                .then(childModifier),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_subscription_link),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    text = subsItem.updateUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    softWrap = false,
                                    overflow = TextOverflow.MiddleEllipsis,
                                    modifier = Modifier
                                        .clearAndSetSemantics {}
                                        .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_view_subscription_link), onClick = {
                                            mainVm.textFlow.value = subsItem.updateUrl
                                        })
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            PerfIcon(
                                imageVector = PerfIcon.Edit,
                            )
                        }
                    }
                } else {
                    val loading by updateSubsMutex.state.collectAsState()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(modifier = Modifier.height(EmptyHeight))
                        if (loading) {
                            CircularProgressIndicator()
                        } else {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_could_not_load_file_or_file),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                            )
                            TextButton(onClick = throttle { checkSubsUpdate(showToast = true) }) {
                                Text(text = pageResources.getString(R.string.i18n_pages_reload))
                            }
                        }
                    }
                }

                Row(
                    modifier = childModifier,
                    horizontalArrangement = Arrangement.End
                ) {
                    if (!subsItem.isLocal && subscription?.supportUri != null) {
                        PerfIconButton(
                            imageVector = PerfIcon.HelpOutline,
                            onClick = throttle {
                                mainVm.textFlow.value = subscription.supportUri
                            },
                        )
                    }
                    PerfIconButton(imageVector = PerfIcon.History, onClick = throttle {
                        setSubsId(null)
                        sheetSubsIdFlow.value = null
                        mainVm.navigatePage(ActionLogRoute(subsId = subsItem.id))
                    })
                    if (subsItem.id != LOCAL_SUBS_ID) {
                        val constraints by FocusLockUtils.allConstraintsFlow.collectAsState()
                        PerfIconButton(
                            enabled = constraints.none { it.subsId == subsItem.id && it.isLocked },
                            imageVector = PerfIcon.Delete,
                            onClick = throttle(
                                vm.viewModelScope.launchAsFn {
                                    mainVm.dialogFlow.waitResult(
                                        title = pageResources.getString(R.string.i18n_pages_delete_subscription),
                                        text = pageResources.getString(R.string.i18n_pages_delete_344703, subscription?.displayName ?: subsItem.id),
                                        error = true,
                                    )
                                    sheetSubsIdFlow.value = null
                                    setSubsId(null)
                                    deleteSubscription(subsItem.id)
                                }
                            ),
                        )
                    }
                }
                Spacer(modifier = Modifier.height(EmptyHeight / 2))
            }
        }
    }
}
