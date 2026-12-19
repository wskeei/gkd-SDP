package io.github.wskeei.swipegap.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.res.rememberAnimatedVectorPainter
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RotatingLoadingIcon
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.TextListDialog
import io.github.wskeei.swipegap.ui.component.TextMenu
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.titleItemPadding
import io.github.wskeei.swipegap.util.ISSUES_URL
import io.github.wskeei.swipegap.util.RELEASES_PAGE_URL
import io.github.wskeei.swipegap.util.REPOSITORY_URL
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.UpdateChannelOption
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.getShareApkFile
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.openUri
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Serializable
data object AboutRoute : NavKey

@Composable
fun AboutPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalActivity.current as MainActivity
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AboutVm>()
    val store by storeFlow.collectAsState()

    var showInfoDlg by vm.showInfoDlgFlow.asMutableState()
    if (showInfoDlg) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showInfoDlg = false },
            title = { Text(text = pageResources.getString(R.string.i18n_pages_version_information)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column {
                        Text(text = pageResources.getString(R.string.i18n_pages_build_channel))
                        val channelLabel = if (META.isGkdChannel) {
                            R.string.channel_direct
                        } else {
                            R.string.channel_play
                        }
                        Text(text = context.getString(channelLabel))
                    }
                    Column {
                        Text(text = pageResources.getString(R.string.i18n_pages_version_code))
                        Text(text = META.versionCode.toString())
                    }
                    Column {
                        Text(text = pageResources.getString(R.string.i18n_pages_version_name))
                        Text(text = META.versionName)
                    }
                    Column {
                        Text(text = pageResources.getString(R.string.i18n_pages_commit_history))
                        Text(
                            modifier = Modifier.clickable { openUri(META.commitUrl) },
                            text = META.tagName ?: META.commitId.substring(0, 16),
                            color = MaterialTheme.colorScheme.primary,
                            style = LocalTextStyle.current.copy(textDecoration = TextDecoration.Underline),
                        )
                    }
                    Column {
                        Text(text = pageResources.getString(R.string.i18n_pages_commit_time))
                        Text(text = META.commitTime.format("yyyy-MM-dd HH:mm:ss ZZ"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showInfoDlg = false
                }) {
                    Text(text = pageResources.getString(R.string.i18n_pages_close))
                }
            },
        )
    }
    var showShareAppDlg by vm.showShareAppDlgFlow.asMutableState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = {
                            mainVm.popPage()
                        },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_about)) },
                actions = {
                    PerfIconButton(
                        imageVector = PerfIcon.Share,
                        onClick = {
                            showShareAppDlg = true
                        },
                    )
                }
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AnimatedLogoIcon(
                    modifier = Modifier
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() },
                            onClick = throttle { toast(context.getString(R.string.app_motto)) }
                        )
                        .fillMaxWidth(0.33f)
                        .aspectRatio(1f)
                )
                Column(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.extraSmall)
                        .clickable(onClick = { showInfoDlg = true })
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(text = META.appName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = META.versionName,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }

            SettingItem(
                imageVector = null,
                title = pageResources.getString(R.string.i18n_pages_source_code),
                onClick = {
                    mainVm.openUrl(REPOSITORY_URL)
                },
            )
            SettingItem(
                imageVector = null,
                title = pageResources.getString(R.string.i18n_pages_user_guide),
                onClick = { mainVm.openUrl(ProjectLinks.GUIDE) },
            )
            SettingItem(
                imageVector = null,
                title = pageResources.getString(R.string.i18n_pages_terms_of_use),
                onClick = {
                    mainVm.openUrl(ProjectLinks.TERMS)
                },
            )
            SettingItem(
                imageVector = null,
                title = pageResources.getString(R.string.i18n_pages_privacy_policy),
                onClick = {
                    mainVm.openUrl(ProjectLinks.PRIVACY)
                },
            )

            Text(
                text = pageResources.getString(R.string.i18n_pages_feedback),
                modifier = Modifier.titleItemPadding(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Column(
                modifier = Modifier
                    .clickable(onClick = throttle(mainVm.viewModelScope.launchAsFn {
                        mainVm.dialogFlow.waitResult(
                            title = pageResources.getString(R.string.i18n_pages_before_sending_feedback),
                            textContent = {
                                Text(text = buildAnnotatedString {
                                    val highlightStyle = SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    append(pageResources.getString(R.string.i18n_pages_thanks_for_your_feedback))
                                    withStyle(style = highlightStyle) {
                                        append(pageResources.getString(R.string.i18n_pages_if_swipegap_is_not_working_as))
                                    }
                                    append("\n\n")
                                    append(pageResources.getString(R.string.i18n_pages_if_only_one_third_party_rule))
                                    withStyle(style = highlightStyle) {
                                        append(pageResources.getString(R.string.i18n_pages_hide_personal_information_such_as_account))
                                    }
                                    append(pageResources.getString(R.string.i18n_pages_nselect_continue_to_open_the_feedback))
                                })
                            },
                            confirmText = pageResources.getString(R.string.i18n_pages_continue),
                            dismissRequest = true,
                        )
                        mainVm.openUrl(ISSUES_URL)
                    }))
                    .fillMaxWidth()
                    .itemPadding()
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_report_an_issue),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            SettingItem(
                title = pageResources.getString(R.string.i18n_pages_export_logs),
                imageVector = PerfIcon.Share,
                onClick = {
                    mainVm.showShareLogDlgFlow.value = true
                }
            )
            if (mainVm.updateStatus != null) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_updates),
                    modifier = Modifier.titleItemPadding(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextMenu(
                    title = pageResources.getString(R.string.i18n_pages_update_channel),
                    option = UpdateChannelOption.objects.findOption(store.updateChannel)
                ) {
                    if (mainVm.updateStatus.checkUpdatingFlow.value) return@TextMenu
                    if (it.value == UpdateChannelOption.Beta.value) {
                        mainVm.viewModelScope.launchTry {
                            mainVm.dialogFlow.waitResult(
                                title = pageResources.getString(R.string.i18n_pages_release_channel),
                                text = pageResources.getString(R.string.i18n_pages_test_builds_update_frequently_but_may),
                            )
                            storeFlow.update { s -> s.copy(updateChannel = it.value) }
                        }
                    } else {
                        storeFlow.update { s -> s.copy(updateChannel = it.value) }
                    }
                }
                Row(
                    modifier = Modifier
                        .clickable(
                            onClick = throttle {
                                mainVm.updateStatus.checkUpdate(true)
                            }
                        )
                        .fillMaxWidth()
                        .itemPadding(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_check_for_updates),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    RotatingLoadingIcon(loading = mainVm.updateStatus.checkUpdatingFlow.collectAsState().value)
                }
            }
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }

    if (showShareAppDlg) {
        TextListDialog(
            onDismiss = { showShareAppDlg = false },
            textList = listOf(
                pageResources.getString(R.string.i18n_pages_share_to_another_app) to mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    if (!META.isGkdChannel) {
                        mainVm.dialogFlow.waitResult(
                            title = pageResources.getString(R.string.i18n_pages_share_apk),
                            textContent = { Text(text = exportPlayTipTemplate()) },
                            confirmText = pageResources.getString(R.string.i18n_pages_continue),
                        )
                    }
                    context.shareFile(getShareApkFile(), pageResources.getString(R.string.i18n_pages_share_installer))
                },
                pageResources.getString(R.string.i18n_pages_save_to_downloads) to mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    if (!META.isGkdChannel) {
                        mainVm.dialogFlow.waitResult(
                            title = pageResources.getString(R.string.i18n_pages_save_apk),
                            textContent = { Text(text = exportPlayTipTemplate()) },
                            confirmText = pageResources.getString(R.string.i18n_pages_continue),
                        )
                    }
                    context.saveFileToDownloads(getShareApkFile())
                },
                pageResources.getString(R.string.i18n_pages_swipegap_releases) to {
                    mainVm.openUrl(RELEASES_PAGE_URL)
                },
            )
        )
    }
}

@Composable
private fun exportPlayTipTemplate(): AnnotatedString {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    return buildAnnotatedString {
        append(pageResources.getString(R.string.i18n_pages_this_apk_requires_google_services_it))
        withLink(
            LinkAnnotation.Url(
                RELEASES_PAGE_URL,
                TextLinkStyles(
                    style = SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                )
            )
        ) {
            append(pageResources.getString(R.string.i18n_pages_download_a_compatible_build_from_swipegap))
        }
        append(pageResources.getString(R.string.i18n_pages_or_continue_below))
    }
}

@Composable
private fun AnimatedLogoIcon(
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalDarkTheme.current
    val colorRid = if (darkTheme) R.color.better_white else R.color.better_black
    var atEnd by remember { mutableStateOf(false) }
    val animation = AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_anim_logo)
    val painter = rememberAnimatedVectorPainter(
        animation,
        atEnd
    )
    LaunchedEffect(Unit) {
        while (isActive) {
            atEnd = !atEnd
            delay(animation.totalDuration.toLong())
        }
    }
    Icon(
        modifier = modifier,
        painter = painter,
        contentDescription = null,
        tint = colorResource(colorRid),
    )
}