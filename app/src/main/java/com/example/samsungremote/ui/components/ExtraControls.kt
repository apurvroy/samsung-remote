package com.example.samsungremote.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Key with a short text label, e.g. PRE. The caller sets its size. */
@Composable
fun PillKey(label: String, contentDescription: String, onPress: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    RemoteKey(
        onPress = onPress,
        contentDescription = contentDescription,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, maxLines = 1)
    }
}

/** One choice of a [SegmentedSwitch]. */
data class Segment<T>(val value: T, val label: String, val description: String = label)

/** A row of mutually exclusive choices; the selected one is filled. */
@Composable
fun <T> SegmentedSwitch(
    segments: List<Segment<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.height(40.dp), shape = RoundedCornerShape(20.dp), color = colors.surfaceContainer) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEach { segment ->
                val isSelected = segment.value == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(segment.value) })
                        .semantics { contentDescription = segment.description },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) colors.secondaryContainer else Color.Transparent,
                    contentColor = if (isSelected) colors.primary else colors.onSurfaceVariant,
                ) {
                    Box(Modifier.height(32.dp), contentAlignment = Alignment.Center) {
                        Text(segment.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}
