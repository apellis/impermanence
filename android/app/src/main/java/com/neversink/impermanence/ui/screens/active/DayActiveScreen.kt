package com.neversink.impermanence.ui.screens.active

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.neversink.impermanence.R
import com.neversink.impermanence.domain.audio.BellPlayer
import com.neversink.impermanence.domain.timer.DaySchedule
import com.neversink.impermanence.model.Bell
import com.neversink.impermanence.model.BellCatalog
import com.neversink.impermanence.model.Day
import com.neversink.impermanence.service.SessionEngine
import com.neversink.impermanence.ui.components.BellHealthBanner
import com.neversink.impermanence.ui.components.HeadphonesIndicator
import com.neversink.impermanence.ui.components.PaperAction
import com.neversink.impermanence.ui.components.PaperLabel
import com.neversink.impermanence.ui.components.SegmentCard
import com.neversink.impermanence.ui.viewmodel.DayActiveViewModel
import com.neversink.impermanence.util.KeepScreenOn
import com.neversink.impermanence.util.LaunchedWhileStarted
import com.neversink.impermanence.util.TimeFormatting
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayActiveScreen(
    day: Day,
    loopDays: Boolean,
    keepScreenAwakeDuringDay: Boolean,
    use24HourClock: Boolean,
    onExit: () -> Unit,
    onManualBellChange: (Day) -> Unit = {}
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: DayActiveViewModel = viewModel(
        factory = DayActiveViewModel.provideFactory(application, day, loopDays)
    )
    // Collected only while the screen is visible, so the once-a-second refresh pauses when it isn't.
    var timerState by remember { mutableStateOf(viewModel.displayState.value) }
    LaunchedWhileStarted(viewModel) {
        viewModel.displayState.collect { timerState = it }
    }
    val endedExternally by viewModel.endedExternally.collectAsState()
    LaunchedEffect(endedExternally) {
        if (endedExternally) onExit()
    }
    var manualBell by remember(day.id) { mutableStateOf(day.manualBell) }
    var isManualBellMenuExpanded by remember { mutableStateOf(false) }

    fun updateManualBell(newBell: Bell) {
        manualBell = newBell
        onManualBellChange(day.copy(manualBell = newBell))
    }

    LaunchedEffect(loopDays) {
        viewModel.updateLoopDays(loopDays)
    }

    val activeSession = timerState.status != DaySchedule.Status.COMPLETE &&
        timerState.status != DaySchedule.Status.EMPTY
    KeepScreenOn(active = keepScreenAwakeDuringDay && activeSession)

    var showPast by rememberSaveable(day.id) { mutableStateOf(false) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(day.name, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onExit) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    HeadphonesIndicator()
                    TextButton(onClick = onExit) { Text(stringResource(R.string.end_day)) }
                }
            )
        },
        bottomBar = {
            Box {
                val description = stringResource(R.string.manual_bell_controls)
                PaperAction("Bell controls", { isManualBellMenuExpanded = true },
                    Modifier.semantics { contentDescription = description }, Icons.Outlined.Notifications, outlined = true)
                DropdownMenu(
                    expanded = isManualBellMenuExpanded,
                    onDismissRequest = { isManualBellMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ring_now)) },
                        onClick = {
                            BellPlayer.play(application, manualBell)
                            isManualBellMenuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.manual_bell_sound)) },
                        onClick = {},
                        enabled = false
                    )
                    BellCatalog.all.forEach { sound ->
                        val isSelected = sound.id == manualBell.soundId
                        DropdownMenuItem(
                            text = { Text(sound.name) },
                            onClick = {
                                updateManualBell(manualBell.copy(soundId = sound.id))
                            },
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null
                                    )
                                }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.manual_bell_chimes, manualBell.numRings)) },
                        onClick = {},
                        enabled = false
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.decrease_chimes)) },
                        onClick = {
                            updateManualBell(
                                manualBell.copy(numRings = (manualBell.numRings - 1).coerceIn(1, 12))
                            )
                        },
                        enabled = manualBell.numRings > 1,
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = null)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.increase_chimes)) },
                        onClick = {
                            updateManualBell(
                                manualBell.copy(numRings = (manualBell.numRings + 1).coerceIn(1, 12))
                            )
                        },
                        enabled = manualBell.numRings < 12,
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        }
                    )
                }
            }
        }
    ) { padding ->
        val displayDay = day.copy(manualBell = manualBell)
        val zone = ZoneId.systemDefault()
        // Times shown are the real instants of the occurrence being timed (DST-correct).
        val occurrenceWindows = timerState.occurrence?.segments
        // Changes only when the occurrence does, not on every second's refresh.
        val schedule = remember(occurrenceWindows, day.segments, day.startTimeSeconds, zone) {
            occurrenceWindows?.map { secondsOfDay(it.startMillis, zone) to secondsOfDay(it.endMillis, zone) }
                ?: displayDay.segmentSchedule()
        }
        // The planner also accounts for looping and bells already handled before a clock change.
        val nextWake by SessionEngine.nextWakeMillis.collectAsState()
        val nextBellText = nextWake?.let {
            val time = TimeFormatting.formattedTimeFromSeconds(secondsOfDay(it, zone), use24HourClock)
            val date = Instant.ofEpochMilli(it).atZone(zone).toLocalDate()
            val today = Instant.ofEpochMilli(SessionEngine.now()).atZone(zone).toLocalDate()
            when (date) {
                today -> time
                today.plusDays(1) -> "$time tomorrow"
                else -> "$time on $date"
            }
        }
        val current = timerState.segmentIndex
        val hidePast = current in 1 until day.segments.size && !showPast
        val first = if (hidePast) current else 0
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 20.dp)
        ) {
            item {
                ActiveSummary(timerState, nextBellText)
                BellHealthBanner(timing = true)
                HorizontalDivider(Modifier.padding(top = 14.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    PaperLabel("Schedule", Modifier.weight(1f).padding(vertical = 12.dp))
                    if (current in 1 until day.segments.size) {
                        TextButton(onClick = { showPast = !showPast }) {
                            Text(if (showPast) "Hide past" else "Show past")
                        }
                    }
                }
            }
            items(count = day.segments.size - first, key = { day.segments[it + first].id }) { offset ->
                val index = offset + first
                val segment = day.segments[index]
                val range = schedule[index]
                SegmentCard(
                    segment = segment,
                    startTimeSeconds = range.first,
                    endTimeSeconds = range.second,
                    bell = segment.resolvedBell(day.defaultBell),
                    use24HourClock = use24HourClock,
                    highlighted = index == current,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ActiveSummary(state: DaySchedule.DisplayState, nextBellText: String?) {
    val title = when (state.status) {
        DaySchedule.Status.ACTIVE -> state.segmentText.removePrefix("Now: ").ifBlank { "Untitled segment" }
        DaySchedule.Status.NOT_STARTED -> "Day queued"
        DaySchedule.Status.COMPLETE -> "Complete"
        DaySchedule.Status.EMPTY -> "Empty day"
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
        Text(title, style = MaterialTheme.typography.headlineLarge)
        if (state.status == DaySchedule.Status.ACTIVE) {
            val remaining = formatDuration(state.remainingSeconds)
            val elapsed = formatDuration(state.elapsedSeconds)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val style = MaterialTheme.typography.displayMedium
                val limit = with(LocalDensity.current) { (maxWidth / 4.2f).toSp() }
                val size = if (style.fontSize.value > limit.value) limit else style.fontSize
                Text(remaining, style = style.copy(fontSize = size, lineHeight = size * 1.2f),
                    modifier = Modifier.semantics { contentDescription = "Remaining $remaining. Elapsed $elapsed." })
            }
            LinearProgressIndicator(
                progress = { state.elapsedSeconds.toFloat() / (state.elapsedSeconds + state.remainingSeconds).coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.outlineVariant
            )
        }
        if (nextBellText != null) {
            Text("Next bell at $nextBellText", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun secondsOfDay(epochMillis: Long, zone: ZoneId): Int =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime().toSecondOfDay()

private fun formatDuration(seconds: Long): String {
    val totalSeconds = seconds.coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
}
