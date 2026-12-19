package io.github.wskeei.swipegap.permission

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.localizedCoreText

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.MutableStateFlow
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.util.stopCoroutine

data class AuthReason(
    val text: () -> String,
    val confirm: ((Activity) -> Unit)? = null,
)

@Composable
fun AuthDialog(authReasonFlow: MutableStateFlow<AuthReason?>) {
    val authAction = authReasonFlow.collectAsState().value
    val context = LocalActivity.current as MainActivity
    if (authAction != null) {
        LiquidGlassAlertDialog(
            title = {
                Text(text = localizedCoreText(R.string.i18n_core_permission_request))
            },
            text = {
                Text(text = authAction.text())
            },
            onDismissRequest = { authReasonFlow.value = null },
            confirmButton = {
                TextButton(onClick = {
                    authReasonFlow.value = null
                    authAction.confirm?.invoke(context)
                }) {
                    Text(text = localizedCoreText(R.string.i18n_core_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { authReasonFlow.value = null }) {
                    Text(text = localizedCoreText(R.string.i18n_core_cancel))
                }
            }
        )
    }
}

sealed class PermissionResult {
    data object Granted : PermissionResult()
    data class Denied(val doNotAskAgain: Boolean) : PermissionResult()
}

suspend fun requiredPermission(
    context: MainActivity,
    permissionState: PermissionState
) {
    if (permissionState.updateAndGet()) return
    val result = permissionState.request?.invoke(context)
    if (result == null) {
        context.mainVm.authReasonFlow.value = permissionState.reason
        stopCoroutine()
    } else if (result is PermissionResult.Denied) {
        if (result.doNotAskAgain) {
            context.mainVm.authReasonFlow.value = permissionState.reason
        }
        stopCoroutine()
    }
}
