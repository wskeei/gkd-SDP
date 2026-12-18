package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.util.Option
import io.github.wskeei.swipegap.util.OptionIcon
import io.github.wskeei.swipegap.util.OptionMenuLabel

@Composable
fun <T> TextMenu(
    modifier: Modifier = Modifier,
    title: String,
    option: Option<T>,
    onOptionChange: ((Option<T>) -> Unit),
) {
    var expanded by remember { mutableStateOf(false) }
    val glassPalette = LocalLiquidGlassPalette.current
    val glassA11y = LocalLiquidGlassAccessibility.current
    Row(
        modifier = Modifier
            .clickable {
                expanded = true
            }
            .fillMaxWidth().let {
                if (modifier == Modifier) {
                    it.itemPadding()
                } else {
                    it.then(modifier)
                }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = option.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PerfIcon(
                imageVector = PerfIcon.UnfoldMore,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = LiquidGlassShapes.Menu,
                containerColor = if (glassA11y.reduceTransparency) {
                    glassPalette.opaqueAccessibleFill
                } else {
                    glassPalette.regularTopFill
                },
            ) {
                option.options.forEach { otherOption ->
                    val selected = otherOption.value == option.value
                    DropdownMenuItem(
                        modifier = if (selected) {
                            Modifier.background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        } else {
                            Modifier
                        },
                        leadingIcon = if (otherOption is OptionIcon) ({
                            PerfIcon(
                                imageVector = otherOption.icon,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }) else null,
                        trailingIcon = if (selected) ({
                            PerfIcon(
                                imageVector = PerfIcon.Check,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }) else null,
                        text = {
                            val text = if (otherOption is OptionMenuLabel) {
                                otherOption.menuLabel
                            } else {
                                otherOption.label
                            }
                            Text(
                                text = text,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        onClick = {
                            expanded = false
                            if (otherOption != option) {
                                onOptionChange(otherOption)
                            }
                        },
                    )
                }
            }
        }
    }
}