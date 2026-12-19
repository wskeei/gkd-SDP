package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.LiquidGlassContainer
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility

/**
 * Apple iOS 26 Liquid Glass capsule top-bar search field with leading search icon and animated
 * circular clear pill. Preserves the existing AppBarTextField signature for all callers.
 */
@Composable
fun AppBarTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val interactionSource = remember { MutableInteractionSource() }
    val a11y = LocalLiquidGlassAccessibility.current

    val mergedTextStyle = LocalTextStyle.current.merge(MaterialTheme.typography.bodyLarge)
        .merge(color = LocalContentColor.current)

    var textFieldValue by remember {
        mutableStateOf(TextFieldValue(value, TextRange(value.length)))
    }
    if (textFieldValue.text != value) {
        textFieldValue = textFieldValue.copy(text = value)
    }

    LiquidGlassContainer(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = CircleShape,
        variant = LiquidGlassPolicy.GlassVariant.Regular,
        opticalRole = LiquidGlassPolicy.OpticalSurfaceRole.TopBarChrome,
        elevation = 4.dp,
        borderWidth = 0.75.dp,
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PerfIcon(
                imageVector = PerfIcon.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = textFieldValue,
                    onValueChange = {
                        textFieldValue = it
                        onValueChange(it.text.replace("\n", ""))
                    },
                    // Apply caller modifier (e.g. Modifier.autoFocus()) directly to BasicTextField
                    modifier = modifier.fillMaxWidth(),
                    textStyle = mergedTextStyle,
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    interactionSource = interactionSource,
                    singleLine = true,
                )
            }
            AnimatedVisibility(
                visible = value.isNotEmpty(),
                enter = if (a11y.reduceMotion) fadeIn() else fadeIn() + scaleIn(initialScale = 0.75f),
                exit = if (a11y.reduceMotion) fadeOut() else fadeOut() + scaleOut(targetScale = 0.75f),
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f))
                        .clickable { onValueChange("") },
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Close,
                        contentDescription = pageResources.getString(R.string.i18n_pages_clear_search),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
    }
}
