package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import android.webkit.URLUtil
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.MutableStateFlow
import io.github.wskeei.swipegap.util.openUri
import io.github.wskeei.swipegap.util.throttle

@Composable
fun TextDialog(
    textFlow: MutableStateFlow<String?>
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val text = textFlow.collectAsState().value
    if (text != null) {
        val isUri = remember(text) { URLUtil.isNetworkUrl(text) }
        val onDismissRequest = {
            textFlow.value = null
        }
        LiquidGlassAlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = if (isUri) pageResources.getString(R.string.i18n_pages_view_link) else pageResources.getString(R.string.i18n_pages_view_text))
            },
            text = {
                CopyTextCard(text = text)
            },
            confirmButton = {
                if (isUri) {
                    TextButton(onClick = throttle {
                        onDismissRequest()
                        openUri(text)
                    }) {
                        Text(text = pageResources.getString(R.string.i18n_pages_open_65fc81))
                    }
                } else {
                    TextButton(onClick = onDismissRequest) {
                        Text(text = pageResources.getString(R.string.i18n_pages_close))
                    }
                }
            },
        )
    }
}
