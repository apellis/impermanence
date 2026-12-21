package com.neversink.impermanence.ui.screens.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.neversink.impermanence.model.Day
import com.neversink.impermanence.ui.components.BellHealthBanner
import com.neversink.impermanence.ui.components.PaperAction
import com.neversink.impermanence.ui.components.PaperLabel
import com.neversink.impermanence.ui.components.SegmentCard
import com.neversink.impermanence.ui.components.ThemeSwatch
import com.neversink.impermanence.util.TimeFormatting

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    day: Day,
    use24HourClock: Boolean,
    onEdit: () -> Unit,
    onStart: () -> Unit,
    onBack: () -> Unit
) {
    val schedule = remember(day) { day.segmentSchedule() }
    Scaffold(
        bottomBar = { PaperAction("Start or Resume Day", onStart, icon = Icons.Default.PlayArrow) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(day.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = onEdit, modifier = Modifier.semantics { contentDescription = "Edit" }) {
                        Text("Edit")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors()
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 24.dp)
        ) {
            item { DayInfo(day, use24HourClock) }
            itemsIndexed(day.segments, key = { _, segment -> segment.id }) { index, segment ->
                SegmentCard(
                    segment = segment,
                    startTimeSeconds = schedule[index].first,
                    endTimeSeconds = schedule[index].second,
                    bell = segment.resolvedBell(day.defaultBell),
                    use24HourClock = use24HourClock,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DayInfo(day: Day, use24HourClock: Boolean) {
    val (startSeconds, endSeconds) = day.startEndTimeSeconds
    val start = TimeFormatting.formattedTimeFromSeconds(startSeconds, use24HourClock)
    val end = TimeFormatting.formattedTimeFromSeconds(endSeconds, use24HourClock)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            ThemeSwatch(day.theme)
            PaperLabel(day.theme.displayName, Modifier.padding(start = 8.dp))
        }
        Text("$start – $end", style = MaterialTheme.typography.headlineSmall)
        val count = day.segments.size
        val chimes = day.startBell.numRings
        val segments = if (count == 1) "1 segment" else "$count segments"
        val bells = if (chimes == 1) "1 chime" else "$chimes chimes"
        Text("$segments · Starts with $bells", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        BellHealthBanner()
        HorizontalDivider(Modifier.padding(top = 6.dp))
        PaperLabel("Schedule", Modifier.padding(vertical = 8.dp))
    }
}
