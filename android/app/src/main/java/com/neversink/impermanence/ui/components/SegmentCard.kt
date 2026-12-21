package com.neversink.impermanence.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.neversink.impermanence.model.Bell
import com.neversink.impermanence.model.Day
import com.neversink.impermanence.util.TimeFormatting

@Composable
fun SegmentCard(
    segment: Day.Segment,
    startTimeSeconds: Int,
    endTimeSeconds: Int,
    bell: Bell,
    use24HourClock: Boolean,
    highlighted: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val name = segment.name.ifBlank { "Untitled segment" }
    val weight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal
    Row(
        modifier = modifier.clearAndSetSemantics {
            val range = timeRange(startTimeSeconds, endTimeSeconds, use24HourClock)
            val activeStatus = if (highlighted) "Now. " else ""
            contentDescription = "$activeStatus$name. $range. ${bell.numRings} chimes."
        }.padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(TimeFormatting.formattedTimeFromSeconds(startTimeSeconds, use24HourClock),
            Modifier.widthIn(min = 74.dp, max = 116.dp),
            color = if (highlighted) colors.primary else colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall, fontWeight = weight)
        Text(name, Modifier.weight(1f), color = if (highlighted) colors.primary else colors.onSurface,
            style = MaterialTheme.typography.bodyLarge, fontWeight = weight)
        if (highlighted) {
            Text("Now", color = colors.primary, style = MaterialTheme.typography.labelMedium)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bell.numRings > 1) Text(bell.numRings.toString(), Modifier.padding(end = 4.dp),
                    style = MaterialTheme.typography.bodySmall)
                Icon(Icons.Outlined.Notifications, null, Modifier.size(19.dp))
            }
        }
    }
}

private fun timeRange(startSeconds: Int, endSeconds: Int, use24: Boolean): String {
    val start = TimeFormatting.formattedTimeFromSeconds(startSeconds, use24)
    val end = TimeFormatting.formattedTimeFromSeconds(endSeconds, use24)
    return "$start – $end"
}
