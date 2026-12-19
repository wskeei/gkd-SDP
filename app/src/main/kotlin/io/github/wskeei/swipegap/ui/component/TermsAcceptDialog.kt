package io.github.wskeei.swipegap.ui.component

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withLink
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.throttle


@Composable
fun TermsAcceptDialog() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val modifier = Modifier.fillMaxWidth()
    val stepDataList = remember {
        arrayOf(
            pageResources.getString(R.string.i18n_pages_terms_of_use_92ee99) to @Composable {
                val linkStyles = TextLinkStyles(
                    style = SpanStyle(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                )
                Text(
                    modifier = modifier,
                    text = buildAnnotatedString {
                        append(pageResources.getString(R.string.i18n_pages_welcome_to_to_continue_read_and, context.getString(R.string.app_name)))
                        withLink(
                            LinkAnnotation.Url(
                                ProjectLinks.TERMS,
                                linkStyles
                            )
                        ) {
                            append(pageResources.getString(R.string.i18n_pages_terms_of_use_0399ad))
                        }
                        append(pageResources.getString(R.string.i18n_pages_and))
                        withLink(
                            LinkAnnotation.Url(
                                ProjectLinks.PRIVACY,
                                linkStyles
                            )
                        ) {
                            append(pageResources.getString(R.string.i18n_pages_privacy_policy))
                        }
                        append(pageResources.getString(R.string.i18n_pages_label_e29023))
                    },
                )
            },
            pageResources.getString(R.string.i18n_pages_about_accessibility) to @Composable {
                Text(
                    modifier = modifier,
                    text = context.getString(R.string.a11y_desc),
                )
            }
        )
    }
    var step by rememberSaveable { mutableIntStateOf(0) }

    LiquidGlassAlertDialog(
        onDismissRequest = {},
        title = {
            Text(text = stepDataList[step].first)
        },
        text = stepDataList[step].second,
        confirmButton = {
            TextButton(onClick = throttle {
                if (step < stepDataList.size - 1) {
                    step++
                } else {
                    mainVm.termsAcceptedFlow.value = true
                }
            }) {
                Text(text = pageResources.getString(R.string.i18n_pages_agree))
            }
        },
        dismissButton = {
            TextButton(onClick = throttle {
                context.finish()
            }) {
                Text(text = pageResources.getString(R.string.i18n_pages_decline))
            }
        }
    )
}