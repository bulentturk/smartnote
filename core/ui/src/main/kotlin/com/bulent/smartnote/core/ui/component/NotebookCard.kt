package com.bulent.smartnote.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Kütüphane ızgarasındaki defter kartı. [onClick] verilmezse kart tıklanamaz (görüntüleme
 * amaçlı); kütüphane veriye bağlandığında (S4) tıklama davranışı da bağlanır.
 */
@Composable
fun NotebookCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
        ) {
            NotebookCardContent(title = title, subtitle = subtitle)
        }
    } else {
        Card(modifier = modifier.fillMaxWidth()) {
            NotebookCardContent(title = title, subtitle = subtitle)
        }
    }
}

@Composable
private fun NotebookCardContent(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            modifier = Modifier.padding(top = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
