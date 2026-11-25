package com.tomdunkley.dailypuzzles.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** A small pill-shaped, self-dismissing toast for in-game feedback (an illegal move,
 * an invalid word, etc). The rest of the app deliberately uses sharp 0.dp corners,
 * but this one floating element is intentionally pill-shaped so it reads as a
 * transient toast rather than permanent chrome.
 */
@Composable
fun FeedbackPill(message: String, modifier: Modifier = Modifier) {
    // A long message gets up to two centred lines; a fully round pill looks odd at
    // that height, so the corners soften when it wraps.
    var lineCount by remember(message) { mutableIntStateOf(1) }
    Surface(
        modifier = modifier,
        shape = if (lineCount > 1) RoundedCornerShape(16.dp) else RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.error,
        contentColor = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp,
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { lineCount = it.lineCount },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}
