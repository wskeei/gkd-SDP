package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.pagesText

import android.webkit.URLUtil
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlin.coroutines.resume


class InputSubsLinkOption {
    private val showFlow = MutableStateFlow(false)
    private val valueFlow = MutableStateFlow("")
    private val initValueFlow = MutableStateFlow("")
    private var continuation: CancellableContinuation<String?>? = null

    private fun resume(value: String?) {
        showFlow.value = false
        valueFlow.value = ""
        initValueFlow.value = ""
        if (continuation?.isActive == true) {
            continuation?.resume(value)
        }
        continuation = null
    }

    private fun submit() {
        val value = valueFlow.value
        if (!URLUtil.isNetworkUrl(value)) {
            toast(pagesText(R.string.i18n_pages_invalid_link))
            return
        }
        val initValue = initValueFlow.value
        if (initValue.isNotEmpty() && initValue == value) {
            toast(pagesText(R.string.i18n_pages_no_changes))
            resume(null)
            return
        }
        if (subsItemsFlow.value.any { it.updateUrl == value }) {
            toast(pagesText(R.string.i18n_pages_a_subscription_already_uses_this_link))
            return
        }
        resume(value)
    }

    private fun cancel() = resume(null)

    suspend fun getResult(initValue: String = ""): String? {
        initValueFlow.value = initValue
        valueFlow.value = initValue
        showFlow.value = true
        return suspendCancellableCoroutine {
            continuation = it
        }
    }

    @Composable
    fun ContentDialog() {
        val pageResources = androidx.compose.ui.platform.LocalResources.current
        val show by showFlow.collectAsState()
        if (show) {
            val mainVm = LocalMainViewModel.current
            val value by valueFlow.collectAsState()
            val initValue by initValueFlow.collectAsState()
            LiquidGlassAlertDialog(
                properties = DialogProperties(dismissOnClickOutside = false),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = if (initValue.isNotEmpty()) pageResources.getString(R.string.i18n_pages_edit_subscription) else pageResources.getString(R.string.i18n_pages_add_subscription))
                        PerfIconButton(
                            imageVector = PerfIcon.HelpOutline,
                            contentDescription = pageResources.getString(R.string.i18n_pages_subscription_help),
                            onClick = throttle {
                                cancel()
                                mainVm.openUrl(ProjectLinks.SUBSCRIPTIONS)
                            })
                    }
                },
                text = {
                    LiquidGlassTextField(
                        value = value,
                        onValueChange = {
                            valueFlow.value = it.trim()
                        },
                        singleLine = false,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .autoFocus(),
                        placeholder = {
                            Text(text = pageResources.getString(R.string.i18n_pages_enter_subscription_link))
                        },
                        isError = value.isNotEmpty() && !URLUtil.isNetworkUrl(value),
                    )
                },
                onDismissRequest = {
                    cancel()
                },
                confirmButton = {
                    TextButton(
                        enabled = value.isNotEmpty(),
                        onClick = throttle(fn = {
                            submit()
                        }),
                    ) {
                        Text(text = pageResources.getString(R.string.i18n_pages_ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = ::cancel) {
                        Text(text = pageResources.getString(R.string.i18n_pages_cancel))
                    }
                },
            )
        }
    }
}
