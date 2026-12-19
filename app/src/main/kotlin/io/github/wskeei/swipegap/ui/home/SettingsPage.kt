package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.ignoreBatteryOptimizationsState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.TrackService
import io.github.wskeei.swipegap.service.fixRestartAutomatorService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.AboutRoute
import io.github.wskeei.swipegap.ui.AdvancedPageRoute
import io.github.wskeei.swipegap.ui.BlockA11yAppListRoute
import io.github.wskeei.swipegap.ui.component.CustomOutlinedTextField
import io.github.wskeei.swipegap.ui.component.FullscreenDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassBottomActionBar
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSectionHeader
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.PerfCustomIconButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.TextListDialog
import io.github.wskeei.swipegap.ui.component.TextMenu
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.updateDialogOptions
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.BackupUtils
import io.github.wskeei.swipegap.util.DarkThemeOption
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.mapState
import io.github.wskeei.swipegap.util.openAppDetailsSettings
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Composable
fun useSettingsPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val store by storeFlow.collectAsState()
    val vm = viewModel<HomeVm>()

    var showToastInputDlg by vm.showToastInputDlgFlow.asMutableState()

    if (showToastInputDlg) {
        var value by remember {
            mutableStateOf(store.actionToast)
        }
        val maxCharLen = 64
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_rule_notifications))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        contentDescription = homeResources.getString(R.string.i18n_home_template_variables),
                        onClickLabel = homeResources.getString(R.string.i18n_home_show_template_variables),
                        onClick = throttle {
                            showToastInputDlg = false
                            val confirmAction = {
                                mainVm.dialogFlow.value = null
                                showToastInputDlg = true
                            }
                            mainVm.dialogFlow.updateDialogOptions(
                                title = homeResources.getString(R.string.i18n_home_template_variables),
                                text = homeResources.getString(R.string.i18n_home_use_variables_in_the_notification_text_n),
                                confirmAction = confirmAction,
                                onDismissRequest = confirmAction,
                            )
                        },
                    )
                }
            },
            text = {
                LiquidGlassTextField(
                    value = value,
                    placeholder = {
                        Text(text = homeResources.getString(R.string.i18n_home_enter_notification_text))
                    },
                    onValueChange = {
                        value = it.take(maxCharLen)
                    },
                    supportingText = {
                        Text(
                            text = "${value.length} / $maxCharLen",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .autoFocus(),
                )
            },
            onDismissRequest = { showToastInputDlg = false },
            confirmButton = {
                TextButton(enabled = value.isNotEmpty(), onClick = {
                    if (value != storeFlow.value.actionToast) {
                        storeFlow.update { it.copy(actionToast = value) }
                        toast(homeResources.getString(R.string.i18n_home_updated))
                    }
                    showToastInputDlg = false
                }) {
                    Text(text = homeResources.getString(R.string.i18n_home_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showToastInputDlg = false }) {
                    Text(text = homeResources.getString(R.string.i18n_home_cancel))
                }
            }
        )
    }

    var showNotifTextInputDlg by vm.showNotifTextInputDlgFlow.asMutableState()
    if (showNotifTextInputDlg) {
        var titleValue by remember { mutableStateOf(store.customNotifTitle) }
        var textValue by remember { mutableStateOf(store.customNotifText) }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_notification_text))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        contentDescription = homeResources.getString(R.string.i18n_home_template_variables),
                        onClickLabel = homeResources.getString(R.string.i18n_home_show_template_variables),
                        onClick = throttle {
                            showNotifTextInputDlg = false
                            val confirmAction = {
                                mainVm.dialogFlow.value = null
                                showNotifTextInputDlg = true
                            }
                            mainVm.dialogFlow.updateDialogOptions(
                                title = homeResources.getString(R.string.i18n_home_template_variables),
                                text = homeResources.getString(R.string.i18n_home_use_variables_in_the_notification_text_n_alt),
                                confirmAction = confirmAction,
                                onDismissRequest = confirmAction,
                            )
                        },
                    )
                }
            },
            text = {
                val titleMaxLen = 32
                val textMaxLen = 64
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CustomOutlinedTextField(
                        label = { Text(homeResources.getString(R.string.i18n_home_title)) },
                        value = titleValue,
                        placeholder = { Text(text = homeResources.getString(R.string.i18n_home_enter_text_template_variables_are_supported)) },
                        onValueChange = {
                            titleValue = (if (it.length > titleMaxLen) it.take(titleMaxLen) else it)
                                .filter { c -> c !in "\n\r" }
                        },
                        supportingText = {
                            Text(
                                text = "${titleValue.length} / $titleMaxLen",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    CustomOutlinedTextField(
                        label = { Text(homeResources.getString(R.string.i18n_home_subtitle)) },
                        value = textValue,
                        placeholder = { Text(text = homeResources.getString(R.string.i18n_home_enter_text_template_variables_are_supported)) },
                        onValueChange = {
                            textValue = if (it.length > textMaxLen) it.take(textMaxLen) else it
                        },
                        supportingText = {
                            Text(
                                text = "${textValue.length} / $textMaxLen",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .autoFocus(),
                        contentPadding = PaddingValues(12.dp),
                    )
                }
            },
            onDismissRequest = {
                showNotifTextInputDlg = false
            },
            confirmButton = {
                TextButton(onClick = {
                    context.justHideSoftInput()
                    if (store.customNotifTitle != textValue || store.customNotifText != textValue) {
                        storeFlow.update {
                            it.copy(
                                customNotifTitle = titleValue,
                                customNotifText = textValue
                            )
                        }
                        toast(homeResources.getString(R.string.i18n_home_updated))
                    }
                    showNotifTextInputDlg = false
                }) {
                    Text(
                        text = homeResources.getString(R.string.i18n_home_confirm),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifTextInputDlg = false }) {
                    Text(
                        text = homeResources.getString(R.string.i18n_home_cancel),
                    )
                }
            })
    }


    var showA11yBlockDlg by vm.showA11yBlockDlgFlow.asMutableState()
    if (showA11yBlockDlg) {
        BlockA11yDialog(onDismissRequest = { showA11yBlockDlg = false })
    }
    if (vm.showBackupDlgFlow.collectAsState().value) {
        TextListDialog(
            onDismiss = { vm.showBackupDlgFlow.value = false },
            textList = listOf(
                homeResources.getString(R.string.i18n_home_import_backup) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val uri = context.pickFile("application/zip")
                    if (uri != null) {
                        BackupUtils.importBackUpData(uri)
                    }
                },
                homeResources.getString(R.string.i18n_home_export_backup) to {
                    vm.showExportBackupDlgFlow.value = true
                },
            )
        )
    }
    if (vm.showExportBackupDlgFlow.collectAsState().value) {
        TextListDialog(
            onDismiss = { vm.showExportBackupDlgFlow.value = false },
            textList = listOf(
                homeResources.getString(R.string.i18n_home_share_with_another_app) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val file = BackupUtils.exportBackUpData()
                    context.shareFile(file, homeResources.getString(R.string.i18n_home_share_backup_file))
                },
                homeResources.getString(R.string.i18n_home_save_to_downloads) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val file = BackupUtils.exportBackUpData()
                    context.saveFileToDownloads(file)
                },
            )
        )
    }

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Settings) {
                scrollKey.intValue++
            }
        }
    }
    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }

    return ScaffoldExt(
        navItem = BottomNavItem.Settings,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = {
                    Text(
                        text = BottomNavItem.Settings.label,
                    )
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(top = contentPadding.calculateTopPadding() + 4.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.liquidGlassContentWidth()) {
                LiquidGlassLargeTitle(
                    title = BottomNavItem.Settings.label,
                    collapseFraction = { largeTitleCollapse },
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                )
            LiquidGlassSectionHeader(title = homeResources.getString(R.string.pause_settings_apps))
            LiquidGlassGroupedCard(
                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
            ) {
                SettingItem(
                    title = APP_LIST_TITLE,
                    subtitle = homeResources.getString(R.string.i18n_home_view_app_rules_and_manage_the_allowlist),
                    onClick = { mainVm.navigatePage(AppListRoute) },
                )
            }

            LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_general))
            LiquidGlassGroupedCard(
                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
            ) {
                val showToastSettingsDlg by vm.showToastSettingsDlgFlow.asMutableState()
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_rule_notifications),
                    subtitle = store.actionToast,
                    checked = store.toastWhenClick,
                    onClickLabel = homeResources.getString(R.string.i18n_home_edit_rule_notifications),
                    onClick = {
                        showToastInputDlg = true
                    },
                    suffixIcon = {
                        PerfCustomIconButton(
                            size = 32.dp,
                            iconSize = 20.dp,
                            onClickLabel = homeResources.getString(R.string.i18n_home_open_notification_options),
                            onClick = { vm.showToastSettingsDlgFlow.update { !it } },
                            id = R.drawable.ic_page_info,
                            contentDescription = homeResources.getString(R.string.i18n_home_notification_options),
                            tint = if (showToastSettingsDlg) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                        )
                    },
                    onCheckedChange = {
                        storeFlow.value = store.copy(
                            toastWhenClick = it
                        )
                    })

                AnimatedVisibility(visible = showToastSettingsDlg) {
                    Column {
                        LiquidGlassInsetDivider()
                        TextSwitch(
                            title = homeResources.getString(R.string.i18n_home_notification_style),
                            subtitle = homeResources.getString(R.string.i18n_home_use_system_style),
                            suffix = homeResources.getString(R.string.i18n_home_view_limitations),
                            onSuffixClick = {
                                mainVm.dialogFlow.updateDialogOptions(
                                    title = homeResources.getString(R.string.i18n_home_system_limitations),
                                    text = homeResources.getString(R.string.i18n_home_android_limits_how_often_system_toasts_appear),
                                )
                            },
                            checked = store.useSystemToast,
                            onCheckedChange = {
                                storeFlow.value = store.copy(
                                    useSystemToast = it
                                )
                            })
                        LiquidGlassInsetDivider()
                        TextSwitch(
                            title = homeResources.getString(R.string.i18n_home_show_touch_trails),
                            subtitle = homeResources.getString(R.string.i18n_home_show_where_an_action_occurred),
                            checked = TrackService.isRunning.collectAsState().value,
                            onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                                if (it) {
                                    mainVm.dialogFlow.waitResult(
                                        title = homeResources.getString(R.string.i18n_home_before_you_enable_this),
                                        text = homeResources.getString(R.string.i18n_home_shows_a_temporary_overlay_marking_each_tap),
                                        confirmText = homeResources.getString(R.string.i18n_home_continue),
                                    )
                                    requiredPermission(context, foregroundServiceSpecialUseState)
                                    requiredPermission(context, notificationState)
                                    requiredPermission(context, canDrawOverlaysState)
                                    TrackService.start()
                                } else {
                                    TrackService.stop()
                                }
                            }
                        )
                    }
                }

                LiquidGlassInsetDivider()
                val statusRunning by StatusService.isRunning.collectAsState()
                var statusStarting by remember { mutableStateOf(false) }
                var statusStartFailed by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(statusRunning) {
                    if (statusRunning) {
                        statusStartFailed = false
                    }
                }
                val statusChecked = statusRunning && store.enableStatusService
                val onStatusCheckedChange = vm.viewModelScope.launchAsFn<Boolean> { enabled ->
                    if (statusStarting) return@launchAsFn
                    if (enabled) {
                        statusStartFailed = false
                        statusStarting = true
                        try {
                            val started = StatusService.requestStart(context)
                            if (!started) {
                                statusStartFailed = true
                                toast(homeResources.getString(R.string.home_details_persistent_notification_start_failed))
                            }
                        } catch (e: CancellationException) {
                            if (!StatusService.isRunning.value) {
                                statusStartFailed = true
                            }
                            throw e
                        } catch (e: Throwable) {
                            statusStartFailed = true
                            throw e
                        } finally {
                            statusStarting = false
                        }
                    } else if (storeFlow.value.accessibilityGuardEnabled) {
                        toast(homeResources.getString(R.string.i18n_home_turn_off_accessibility_protection_first))
                    } else {
                        statusStartFailed = false
                        StatusService.stop()
                        storeFlow.update { it.copy(enableStatusService = false) }
                    }
                }
                val statusSubtitle = when {
                    statusStarting -> homeResources.getString(R.string.home_details_persistent_notification_starting)
                    statusStartFailed -> homeResources.getString(R.string.home_details_persistent_notification_start_failed)
                    META.isGkdChannel && store.accessibilityGuardEnabled && statusRunning -> {
                        homeResources.getString(R.string.home_details_persistent_notification_guard_active)
                    }
                    store.enableStatusService && !statusRunning -> {
                        homeResources.getString(R.string.home_details_persistent_notification_not_running)
                    }
                    else -> homeResources.getString(R.string.i18n_home_show_service_status_and_statistics)
                }
                val onStatusRowClick = throttle { onStatusCheckedChange(!statusChecked) }
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_persistent_notification),
                    subtitle = statusSubtitle,
                    checked = statusChecked,
                    enabled = !statusStarting,
                    onClick = if (statusStarting) null else onStatusRowClick,
                    onCheckedChange = onStatusCheckedChange,
                )

                LiquidGlassInsetDivider()
                val subsStatus by vm.subsStatusFlow.collectAsState()
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_notification_text),
                    subtitle = if (store.useCustomNotifText) {
                        store.customNotifTitle + " / " + store.customNotifText
                    } else {
                        subsStatus
                    },
                    checked = store.useCustomNotifText,
                    onClickLabel = homeResources.getString(R.string.i18n_home_edit_notification_text),
                    onClick = { showNotifTextInputDlg = true },
                    onCheckedChange = {
                        storeFlow.value = store.copy(
                            useCustomNotifText = it
                        )
                    })

                LiquidGlassInsetDivider()
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_hide_from_recents),
                    subtitle = homeResources.getString(R.string.i18n_home_hide_the_task_card_in_recents),
                    checked = store.excludeFromRecents,
                    onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                        if (it) {
                            mainVm.dialogFlow.waitResult(
                                title = homeResources.getString(R.string.i18n_home_hide_from_recents),
                                text = homeResources.getString(R.string.i18n_home_hiding_the_card_can_prevent_some_devices),
                                confirmText = homeResources.getString(R.string.i18n_home_continue),
                            )
                        }
                        storeFlow.value = store.copy(
                            excludeFromRecents = !store.excludeFromRecents
                        )
                    })
            }

            val scope = rememberCoroutineScope()
            val lazyOn = remember {
                storeFlow.mapState(scope) { it.enableBlockA11yAppList }.debounce(300)
                    .stateIn(scope, SharingStarted.Eagerly, store.enableBlockA11yAppList)
            }.collectAsState()
            LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_accessibility))
            LiquidGlassGroupedCard(
                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
            ) {
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_pause_for_selected_apps),
                    subtitle = homeResources.getString(R.string.i18n_home_pause_the_service_in_allowlisted_apps),
                    checked = store.enableBlockA11yAppList && shizukuContextFlow.collectAsState().value.ok,
                    onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                        if (it) {
                            showA11yBlockDlg = true
                        } else {
                            storeFlow.value = store.copy(enableBlockA11yAppList = false)
                            fixRestartAutomatorService()
                        }
                    },
                )
                AnimatedVisibility(visible = lazyOn.value) {
                    Column {
                        LiquidGlassInsetDivider()
                        SettingItem(title = homeResources.getString(R.string.i18n_home_allowlist), onClickLabel = homeResources.getString(R.string.i18n_home_open_the_accessibility_allowlist), onClick = {
                            mainVm.navigatePage(BlockA11yAppListRoute)
                        })
                    }
                }
            }

            LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_appearance))
            LiquidGlassGroupedCard(
                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
            ) {
                TextMenu(
                    title = homeResources.getString(R.string.i18n_home_dark_mode),
                    option = DarkThemeOption.objects.findOption(store.enableDarkTheme),
                    onOptionChange = {
                        storeFlow.update { s -> s.copy(enableDarkTheme = it.value) }
                    }
                )

                if (AndroidTarget.S) {
                    LiquidGlassInsetDivider()
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_dynamic_colors),
                        subtitle = homeResources.getString(R.string.i18n_home_use_the_system_accent_color_in_liquid),
                        checked = store.enableDynamicColor,
                        onCheckedChange = {
                            storeFlow.update { s -> s.copy(enableDynamicColor = it) }
                        }
                    )
                }

                LiquidGlassInsetDivider()
                TextSwitch(
                    title = homeResources.getString(R.string.i18n_home_reduce_transparency),
                    subtitle = homeResources.getString(R.string.i18n_home_use_high_contrast_opaque_surfaces_for_liquid),
                    checked = store.reduceTransparency,
                    onCheckedChange = {
                        storeFlow.update { s -> s.copy(reduceTransparency = it) }
                    }
                )
            }

            LiquidGlassSectionHeader(title = homeResources.getString(R.string.i18n_home_other))
            LiquidGlassGroupedCard(
                modifier = Modifier.padding(horizontal = itemHorizontalPadding),
            ) {
                SettingItem(title = homeResources.getString(R.string.i18n_home_advanced_settings), onClick = {
                    mainVm.navigatePage(AdvancedPageRoute)
                })
                LiquidGlassInsetDivider()
                SettingItem(title = homeResources.getString(R.string.i18n_home_backup_and_restore), onClick = {
                    vm.showBackupDlgFlow.value = true
                })
                LiquidGlassInsetDivider()
                SettingItem(title = homeResources.getString(R.string.i18n_home_about), onClick = {
                    mainVm.navigatePage(AboutRoute)
                })
            }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}

@Composable
private fun BlockA11yDialog(onDismissRequest: () -> Unit) = FullscreenDialog(onDismissRequest) {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val statusRunning by StatusService.isRunning.collectAsState()
    val shizukuContext by shizukuContextFlow.collectAsState()
    val ignoreBatteryOptimizations by ignoreBatteryOptimizationsState.stateFlow.collectAsState()
    val context = LocalActivity.current as MainActivity
    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.Close,
                        onClickLabel = homeResources.getString(R.string.i18n_home_close_dialog),
                        onClick = onDismissRequest,
                    )
                },
                title = {
                    Text(text = homeResources.getString(R.string.i18n_home_pause_for_selected_apps))
                },
            )
        },
        bottomBar = {
            LiquidGlassBottomActionBar {
                Spacer(modifier = Modifier.weight(1f))
                LiquidGlassButton(
                    enabled = shizukuContext.ok && statusRunning && ignoreBatteryOptimizations,
                    onClick = mainVm.viewModelScope.launchAsFn {
                        onDismissRequest()
                        delay(200)
                        storeFlow.update { it.copy(enableBlockA11yAppList = true) }
                    },
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_continue))
                }
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = itemHorizontalPadding)
        ) {
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) {
                Text(text = homeResources.getString(R.string.i18n_home_pause_the_service_in_allowlisted_apps_to))
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_before_you_enable_this), style = MaterialTheme.typography.titleMedium)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_switching_the_service_may_briefly_interrupt_touch))
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_other_accessibility_apps_may_prevent_this_optimization))
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_swipegap_must_keep_running_in_the_background))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_requirements), style = MaterialTheme.typography.titleMedium)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_shizuku_permission),
                        enabled = !shizukuContext.ok,
                        imageVector = if (shizukuContext.ok) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClick = mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                            mainVm.guardShizukuContext()
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_enable_the_persistent_notification),
                        enabled = !statusRunning,
                        imageVector = if (statusRunning) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClick = mainVm.viewModelScope.launchAsFn {
                            StatusService.requestStart(context)
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_set_battery_usage_to_unrestricted),
                        enabled = !ignoreBatteryOptimizations,
                        imageVector = if (ignoreBatteryOptimizations) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_battery_optimization_settings),
                        onClick = mainVm.viewModelScope.launchAsFn {
                            requiredPermission(context, ignoreBatteryOptimizationsState)
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_optional_allow_automatic_startup),
                        enabled = true,
                        imageVector = PerfIcon.OpenInNew,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_app_info),
                        onClick = {
                            openAppDetailsSettings()
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_optional_pin_the_app_in_recents),
                        enabled = true,
                        imageVector = PerfIcon.OpenInNew,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_app_info),
                        onClick = {
                            val m = shizukuContextFlow.value.inputManager
                            if (m != null) {
                                m.key(KeyEvent.KEYCODE_APP_SWITCH)
                            } else {
                                toast(homeResources.getString(R.string.i18n_home_grant_shizuku_permission_first))
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_the_service_may_occasionally_fail_to_work))
            }
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }
}

@Composable
private fun RequiredTextItem(
    text: String,
    imageVector: ImageVector? = null,
    enabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .run {
                if (onClick != null) {
                    clickable(
                        enabled = enabled,
                        onClick = throttle(onClick),
                        onClickLabel = onClickLabel
                    )
                } else {
                    this
                }
            }
            .padding(horizontal = 4.dp),
    ) {
        val lineHeightDp = LocalDensity.current.run { LocalTextStyle.current.lineHeight.toDp() }
        Spacer(
            modifier = Modifier
                .padding(vertical = (lineHeightDp - 4.dp) / 2)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary)
                .size(4.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text)
        if (imageVector != null) {
            PerfIcon(
                imageVector = imageVector,
                modifier = Modifier.iconTextSize(),
            )
        }
    }

}
