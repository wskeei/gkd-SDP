package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.util.throttle

@Composable
inline fun MenuGroupCard(inTop: Boolean = false, title: String, content: @Composable () -> Unit) {
    Text(
        text = title,
        modifier = Modifier
            .padding(MenuDefaults.DropdownMenuItemContentPadding)
            .padding(top = if (inTop) 0.dp else 8.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    content()
}

@Composable
fun MenuItemCheckbox(
    text: String,
    checked: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val actualOnClick = throttle(onClick)
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
            )
        },
        trailingIcon = {
            PerfCheckbox(
                checked = checked,
                onCheckedChange = { actualOnClick() },
                enabled = enabled,
            )
        },
        onClick = actualOnClick,
        enabled = enabled,
    )
}

@Composable
fun MenuItemCheckbox(
    text: String,
    stateFlow: MutableStateFlow<Boolean>,
    enabled: Boolean = true,
) = MenuItemCheckbox(
    text = text,
    checked = stateFlow.collectAsState().value,
    onClick = { stateFlow.update { !it } },
    enabled = enabled,
)

@Composable
fun MenuItemRadioButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val actualOnClick = throttle(onClick)
    DropdownMenuItem(
        text = {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        },
        trailingIcon = {
            if (selected) {
                PerfIcon(
                    imageVector = PerfIcon.Check,
                    contentDescription = pageResources.getString(R.string.i18n_pages_selected_743aaf),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        },
        onClick = actualOnClick,
        enabled = enabled,
    )
}
