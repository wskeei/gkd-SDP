package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow

private val usageGuardDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
private val usageGuardTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

private enum class UsageGuardActionScope { Selected, Whitelist, Override }

private data class UsageGuardAppAction(val appId: String, val scope: UsageGuardActionScope)

// UI in this page must follow .impeccable.md:
// stronger grouping, less vertical bloat, deliberate feedback, and a more ritualized feel.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Serializable
data object UsageGuardRoute : NavKey

@Composable
fun UsageGuardPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<UsageGuardVm>()
    val settings by storeFlow.collectAsState()
    val appProfiles by vm.appProfilesFlow.collectAsState()
    val tags by vm.tagsFlow.collectAsState()
    val history by vm.historyFlow.collectAsState()
    val groupedApps by vm.selectedAppSectionsFlow.collectAsState()
    val durationOptions by vm.durationOptionsFlow.collectAsState()
    val appInfoMap by appInfoMapFlow.collectAsState()
    val context = LocalContext.current

    val selectedTargetApps = remember(appProfiles) {
        appProfiles.filter { it.selectedTarget }.map { it.appId }
    }
    val whitelistApps = remember(appProfiles) {
        appProfiles.filter { it.globalWhitelist }.map { it.appId }
    }
    val profileMap = remember(appProfiles) { appProfiles.associateBy { it.appId } }
    val globalOverrideApps = remember(appProfiles, settings.usageGuardDefaultGrantMode) {
        appProfiles.filter {
            !it.globalWhitelist && it.grantMode != settings.usageGuardDefaultGrantMode
        }.map { it.appId }
    }

    var minReasonLengthText by remember(settings.usageGuardMinReasonLength) {
        mutableStateOf(settings.usageGuardMinReasonLength.toString())
    }
    var durationOptionTexts by remember(durationOptions) {
        mutableStateOf(durationOptions.map(Int::toString))
    }
    var customTagText by remember { mutableStateOf("") }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var showSelectedPicker by remember { mutableStateOf(false) }
    var showWhitelistPicker by remember { mutableStateOf(false) }
    var showOverridePicker by remember { mutableStateOf(false) }
    var appAction by remember { mutableStateOf<UsageGuardAppAction?>(null) }
    var strictBoardBounds by remember { mutableStateOf<Rect?>(null) }
    var resumableBoardBounds by remember { mutableStateOf<Rect?>(null) }
    var draggingAppId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedDate) {
        vm.updateSelectedHistoryDate(selectedDate)
    }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(pageResources.getString(R.string.i18n_pages_usage_requests)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.scaffoldPadding(padding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "status_section") {
                SectionCard(
                    title = pageResources.getString(R.string.i18n_pages_protection_status),
                    subtitle = pageResources.getString(R.string.i18n_pages_check_whether_protection_is_on_where),
                ) {
                    SettingRow(
                        title = pageResources.getString(R.string.i18n_pages_require_usage_requests),
                        subtitle = if (settings.usageGuardEnabled) {
                            pageResources.getString(R.string.i18n_pages_on_opening_a_controlled_app_requires)
                        } else {
                            pageResources.getString(R.string.i18n_pages_off_controlled_apps_will_not_be)
                        },
                        trailing = {
                            PerfSwitch(
                                checked = settings.usageGuardEnabled,
                                onCheckedChange = vm::updateEnabled,
                            )
                        },
                    )
                    HorizontalDivider()
                    CompactInfoRow(
                        label = pageResources.getString(R.string.i18n_pages_current_scope),
                        value = if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
                            pageResources.getString(R.string.i18n_pages_selected_apps_only)
                        } else {
                            pageResources.getString(R.string.i18n_pages_all_apps_except_allowed_apps)
                        },
                    )
                    CompactInfoRow(
                        label = pageResources.getString(R.string.i18n_pages_default_grant_mode),
                        value = if (settings.usageGuardDefaultGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) {
                            pageResources.getString(R.string.i18n_pages_strict_mode)
                        } else {
                            pageResources.getString(R.string.i18n_pages_standard_mode)
                        },
                    )
                    CompactInfoRow(
                        label = pageResources.getString(R.string.i18n_pages_quick_durations),
                        value = durationOptions.joinToString(" / ") { pageResources.getString(R.string.i18n_pages_min, it.toString()) },
                    )
                    Text(
                        text = UsageGuardUiStatePolicy.protectionStatusAutoReenableMessage(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            item(key = "rules_section") {
                SectionCard(
                    title = pageResources.getString(R.string.i18n_pages_rules_and_request_preferences),
                    subtitle = pageResources.getString(R.string.i18n_pages_choose_the_default_mode_minimum_reason),
                ) {
                    PreferenceBlock(
                        title = pageResources.getString(R.string.i18n_pages_scope),
                        supporting = pageResources.getString(R.string.i18n_pages_select_individual_apps_for_fine_grained),
                    ) {
                        val scopes = listOf(
                            UsageGuardPolicy.SCOPE_SELECTED_ONLY to pageResources.getString(R.string.i18n_pages_selected_apps_only),
                            UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST to pageResources.getString(R.string.i18n_pages_all_apps),
                        )
                        LiquidGlassSegmentedControl(
                            items = scopes,
                            selectedIndex = if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) 0 else 1,
                            labelProvider = { it.second },
                            onSelect = { _, (mode, _) -> vm.updateScopeMode(mode) },
                        )
                    }
                    HorizontalDivider()
                    PreferenceBlock(
                        title = pageResources.getString(R.string.i18n_pages_default_grant_mode_cb1d1e),
                        supporting = pageResources.getString(R.string.i18n_pages_strict_grants_expire_when_you_leave),
                    ) {
                        val grantModes = listOf(
                            UsageGuardPolicy.GRANT_MODE_STRICT to pageResources.getString(R.string.i18n_pages_strict_mode),
                            UsageGuardPolicy.GRANT_MODE_RESUMABLE to pageResources.getString(R.string.i18n_pages_standard_mode),
                        )
                        LiquidGlassSegmentedControl(
                            items = grantModes,
                            selectedIndex = if (settings.usageGuardDefaultGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) 0 else 1,
                            labelProvider = { it.second },
                            onSelect = { _, (mode, _) -> vm.updateDefaultGrantMode(mode) },
                        )
                    }
                    HorizontalDivider()
                    PreferenceBlock(
                        title = pageResources.getString(R.string.i18n_pages_reason_requirement),
                        supporting = pageResources.getString(R.string.i18n_pages_saving_changes_the_minimum_length_required),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassTextField(
                                value = minReasonLengthText,
                                onValueChange = { value ->
                                    if (value.all(Char::isDigit)) minReasonLengthText = value
                                },
                                modifier = Modifier.width(132.dp),
                                label = { Text(pageResources.getString(R.string.i18n_pages_minimum_characters)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            Button(
                                onClick = {
                                    vm.updateMinReasonLength(
                                        minReasonLengthText.toIntOrNull() ?: settings.usageGuardMinReasonLength,
                                    )
                                },
                            ) {
                                Text(pageResources.getString(R.string.i18n_pages_save))
                            }
                        }
                    }
                    HorizontalDivider()
                    PreferenceBlock(
                        title = pageResources.getString(R.string.i18n_pages_four_quick_durations),
                        supporting = pageResources.getString(R.string.i18n_pages_the_request_form_shows_these_four),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            durationOptionTexts.forEachIndexed { index, text ->
                                LiquidGlassTextField(
                                    value = text,
                                    onValueChange = { value ->
                                        if (value.all(Char::isDigit)) {
                                            durationOptionTexts = durationOptionTexts.toMutableList().also {
                                                it[index] = value
                                            }
                                        }
                                    },
                                    modifier = Modifier.width(112.dp),
                                    label = { Text(pageResources.getString(R.string.i18n_pages_option, (index + 1).toString())) },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                vm.updateDurationOptions(durationOptionTexts.map { it.toIntOrNull() ?: 0 })
                            },
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_save_durations))
                        }
                    }
                    HorizontalDivider()
                    PreferenceBlock(
                        title = pageResources.getString(R.string.i18n_pages_frequently_used_tags),
                        supporting = pageResources.getString(R.string.i18n_pages_preset_tags_make_it_easy_to),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            tags.forEach { tag ->
                                LiquidGlassChip(
                                    label = if (tag.isPreset) tag.displayName else "${tag.name} ×",
                                    selected = false,
                                    onClick = { if (!tag.isPreset) vm.deleteCustomTag(tag) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LiquidGlassTextField(
                                value = customTagText,
                                onValueChange = { customTagText = it },
                                modifier = Modifier.width(132.dp),
                                label = { Text(pageResources.getString(R.string.i18n_pages_add_tag)) },
                                singleLine = true,
                            )
                            Button(
                                onClick = {
                                    vm.addCustomTag(customTagText)
                                    customTagText = ""
                                },
                            ) {
                                Text(pageResources.getString(R.string.i18n_pages_add))
                            }
                        }
                    }
                }
            }

            item(key = "app_section") {
                SectionCard(
                    title = pageResources.getString(R.string.i18n_pages_manage_apps),
                    subtitle = pageResources.getString(R.string.i18n_pages_tap_an_app_icon_to_change),
                ) {
                    if (settings.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(pageResources.getString(R.string.i18n_pages_selected_apps_only), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (draggingAppId == null) {
                                        pageResources.getString(R.string.i18n_pages_tap_an_icon_to_change_its)
                                    } else {
                                        pageResources.getString(R.string.i18n_pages_release_in_the_other_column_to)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { showSelectedPicker = true }) { Text(pageResources.getString(R.string.i18n_pages_choose_controlled_apps)) }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        SelectedAppModeBoard(
                            title = pageResources.getString(R.string.i18n_pages_strict_mode),
                            subtitle = pageResources.getString(R.string.i18n_pages_request_again_after_leaving_the_app),
                            appIds = groupedApps.strictAppIds,
                            appInfoMap = appInfoMap,
                            onBoardBoundsChanged = { strictBoardBounds = it },
                            onAppClick = {
                                appAction = UsageGuardAppAction(it, UsageGuardActionScope.Selected)
                            },
                            onDragStart = { appId -> draggingAppId = appId },
                            onDragEnd = { appId, dropPosition ->
                                val targetMode = when {
                                    strictBoardBounds?.contains(dropPosition) == true ->
                                        UsageGuardPolicy.GRANT_MODE_STRICT
                                    resumableBoardBounds?.contains(dropPosition) == true ->
                                        UsageGuardPolicy.GRANT_MODE_RESUMABLE
                                    else -> null
                                }
                                draggingAppId = null
                                if (targetMode != null && profileMap[appId]?.grantMode != targetMode) {
                                    vm.moveSelectedAppToGrantMode(appId, targetMode)
                                }
                            },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        SelectedAppModeBoard(
                            title = pageResources.getString(R.string.i18n_pages_standard_mode),
                            subtitle = pageResources.getString(R.string.i18n_pages_return_anytime_before_expiry),
                            appIds = groupedApps.resumableAppIds,
                            appInfoMap = appInfoMap,
                            onBoardBoundsChanged = { resumableBoardBounds = it },
                            onAppClick = {
                                appAction = UsageGuardAppAction(it, UsageGuardActionScope.Selected)
                            },
                            onDragStart = { appId -> draggingAppId = appId },
                            onDragEnd = { appId, dropPosition ->
                                val targetMode = when {
                                    strictBoardBounds?.contains(dropPosition) == true ->
                                        UsageGuardPolicy.GRANT_MODE_STRICT
                                    resumableBoardBounds?.contains(dropPosition) == true ->
                                        UsageGuardPolicy.GRANT_MODE_RESUMABLE
                                    else -> null
                                }
                                draggingAppId = null
                                if (targetMode != null && profileMap[appId]?.grantMode != targetMode) {
                                    vm.moveSelectedAppToGrantMode(appId, targetMode)
                                }
                            },
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(pageResources.getString(R.string.i18n_pages_allowed_apps_8a87de), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    pageResources.getString(R.string.i18n_pages_these_apps_skip_usage_requests_when),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { showWhitelistPicker = true }) { Text(pageResources.getString(R.string.i18n_pages_choose_allowed_apps_4adcd2)) }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        IconAppFlow(
                            appIds = whitelistApps,
                            appInfoMap = appInfoMap,
                            emptyText = pageResources.getString(R.string.i18n_pages_no_allowed_apps),
                            onAppClick = {
                                appAction = UsageGuardAppAction(it, UsageGuardActionScope.Whitelist)
                            },
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(pageResources.getString(R.string.i18n_pages_mode_overrides), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(
                                    pageResources.getString(R.string.i18n_pages_set_strict_or_standard_mode_for),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { showOverridePicker = true }) { Text(pageResources.getString(R.string.i18n_pages_choose_apps_for_overrides)) }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        IconAppFlow(
                            appIds = globalOverrideApps,
                            appInfoMap = appInfoMap,
                            emptyText = pageResources.getString(R.string.i18n_pages_no_mode_overrides),
                            onAppClick = {
                                appAction = UsageGuardAppAction(it, UsageGuardActionScope.Override)
                            },
                        )
                    }
                }
            }

            item(key = "history_section") {
                SectionCard(
                    title = pageResources.getString(R.string.i18n_pages_browse_requests),
                    subtitle = pageResources.getString(R.string.i18n_pages_today_s_requests_appear_by_default),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(pageResources.getString(R.string.i18n_pages_filter_by_date), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                pageResources.getString(R.string.i18n_pages_viewing, selectedDate.format(usageGuardDateFormatter)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                DatePickerDialog(
                                    context,
                                    { _, year, month, dayOfMonth ->
                                        selectedDate = LocalDate.of(year, month + 1, dayOfMonth)
                                    },
                                    selectedDate.year,
                                    selectedDate.monthValue - 1,
                                    selectedDate.dayOfMonth,
                                ).show()
                            },
                        ) {
                            Text(selectedDate.format(usageGuardDateFormatter))
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (history.isEmpty()) {
                        Text(pageResources.getString(R.string.i18n_pages_no_requests_on_this_date), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        history.forEachIndexed { index, record ->
                            HistoryRow(record = record, appName = appInfoMap[record.appId]?.name ?: record.appName)
                            if (index != history.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSelectedPicker) {
        AppPickerDialog(
            currentApps = selectedTargetApps,
            onDismiss = { showSelectedPicker = false },
            onConfirm = {
                vm.saveSelectedTargets(it)
                showSelectedPicker = false
            },
        )
    }
    if (showWhitelistPicker) {
        AppPickerDialog(
            currentApps = whitelistApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = {
                vm.saveWhitelist(it)
                showWhitelistPicker = false
            },
        )
    }
    if (showOverridePicker) {
        AppPickerDialog(
            currentApps = globalOverrideApps,
            onDismiss = { showOverridePicker = false },
            onConfirm = {
                vm.saveGrantModeOverrideApps(it)
                showOverridePicker = false
            },
        )
    }
    appAction?.let { target ->
        val currentGrantMode = profileMap[target.appId]?.grantMode ?: settings.usageGuardDefaultGrantMode
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        LiquidGlassModalBottomSheet(onDismissRequest = { appAction = null }, sheetState = sheetState) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(appInfoMap[target.appId]?.name ?: target.appId, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (target.scope != UsageGuardActionScope.Whitelist) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_strict_mode),
                            selected = currentGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT,
                            onClick = {
                                vm.moveSelectedAppToGrantMode(target.appId, UsageGuardPolicy.GRANT_MODE_STRICT)
                                appAction = null
                            },
                        )
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_standard_mode),
                            selected = currentGrantMode == UsageGuardPolicy.GRANT_MODE_RESUMABLE,
                            onClick = {
                                vm.moveSelectedAppToGrantMode(target.appId, UsageGuardPolicy.GRANT_MODE_RESUMABLE)
                                appAction = null
                            },
                        )
                    }
                }
                TextButton(
                    onClick = {
                        when (target.scope) {
                            UsageGuardActionScope.Selected -> vm.saveSelectedTargets(selectedTargetApps - target.appId)
                            UsageGuardActionScope.Whitelist -> vm.saveWhitelist(whitelistApps - target.appId)
                            UsageGuardActionScope.Override -> vm.clearAppGrantModeOverride(target.appId)
                        }
                        appAction = null
                    },
                ) {
                    Text(
                        when (target.scope) {
                            UsageGuardActionScope.Selected -> pageResources.getString(R.string.i18n_pages_remove_from_controlled_apps)
                            UsageGuardActionScope.Whitelist -> pageResources.getString(R.string.i18n_pages_remove_from_allowlist)
                            UsageGuardActionScope.Override -> pageResources.getString(R.string.i18n_pages_remove_mode_override)
                        },
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
        modifier = Modifier.fillMaxWidth().itemPadding(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        trailing()
    }
}

@Composable
private fun CompactInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun PreferenceBlock(
    title: String,
    supporting: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun SelectedAppModeBoard(
    title: String,
    subtitle: String,
    appIds: List<String>,
    appInfoMap: Map<String, AppInfo>,
    onBoardBoundsChanged: (Rect) -> Unit,
    onAppClick: (String) -> Unit,
    onDragStart: (String) -> Unit,
    onDragEnd: (String, Offset) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    Column(
        modifier = Modifier.onGloballyPositioned { coordinates ->
            onBoardBoundsChanged(coordinates.boundsInWindow())
        },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (appIds.isEmpty()) {
            Text(pageResources.getString(R.string.i18n_pages_no_apps_in_this_column), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                appIds.forEach { appId ->
                    DraggableAppIcon(
                        appId = appId,
                        appName = appInfoMap[appId]?.name ?: appId,
                        onClick = { onAppClick(appId) },
                        onDragStart = { onDragStart(appId) },
                        onDrop = { onDragEnd(appId, it) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconAppFlow(
    appIds: List<String>,
    appInfoMap: Map<String, AppInfo>,
    emptyText: String,
    onAppClick: (String) -> Unit,
) {
    if (appIds.isEmpty()) {
        Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            appIds.forEach { appId ->
                Column(
                    modifier = Modifier.width(72.dp).clickable { onAppClick(appId) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        AppIcon(appId = appId, modifier = Modifier.size(48.dp))
                    }
                    Text(
                        text = appInfoMap[appId]?.name ?: appId,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DraggableAppIcon(
    appId: String,
    appName: String,
    onClick: () -> Unit,
    onDragStart: () -> Unit,
    onDrop: (Offset) -> Unit,
) {
    var dragOffset by remember(appId) { mutableStateOf(Offset.Zero) }
    var originInWindow by remember(appId) { mutableStateOf(Offset.Zero) }
    var tileSize by remember(appId) { mutableStateOf(IntSize.Zero) }
    Column(
        modifier = Modifier
            .width(72.dp)
            .pointerInput(appId) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart() },
                    onDragEnd = {
                        val center = Offset(tileSize.width / 2f, tileSize.height / 2f)
                        onDrop(originInWindow + dragOffset + center)
                        dragOffset = Offset.Zero
                    },
                    onDragCancel = { dragOffset = Offset.Zero },
                ) { _, dragAmount ->
                    dragOffset += dragAmount
                }
            }
            .clickable(onClick = onClick)
            .onGloballyPositioned { coordinates ->
                originInWindow = coordinates.positionInWindow()
                tileSize = coordinates.size
            }
            .graphicsLayer {
                translationX = dragOffset.x
                translationY = dragOffset.y
            }
            .zIndex(if (dragOffset != Offset.Zero) 1f else 0f),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
            AppIcon(appId = appId, modifier = Modifier.size(48.dp))
        }
        Text(appName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HistoryRow(record: UsageGuardRecord, appName: String) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val requestedAt = remember(record.requestedAt) {
        Instant.ofEpochMilli(record.requestedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(appName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                requestedAt.format(usageGuardTimeFormatter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(record.tagNames.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Text(record.reasonText, style = MaterialTheme.typography.bodyMedium)
        Text(
            pageResources.getString(R.string.i18n_pages_requested_min_used, record.requestedDurationMinutes.toString(), UsageGuardReviewPolicy.formatUsedDuration(UsageGuardReviewPolicy.effectiveUsedSeconds(record))),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(record.endStateText(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun UsageGuardRecord.endStateText(): String {
    return when (endReason) {
        UsageGuardRecord.END_REASON_ACTIVE -> pagesText(R.string.i18n_pages_in_progress)
        UsageGuardRecord.END_REASON_EXPIRED -> pagesText(R.string.i18n_pages_expired)
        UsageGuardRecord.END_REASON_LEFT_APP -> pagesText(R.string.i18n_pages_ended_on_leaving_app)
        UsageGuardRecord.END_REASON_REPLACED -> pagesText(R.string.i18n_pages_replaced_by_a_new_request)
        UsageGuardRecord.END_REASON_HOME_BUTTON -> pagesText(R.string.i18n_pages_returned_to_home)
        UsageGuardRecord.END_REASON_USER_TERMINATED -> pagesText(R.string.i18n_pages_ended_manually)
        else -> pagesText(R.string.i18n_pages_unknown_status)
    }
}
