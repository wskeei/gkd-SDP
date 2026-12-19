package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfSwitch

@Composable
internal fun TemplatePickerDialog(
    onDismiss: () -> Unit,
    onSelect: (TimeTemplate) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pageResources.getString(R.string.i18n_pages_choose_time_template)) },
        text = {
            LazyColumn {
                items(timeTemplates) { template ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(template) }
                            .padding(vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = template.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(pageResources.getString(R.string.i18n_pages_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BlockerLockSheet(
    title: String,
    description: String,
    currentLockEndTime: Long?,
    state: BlockerLockState,
    onDismiss: () -> Unit,
    onLock: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val durationOptions = listOf(
        480 to pageResources.getString(R.string.i18n_pages_8_hours),
        1440 to pageResources.getString(R.string.i18n_pages_1_day),
        4320 to pageResources.getString(R.string.i18n_pages_3_days)
    )

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (currentLockEndTime != null && currentLockEndTime > System.currentTimeMillis()) {
                val remaining = currentLockEndTime - System.currentTimeMillis()
                val remainingMinutes = (remaining / 60000).coerceAtLeast(0)
                Text(
                    text = pageResources.getString(R.string.i18n_pages_time_remaining, if (remainingMinutes >= 60) pageResources.getString(R.string.i18n_pages_h_min, (remainingMinutes / 60).toString(), (remainingMinutes % 60).toString()) else pageResources.getString(R.string.i18n_pages_min, remainingMinutes.toString())),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            } else {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            Text(
                text = pageResources.getString(R.string.i18n_pages_choose_duration),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                durationOptions.forEach { (minutes, label) ->
                    val isSelected = !state.isCustomLockDuration && state.selectedLockDuration == minutes
                    LiquidGlassChip(
                        label = label,
                        selected = isSelected,
                        onClick = {
                            state.isCustomLockDuration = false
                            state.selectedLockDuration = minutes
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { state.isCustomLockDuration = !state.isCustomLockDuration }
            ) {
                PerfSwitch(
                    checked = state.isCustomLockDuration,
                    onCheckedChange = { state.isCustomLockDuration = it }
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(pageResources.getString(R.string.i18n_pages_custom_duration), style = MaterialTheme.typography.bodyMedium)
            }

            if (state.isCustomLockDuration) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassTextField(
                        value = state.customLockDaysText,
                        onValueChange = { state.customLockDaysText = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    LiquidGlassTextField(
                        value = state.customLockHoursText,
                        onValueChange = { state.customLockHoursText = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassButton(
                onClick = onLock,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_confirm_lock))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
