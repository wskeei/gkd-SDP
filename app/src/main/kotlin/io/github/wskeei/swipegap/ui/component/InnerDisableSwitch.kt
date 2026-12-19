package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.throttle

@Composable
fun InnerDisableSwitch(
    modifier: Modifier = Modifier,
    valid: Boolean = true,
    isSelectedMode: Boolean = false,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val onClick = {
        if (valid) {
            mainVm.dialogFlow.updateDialogOptions(
                title = pageResources.getString(R.string.i18n_pages_built_in_exclusions),
                text = pageResources.getString(R.string.i18n_pages_this_rule_excludes_the_current_app),
            )
        } else {
            mainVm.dialogFlow.updateDialogOptions(
                title = pageResources.getString(R.string.i18n_pages_invalid_rule),
                text = pageResources.getString(R.string.i18n_pages_rule_contains_errors_and_cannot_be),
            )
        }
    }
    PerfSwitch(
        checked = false,
        enabled = false,
        onCheckedChange = null,
        modifier = modifier.semantics {
            stateDescription = pageResources.getString(R.string.i18n_pages_disabled)
        }
            .minimumInteractiveComponentSize().run {
                if (isSelectedMode) {
                    this
                } else {
                    clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Switch,
                        onClick = throttle(onClick),
                        onClickLabel = pageResources.getString(R.string.i18n_pages_why_this_rule_is_disabled),
                    )
                }
            }
    )
}
