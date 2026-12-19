package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.util.throttle

@Composable
fun AuthCard(
    title: String,
    subtitle: String? = null,
    onAuthClick: () -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    Row(
        modifier = Modifier.itemPadding(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (subtitle!=null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(onClick = throttle(fn = onAuthClick)) {
            Text(text = pageResources.getString(R.string.i18n_pages_authorize))
        }
    }
}