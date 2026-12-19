package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.throttle

@Composable
fun ManualAuthDialog(
    commandText: String,
    show: Boolean,
    onUpdateShow: (Boolean) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    if (show) {
        val mainVm = LocalMainViewModel.current
        LiquidGlassAlertDialog(
            onDismissRequest = { onUpdateShow(false) },
            title = { Text(text = pageResources.getString(R.string.i18n_pages_authorize_with_a_command)) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = pageResources.getString(R.string.i18n_pages_1_use_a_computer_with_adb))
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SelectionContainer(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .fillMaxWidth()
                        ) {
                            Text(
                                text = commandText,
                                modifier = Modifier
                                    .clip(MaterialTheme.shapes.extraSmall)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                                    .padding(8.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        PerfIcon(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clickable(onClick = throttle {
                                    copyText(commandText)
                                })
                                .padding(4.dp)
                                .size(20.dp),
                            imageVector = PerfIcon.ContentCopy,
                            tint = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.75f),
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        modifier = Modifier
                            .clickable(onClick = throttle {
                                onUpdateShow(false)
                                mainVm.openUrl(ProjectLinks.AUTHORIZATION)
                            }),
                        text = pageResources.getString(R.string.i18n_pages_authorization_failed_after_running_the_command),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateShow(false)
                }) {
                    Text(text = pageResources.getString(R.string.i18n_pages_close))
                }
            },
        )
    }
}