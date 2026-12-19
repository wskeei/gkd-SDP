package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.ui.component.CopyTextCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.EmptyText
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.noRippleClickable
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemVerticalPadding
import io.github.wskeei.swipegap.util.ISSUES_URL
import io.github.wskeei.swipegap.util.throttle


@Serializable
data object CrashReportRoute : NavKey

@Composable
fun CrashReportPage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<CrashReportVm>()
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = mainVm::popPage,
                    )
                },
                title = {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_crash_reports),
                        modifier = Modifier.noRippleClickable(onClick = throttle { scrollKey.intValue++ })
                    )
                },
            )
        },
        bottomBar = {
            if (vm.crashDataList.isNotEmpty()) {
                BottomAppBar {
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = throttle { mainVm.openUrl(ISSUES_URL) },
                    ) {
                        Text(text = pageResources.getString(R.string.i18n_pages_report_an_issue))
                    }
                    Spacer(modifier = Modifier.width(itemHorizontalPadding))
                    TextButton(
                        onClick = { mainVm.showShareLogDlgFlow.value = true },
                    ) {
                        Text(text = pageResources.getString(R.string.i18n_pages_export_logs))
                    }
                    Spacer(modifier = Modifier.width(itemHorizontalPadding))
                }
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .verticalScroll(scrollState)
                .fillMaxSize()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(itemVerticalPadding)
        ) {
            if (vm.crashDataList.isNotEmpty()) {
                vm.crashDataList.forEach { crashData ->
                    CopyTextCard(
                        text = crashData.stackTrace,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(EmptyHeight))
                EmptyText()
            }
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }
}
