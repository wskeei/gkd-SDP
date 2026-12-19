package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import android.Manifest
import android.app.AppOpsManagerHidden
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.permission.Manifest_permission_GET_APP_OPS_STATS
import io.github.wskeei.swipegap.permission.writeSecureSettingsState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.service.fixRestartAutomatorService
import io.github.wskeei.swipegap.shizuku.SafeAppOpsService
import io.github.wskeei.swipegap.shizuku.shizukuUsedFlow
import io.github.wskeei.swipegap.store.updateEnableAutomator
import io.github.wskeei.swipegap.ui.component.AnimatedBooleanContent
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.ManualAuthDialog
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.updateDialogOptions
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.cardHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.AutomatorModeOption
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.openA11ySettings
import io.github.wskeei.swipegap.util.shFolder
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Serializable
data object AuthA11yRoute : NavKey

@Composable
fun AuthA11yPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AuthA11yVm>()
    val showCopyDlg by vm.showCopyDlgFlow.collectAsState()
    val writeSecureSettings by writeSecureSettingsState.stateFlow.collectAsState()
    val a11yRunning by A11yService.isRunning.collectAsState()
    val automatorMode by mainVm.automatorModeFlow.collectAsState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LiquidGlassScaffold(modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection), topBar = {
        PerfTopAppBar(scrollBehavior = scrollBehavior, navigationIcon = {
            PerfIconButton(
                imageVector = PerfIcon.ArrowBack,
                onClick = {
                    mainVm.popPage()
                })
        }, title = {
            Text(text = pageResources.getString(R.string.i18n_pages_operating_mode))
        })
    }) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
        ) {
            Card(
                modifier = Modifier
                    .padding(horizontal = itemHorizontalPadding)
                    .fillMaxWidth(),
                onClick = throttle { mainVm.updateAutomatorMode(AutomatorModeOption.A11yMode) },
                colors = surfaceCardColors,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = automatorMode == AutomatorModeOption.A11yMode,
                        onClick = null,
                    )
                    Text(
                        modifier = Modifier.padding(start = 12.dp),
                        text = AutomatorModeOption.A11yMode.label,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Text(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding)
                        .padding(start = 4.dp),
                    text = pageResources.getString(R.string.i18n_pages_basic),
                    style = MaterialTheme.typography.titleSmall
                )
                TextListItem(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding)
                        .padding(start = 8.dp, top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    list = listOf(
                        pageResources.getString(R.string.i18n_pages_grant_accessibility_access),
                        pageResources.getString(R.string.i18n_pages_grant_access_again_if_accessibility_is)
                    ),
                )
                AnimatedBooleanContent(
                    targetState = writeSecureSettings || a11yRunning,
                    contentTrue = {
                        Text(
                            modifier = Modifier
                                .padding(horizontal = cardHorizontalPadding)
                                .padding(start = 8.dp, top = 4.dp),
                            text = pageResources.getString(R.string.i18n_pages_accessibility_access_is_already_granted),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    contentFalse = {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = cardHorizontalPadding),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = throttle { openA11ySettings() },
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_authorize_manually),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            Text(
                                modifier = Modifier
                                    .padding(bottom = 12.dp)
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .clickable(onClick = throttle {
                                        mainVm.openUrl(ProjectLinks.ACCESSIBILITY)
                                    })
                                    .padding(horizontal = 4.dp),
                                text = pageResources.getString(R.string.i18n_pages_cannot_enable_accessibility),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                )
                Text(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding)
                        .padding(start = 4.dp, top = 8.dp),
                    text = pageResources.getString(R.string.i18n_pages_enhanced),
                    style = MaterialTheme.typography.titleSmall,
                )
                TextListItem(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding)
                        .padding(start = 8.dp, top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    list = listOf(
                        pageResources.getString(R.string.i18n_pages_grant_permission_to_write_secure_settings),
                        pageResources.getString(R.string.i18n_pages_allow_swipegap_to_control_its_accessibility),
                    ),
                )
                AnimatedBooleanContent(
                    targetState = writeSecureSettings,
                    contentTrue = {
                        Text(
                            modifier = Modifier
                                .padding(horizontal = cardHorizontalPadding)
                                .padding(start = 8.dp, top = 4.dp),
                            text = pageResources.getString(R.string.i18n_pages_permission_to_write_secure_settings_is),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    contentFalse = {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = cardHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ShizukuAuthButton()
                            TextButton(onClick = { vm.showCopyDlgFlow.value = true }) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_authorize_with_a_command),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                        }
                    }
                )
                TextButton(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding),
                    onClick = throttle {
                        if (!writeSecureSettings) {
                            toast(pageResources.getString(R.string.i18n_pages_grant_first, writeSecureSettingsState.name))
                        }
                        mainVm.dialogFlow.updateDialogOptions(
                            title = pageResources.getString(R.string.i18n_pages_quick_restart),
                            text = pageResources.getString(R.string.i18n_pages_add_a_quick_settings_tile_n, META.appName)
                        )
                    }
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_quick_restart),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier
                    .padding(horizontal = itemHorizontalPadding)
                    .fillMaxWidth(),
                onClick = throttle { mainVm.updateAutomatorMode(AutomatorModeOption.AutomationMode) },
                colors = surfaceCardColors,
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = automatorMode == AutomatorModeOption.AutomationMode,
                        onClick = null,
                    )
                    Text(
                        modifier = Modifier.padding(start = 12.dp),
                        text = AutomatorModeOption.AutomationMode.label,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextListItem(
                    modifier = Modifier
                        .padding(horizontal = cardHorizontalPadding)
                        .padding(start = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    list = listOf(
                        pageResources.getString(R.string.i18n_pages_automation_driven_accessibility),
                        pageResources.getString(R.string.i18n_pages_avoids_screen_rendering_issues),
                        pageResources.getString(R.string.i18n_pages_other_apps_do_not_detect_it),
                        pageResources.getString(R.string.i18n_pages_some_apps_still_require_accessibility_mode),
                    ),
                )
                AnimatedBooleanContent(
                    targetState = shizukuUsedFlow.collectAsState().value,
                    contentTrue = {
                        Text(
                            modifier = Modifier
                                .padding(horizontal = cardHorizontalPadding)
                                .padding(start = 8.dp, top = 8.dp),
                            text = pageResources.getString(R.string.i18n_pages_connected_to_shizuku),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                    contentFalse = {
                        ShizukuAuthButton(
                            modifier = Modifier.padding(
                                start = cardHorizontalPadding
                            )
                        )
                    }
                )
                TextButton(
                    modifier = Modifier.padding(start = cardHorizontalPadding),
                    onClick = throttle {
                        mainVm.navigatePage(A11YScopeAppListRoute)
                    },
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_scoped_accessibility),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }

    ManualAuthDialog(
        commandText = gkdStartCommandText,
        show = showCopyDlg,
        onUpdateShow = {
            vm.showCopyDlgFlow.value = it
        },
    )
}

@Composable
private fun ShizukuAuthButton(
    modifier: Modifier = Modifier,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AuthA11yVm>()
    TextButton(
        modifier = modifier,
        onClick = throttle(vm.viewModelScope.launchAsFn(Dispatchers.IO) {
            mainVm.guardShizukuContext()
            if (writeSecureSettingsState.value) {
                toast(pageResources.getString(R.string.i18n_pages_permission_granted))
                updateEnableAutomator(true)
                fixRestartAutomatorService()
            }
        })
    ) {
        Text(
            text = pageResources.getString(R.string.i18n_pages_authorize_with_shizuku),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private val Int.appopsAllow get() = "appops set ${META.appId} ${AppOpsManagerHidden.opToName(this)} allow"
private val String.pmGrant get() = "pm grant ${META.appId} $this"

val gkdStartCommandText by lazy {
    val commandText = listOfNotNull(
        "set -euo pipefail",
        "echo '> start start.sh'",
        Manifest.permission.WRITE_SECURE_SETTINGS.pmGrant,
        Manifest_permission_GET_APP_OPS_STATS.pmGrant,
        if (AndroidTarget.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS.pmGrant else null,
        AppOpsManagerHidden.OP_POST_NOTIFICATION.appopsAllow,
        AppOpsManagerHidden.OP_SYSTEM_ALERT_WINDOW.appopsAllow,
        if (AndroidTarget.Q) AppOpsManagerHidden.OP_ACCESS_ACCESSIBILITY.appopsAllow else null,
        if (AndroidTarget.TIRAMISU) AppOpsManagerHidden.OP_ACCESS_RESTRICTED_SETTINGS.appopsAllow else null,
        if (AndroidTarget.UPSIDE_DOWN_CAKE) AppOpsManagerHidden.OP_FOREGROUND_SERVICE_SPECIAL_USE.appopsAllow else null,
        if (SafeAppOpsService.supportCreateA11yOverlay) AppOpsManagerHidden.OP_CREATE_ACCESSIBILITY_OVERLAY.appopsAllow else null,
        "sh ${shFolder.absolutePath}/expose.sh 1",
        "echo '> start.sh end'",
    ).joinToString("\n")
    val file = shFolder.resolve("start.sh")
    file.writeText(commandText)
    "adb shell sh ${file.absolutePath}"
}

@Composable
private fun TextListItem(
    list: List<String>,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
) {
    val lineHeightDp = LocalDensity.current.run { style.lineHeight.toDp() }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        list.forEach { text ->
            Row {
                Spacer(
                    modifier = Modifier
                        .padding(vertical = (lineHeightDp - 4.dp) / 2)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.tertiary)
                        .size(4.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = text, style = style)
            }
        }
    }
}
