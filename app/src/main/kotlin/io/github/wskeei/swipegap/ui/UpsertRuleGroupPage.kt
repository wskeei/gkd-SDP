package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.getJson5Transformation
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.throttle

@Serializable
data class UpsertRuleGroupRoute(
    val subsId: Long,
    val groupKey: Int? = null,
    val appId: String? = null,
    val forward: Boolean = false,
) : NavKey

@Composable
fun UpsertRuleGroupPage(route: UpsertRuleGroupRoute) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val subsId = route.subsId
    val appId = route.appId
    val forward = route.forward

    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val vm = viewModel { UpsertRuleGroupVm(route) }
    val text by vm.textFlow.collectAsState()

    val checkIfSaveText = throttle(mainVm.viewModelScope.launchAsFn(Dispatchers.Default) {
        if (vm.hasTextChanged()) {
            context.justHideSoftInput()
            mainVm.dialogFlow.waitResult(
                title = pageResources.getString(R.string.i18n_pages_notice),
                text = pageResources.getString(R.string.i18n_pages_discard_your_unsaved_changes),
            )
        } else {
            context.hideSoftInput()
        }
        mainVm.popPage()
    })

    val onClickSave = throttle(vm.viewModelScope.launchAsFn(Dispatchers.Main) {
        withContext(Dispatchers.Default) { vm.saveRule() }
        context.hideSoftInput()
        if (forward) {
            if (appId == null) {
                mainVm.navigatePage(
                    SubsGlobalGroupListRoute(subsItemId = subsId),
                    replaced = true
                )
            } else {
                mainVm.navigatePage(
                    SubsAppGroupListRoute(
                        subsItemId = subsId,
                        vm.addAppId ?: appId
                    ),
                    replaced = true
                )
            }
        } else {
            mainVm.popPage()
        }
    })
    BackHandler(true, checkIfSaveText)
    LiquidGlassScaffold(modifier = Modifier, topBar = {
        PerfTopAppBar(
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = {
                PerfIconButton(imageVector = PerfIcon.ArrowBack, onClick = checkIfSaveText)
            },
            title = {
                Text(text = if (vm.isEdit) pageResources.getString(R.string.i18n_pages_edit_rule) else pageResources.getString(R.string.i18n_pages_add_rule))
            },
            actions = {
                PerfIconButton(
                    imageVector = PerfIcon.Save,
                    onClick = onClickSave,
                    enabled = text.isNotBlank()
                )
            }
        )
    }) { paddingValues ->
        val textColors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            errorIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        )
        Box(
            modifier = Modifier
                .scaffoldPadding(paddingValues)
                .fillMaxSize(),
        ) {
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyLarge) {
                val imeShowing by context.imePlayingFlow.collectAsState()
                val modifier = Modifier
                    .autoFocus()
                    .fillMaxSize()
                    .run {
                        if (imeShowing) {
                            this
                        } else {
                            imePadding()
                        }
                    }
                TextField(
                    value = text,
                    onValueChange = { vm.textFlow.value = it },
                    modifier = modifier,
                    shape = RectangleShape,
                    colors = textColors,
                    visualTransformation = getJson5Transformation(LocalDarkTheme.current),
                    placeholder = {
                        Text(text = if (vm.isApp) pageResources.getString(R.string.i18n_pages_enter_an_app_rule_n) else pageResources.getString(R.string.i18n_pages_enter_a_global_rule_n))
                    },
                )
            }
            if (text.isNotEmpty()) {
                Text(
                    text = text.length.toString(),
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopEnd)
                        .clip(MaterialTheme.shapes.extraSmall)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 2.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}

