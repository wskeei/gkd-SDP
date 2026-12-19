package io.github.wskeei.swipegap.ui

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.dylanc.activityresult.launcher.launchForResult
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.permission.shizukuGrantedState
import io.github.wskeei.swipegap.service.ActivityService
import io.github.wskeei.swipegap.service.ButtonService
import io.github.wskeei.swipegap.service.EventService
import io.github.wskeei.swipegap.service.HttpService
import io.github.wskeei.swipegap.service.ScreenshotService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.updateBinderMutex
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AuthCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.CustomOutlinedTextField
import io.github.wskeei.swipegap.ui.component.PerfCustomIconButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.titleItemPadding
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import li.songe.selector.Selector

@Serializable
data object AdvancedPageRoute : NavKey

@Composable
fun AdvancedPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalActivity.current as MainActivity
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AdvancedVm>()
    val store by storeFlow.collectAsState()

    var showEditPortDlg by vm.showEditPortDlgFlow.asMutableState()
    if (showEditPortDlg) {
        val portRange = remember { 1000 to 65535 }
        val placeholderText = remember { pageResources.getString(R.string.i18n_pages_enter_a_whole_number_from_to, portRange.first.toString(), portRange.second.toString()) }
        var value by remember {
            mutableStateOf(store.httpServerPort.toString())
        }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(text = pageResources.getString(R.string.i18n_pages_server_port)) },
            text = {
                LiquidGlassTextField(
                    value = value,
                    placeholder = {
                        Text(text = placeholderText)
                    },
                    onValueChange = {
                        value = it.filter { c -> c.isDigit() }.take(5)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .autoFocus(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            text = "${value.length} / 5",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                )
            },
            onDismissRequest = {
                showEditPortDlg = false
            },
            confirmButton = {
                TextButton(
                    enabled = value.isNotEmpty(),
                    onClick = {
                        val newPort = value.toIntOrNull()
                        if (newPort == null || !(portRange.first <= newPort && newPort <= portRange.second)) {
                            toast(placeholderText)
                            return@TextButton
                        }
                        showEditPortDlg = false
                        if (newPort != store.httpServerPort) {
                            storeFlow.value = store.copy(
                                httpServerPort = newPort
                            )
                            toast(pageResources.getString(R.string.i18n_pages_updated))
                        }
                    }
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_confirm), modifier = Modifier
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditPortDlg = false }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_cancel)
                    )
                }
            }
        )
    }

    var showShizukuState by vm.showShizukuStateFlow.asMutableState()
    if (showShizukuState) {
        val onDismissRequest = { showShizukuState = false }
        LiquidGlassAlertDialog(
            title = { Text(text = pageResources.getString(R.string.i18n_pages_authorization_status)) },
            text = {
                val states = shizukuContextFlow.collectAsState().value.states
                Column {
                    states.forEach { (name, value) ->
                        Text(
                            text = name,
                            textDecoration = if (value != null) null else TextDecoration.LineThrough,
                        )
                    }
                }
            },
            onDismissRequest = onDismissRequest,
            confirmButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(text = pageResources.getString(R.string.i18n_pages_got_it))
                }
            },
        )
    }

    var showCaptureScreenshotDlg by vm.showCaptureScreenshotDlgFlow.asMutableState()
    if (showCaptureScreenshotDlg) {
        var appIdValue by remember { mutableStateOf(store.screenshotTargetAppId) }
        var eventSelectorValue by remember { mutableStateOf(store.screenshotEventSelector) }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = pageResources.getString(R.string.i18n_pages_screenshot_snapshot))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        onClick = throttle {
                            showCaptureScreenshotDlg = false
                            mainVm.openUrl(ProjectLinks.SNAPSHOTS)
                        },
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CustomOutlinedTextField(
                        label = { Text(pageResources.getString(R.string.i18n_pages_app_id)) },
                        value = appIdValue,
                        placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_the_target_app_id)) },
                        onValueChange = {
                            appIdValue = it
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CustomOutlinedTextField(
                        label = { Text(pageResources.getString(R.string.i18n_pages_event_selector_a08049)) },
                        value = eventSelectorValue,
                        placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_the_event_selector)) },
                        onValueChange = {
                            eventSelectorValue = it
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .autoFocus(),
                    )
                }
            },
            onDismissRequest = {
                showCaptureScreenshotDlg = false
            },
            confirmButton = {
                TextButton(onClick = throttle {
                    if (appIdValue == store.screenshotTargetAppId && eventSelectorValue == store.screenshotEventSelector) {
                        showCaptureScreenshotDlg = false
                        return@throttle
                    }
                    if (appIdValue.isNotEmpty() && !appInfoMapFlow.value.contains(appIdValue)) {
                        toast(pageResources.getString(R.string.i18n_pages_invalid_app_id))
                        return@throttle
                    }
                    if (eventSelectorValue.isNotEmpty()) {
                        val s = Selector.parseOrNull(eventSelectorValue)
                        if (s == null) {
                            toast(pageResources.getString(R.string.i18n_pages_invalid_event_selector))
                            return@throttle
                        }
                    }
                    storeFlow.update {
                        it.copy(
                            screenshotTargetAppId = appIdValue,
                            screenshotEventSelector = eventSelectorValue,
                        )
                    }
                    toast(pageResources.getString(R.string.i18n_pages_updated))
                    showCaptureScreenshotDlg = false
                }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_confirm),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCaptureScreenshotDlg = false }) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_cancel),
                    )
                }
            })
    }
    var showHttpSettingDlg by rememberSaveable { mutableStateOf(false) }

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(imageVector = PerfIcon.ArrowBack, onClick = {
                        mainVm.popPage()
                    })
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_advanced_settings)) },
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .titleItemPadding(showTop = false),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    modifier = Modifier,
                    text = pageResources.getString(R.string.i18n_pages_shizuku_brand),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                PerfIcon(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .clickable(onClickLabel = pageResources.getString(R.string.i18n_pages_open_shizuku_status), onClick = throttle {
                            showShizukuState = true
                        })
                        .iconTextSize(textStyle = MaterialTheme.typography.titleSmall),
                    imageVector = PerfIcon.Api,
                    tint = MaterialTheme.colorScheme.primary,
                    contentDescription = pageResources.getString(R.string.i18n_pages_shizuku_status),
                )
            }
            val shizukuGranted by shizukuGrantedState.stateFlow.collectAsState()
            AnimatedVisibility(store.enableShizuku && !shizukuGranted) {
                AuthCard(
                    title = pageResources.getString(R.string.i18n_pages_not_authorized),
                    subtitle = pageResources.getString(R.string.i18n_pages_tap_to_grant_access),
                    onAuthClick = {
                        mainVm.requestShizuku()
                    }
                )
            }
            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_enable_optimizations),
                subtitle = pageResources.getString(R.string.i18n_pages_grant_additional_permissions_to_enable_optimizations),
                suffix = pageResources.getString(R.string.i18n_pages_learn_more),
                suffixUnderline = true,
                onSuffixClick = { mainVm.openUrl(ProjectLinks.SHIZUKU) },
                checked = store.enableShizuku,
                suffixIcon = {
                    if (updateBinderMutex.state.collectAsState().value) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(20.dp),
                        )
                    }
                },
                onCheckedChange = {
                    mainVm.switchEnableShizuku(it)
                },
                onClick = null,
            )

            val server by HttpService.httpServerFlow.collectAsState()
            val httpServerRunning = server != null
            val localNetworkIps by HttpService.localNetworkIpsFlow.collectAsState()

            Text(
                text = pageResources.getString(R.string.i18n_pages_http_protocol),
                modifier = Modifier.titleItemPadding(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_http_service),
                subtitle = pageResources.getString(R.string.i18n_pages_connect_from_a_browser_for_debugging),
                suffixIcon = {
                    PerfCustomIconButton(
                        size = 32.dp,
                        iconSize = 20.dp,
                        onClickLabel = pageResources.getString(R.string.i18n_pages_open_http_settings),
                        onClick = { showHttpSettingDlg = !showHttpSettingDlg },
                        id = R.drawable.ic_page_info,
                        contentDescription = pageResources.getString(R.string.i18n_pages_http_settings),
                        tint = if (showHttpSettingDlg) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    )
                },
                checked = httpServerRunning,
                onCheckedChange = throttle(fn = vm.viewModelScope.launchAsFn<Boolean> {
                    if (it) {
                        requiredPermission(context, foregroundServiceSpecialUseState)
                        requiredPermission(context, notificationState)
                        HttpService.start()
                    } else {
                        HttpService.stop()
                    }
                })
            )
            AnimatedVisibility(visible = httpServerRunning) {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium
                ) {
                    Column(
                        modifier = Modifier.itemPadding()
                    ) {
                        Text(text = pageResources.getString(R.string.i18n_pages_select_the_link_below_to_connect))
                        Row {
                            val localUrl = "http://127.0.0.1:${store.httpServerPort}"
                            Text(
                                text = localUrl,
                                color = MaterialTheme.colorScheme.primary,
                                style = LocalTextStyle.current.copy(textDecoration = TextDecoration.Underline),
                                modifier = Modifier.clickable(onClick = throttle {
                                    mainVm.openUrl(localUrl)
                                }),
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(text = pageResources.getString(R.string.i18n_pages_this_device_only))
                        }
                        localNetworkIps.forEach { host ->
                            val lanUrl = "http://${host}:${store.httpServerPort}"
                            Text(
                                text = lanUrl,
                                color = MaterialTheme.colorScheme.primary,
                                style = LocalTextStyle.current.copy(textDecoration = TextDecoration.Underline),
                                modifier = Modifier.clickable(onClick = throttle {
                                    mainVm.openUrl(lanUrl)
                                })
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(visible = showHttpSettingDlg) {
                Column {
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_server_port),
                        subtitle = store.httpServerPort.toString(),
                        imageVector = PerfIcon.Edit,
                        onClickLabel = pageResources.getString(R.string.i18n_pages_edit_server_port),
                        onClick = {
                            showHttpSettingDlg = false
                            showEditPortDlg = true
                        }
                    )
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_clear_subscriptions),
                        subtitle = pageResources.getString(R.string.i18n_pages_remove_in_memory_subscriptions_when_the),
                        checked = store.autoClearMemorySubs,
                        onCheckedChange = {
                            storeFlow.update {
                                it.copy(autoClearMemorySubs = !it.autoClearMemorySubs)
                            }
                        }
                    )
                }
            }

            Text(
                text = pageResources.getString(R.string.i18n_pages_snapshots),
                modifier = Modifier.titleItemPadding(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )

            SettingItem(
                title = pageResources.getString(R.string.i18n_pages_saved_snapshots),
                subtitle = pageResources.getString(R.string.i18n_pages_app_screen_hierarchy_and_screenshots),
                onClick = {
                    mainVm.navigatePage(SnapshotPageRoute)
                }
            )

            if (!AndroidTarget.R) {
                val screenshotRunning by ScreenshotService.isRunning.collectAsState()
                TextSwitch(
                    title = pageResources.getString(R.string.i18n_pages_screen_capture_service),
                    subtitle = pageResources.getString(R.string.i18n_pages_snapshots_require_screen_capture),
                    checked = screenshotRunning,
                    onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                        if (it) {
                            requiredPermission(context, notificationState)
                            val mediaProjectionManager =
                                context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                            val activityResult =
                                context.launcher.launchForResult(mediaProjectionManager.createScreenCaptureIntent())
                            if (activityResult.resultCode == Activity.RESULT_OK && activityResult.data != null) {
                                ScreenshotService.start(intent = activityResult.data!!)
                            }
                        } else {
                            ScreenshotService.stop()
                        }
                    }
                )
            }

            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_snapshot_button),
                subtitle = pageResources.getString(R.string.i18n_pages_show_a_button_to_save_a),
                checked = ButtonService.isRunning.collectAsState().value,
                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                    if (it) {
                        requiredPermission(context, foregroundServiceSpecialUseState)
                        requiredPermission(context, notificationState)
                        requiredPermission(context, canDrawOverlaysState)
                        ButtonService.start()
                    } else {
                        ButtonService.stop()
                    }
                },
            )

            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_volume_triggered_snapshot),
                subtitle = pageResources.getString(R.string.i18n_pages_save_a_snapshot_when_the_volume),
                checked = store.captureVolumeChange,
                onCheckedChange = {
                    storeFlow.value = store.copy(
                        captureVolumeChange = it
                    )
                },
            )

            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_screenshot_snapshot),
                subtitle = pageResources.getString(R.string.i18n_pages_save_a_snapshot_when_taking_a),
                checked = store.captureScreenshot,
                suffixIcon = {
                    PerfCustomIconButton(
                        size = 32.dp,
                        iconSize = 20.dp,
                        onClickLabel = pageResources.getString(R.string.i18n_pages_configure_screenshot_triggered_snapshots),
                        onClick = throttle {
                            showCaptureScreenshotDlg = true
                        },
                        id = R.drawable.ic_page_info,
                        contentDescription = pageResources.getString(R.string.i18n_pages_screenshot_snapshot_settings),
                    )
                },
                onCheckedChange = {
                    storeFlow.value = store.copy(
                        captureScreenshot = it
                    )
                    if (it && store.screenshotTargetAppId.isEmpty() || store.screenshotEventSelector.isEmpty()) {
                        toast(pageResources.getString(R.string.i18n_pages_set_a_target_app_and_an))
                    }
                }
            )

            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_hide_status_bar),
                subtitle = pageResources.getString(R.string.i18n_pages_hide_the_status_bar_in_snapshot),
                checked = store.hideSnapshotStatusBar,
                onCheckedChange = {
                    storeFlow.value = store.copy(
                        hideSnapshotStatusBar = it
                    )
                }
            )

            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_save_apk),
                subtitle = pageResources.getString(R.string.i18n_pages_show_saving_snapshot),
                checked = store.showSaveSnapshotToast,
                onCheckedChange = {
                    storeFlow.value = store.copy(
                        showSaveSnapshotToast = it
                    )
                }
            )

            Text(
                text = pageResources.getString(R.string.i18n_pages_logs),
                modifier = Modifier.titleItemPadding(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            SettingItem(
                title = pageResources.getString(R.string.i18n_pages_screen_log),
                subtitle = pageResources.getString(R.string.i18n_pages_screen_transition_log),
                onClick = {
                    mainVm.navigatePage(ActivityLogRoute)
                }
            )
            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_screen_information_service),
                subtitle = pageResources.getString(R.string.i18n_pages_show_current_screen_information),
                checked = ActivityService.isRunning.collectAsState().value,
                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                    if (it) {
                        requiredPermission(context, foregroundServiceSpecialUseState)
                        requiredPermission(context, notificationState)
                        requiredPermission(context, canDrawOverlaysState)
                        ActivityService.start()
                    } else {
                        ActivityService.stop()
                    }
                }
            )
            SettingItem(
                title = pageResources.getString(R.string.i18n_pages_event_log),
                subtitle = pageResources.getString(R.string.i18n_pages_accessibility_event_log),
                onClick = {
                    mainVm.navigatePage(A11yEventLogRoute)
                }
            )
            TextSwitch(
                title = pageResources.getString(R.string.i18n_pages_event_service),
                subtitle = pageResources.getString(R.string.i18n_pages_show_accessibility_events),
                checked = EventService.isRunning.collectAsState().value,
                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                    if (it) {
                        requiredPermission(context, foregroundServiceSpecialUseState)
                        requiredPermission(context, notificationState)
                        requiredPermission(context, canDrawOverlaysState)
                        EventService.start()
                    } else {
                        EventService.stop()
                    }
                }
            )

            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }
}
