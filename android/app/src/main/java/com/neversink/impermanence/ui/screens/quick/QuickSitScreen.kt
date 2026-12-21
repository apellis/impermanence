package com.neversink.impermanence.ui.screens.quick

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.neversink.impermanence.domain.session.TimingSession
import com.neversink.impermanence.model.BellCatalog
import com.neversink.impermanence.service.SessionEngine
import com.neversink.impermanence.ui.components.BellHealthBanner
import com.neversink.impermanence.ui.components.HeadphonesIndicator
import com.neversink.impermanence.ui.components.PaperAction
import com.neversink.impermanence.ui.components.PaperLabel
import com.neversink.impermanence.util.LaunchedWhileStarted
import kotlin.math.ceil
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickSitScreen(
    onStarted: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val session by SessionEngine.session.collectAsState()
    val quickSit = session as? TimingSession.QuickSitSession
    val isRunning = quickSit != null

    var minutes by rememberSaveable { mutableStateOf(15) }
    var selectedBellId by rememberSaveable { mutableStateOf(BellCatalog.defaultSound.id) }
    var startChimes by rememberSaveable { mutableStateOf(1) }
    var endChimes by rememberSaveable { mutableStateOf(1) }
    var nowMillis by remember { mutableStateOf(SessionEngine.now()) }
    // The session id this screen started or resumed; when it goes away (end bell rang, or Stop in the
    // notification), the sit is over and the screen closes, like the iOS sheet.
    var ownSessionId by remember { mutableStateOf(quickSit?.sessionId) }

    LaunchedEffect(session) {
        val current = session as? TimingSession.QuickSitSession
        if (current != null) {
            ownSessionId = current.sessionId
        } else if (ownSessionId != null) {
            ownSessionId = null
            onClose()
        }
    }

    // Refresh once per displayed second, just after it changes, and only while the screen is visible.
    LaunchedWhileStarted(quickSit?.endMillis) {
        val end = quickSit?.endMillis ?: return@LaunchedWhileStarted
        while (true) {
            val now = SessionEngine.now()
            nowMillis = now
            val untilNextSecond = (end - now).mod(1_000L)
            delay(if (untilNextSecond == 0L) 1_000L else untilNextSecond + 5L)
        }
    }

    val totalSeconds = quickSit?.let { ((it.endMillis - it.startMillis) / 1000L).toInt() } ?: (minutes * 60)
    // Derived, so the screen recomposes only when the shown second changes.
    val secondsRemaining by remember(quickSit) {
        derivedStateOf {
            quickSit?.let { ceil((it.endMillis - nowMillis).coerceAtLeast(0L) / 1000.0).toInt() } ?: 0
        }
    }

    BackHandler(enabled = isRunning) {
        // Matches iOS: the sheet can't be closed while a sit is running; Cancel ends it.
    }

    fun stopTimer() {
        // Cancel keeps the screen open (iOS parity); only the sit ending on its own closes it.
        ownSessionId = null
        SessionEngine.end(context, SessionEngine.EndReason.QUICK_SIT_CANCELLED)
    }

    fun startTimer() {
        SessionEngine.startQuickSit(
            context = context,
            durationMillis = minutes * 60_000L,
            soundId = selectedBellId,
            startChimes = startChimes,
            endChimes = endChimes
        )
        onStarted()
    }

    val setupScroll = rememberScrollState()
    var expanded by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Quick Sit", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    if (!isRunning) {
                        IconButton(onClick = onClose) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Close")
                        }
                    }
                },
                actions = { HeadphonesIndicator() }
            )
        },
        bottomBar = {
            if (isRunning) PaperAction("Cancel", ::stopTimer, outlined = true)
            else PaperAction("Start", ::startTimer, icon = Icons.Default.PlayArrow)
        }
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize().padding(horizontal = 22.dp)) {
            if (isRunning) {
                val available = maxHeight
                Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = available),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    ProgressSection(totalSeconds, secondsRemaining, available)
                    BellHealthBanner(timing = true)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(setupScroll).padding(vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    DurationSection(minutes) { minutes = it.coerceIn(1, 180) }
                    Column {
                        HorizontalDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable(
                                onClickLabel = if (expanded) "Hide bell options" else "Change bell options"
                            ) { expanded = !expanded }.padding(vertical = 20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (LocalDensity.current.fontScale > 1.25f) {
                                Column(Modifier.weight(1f)) {
                                    Text(BellCatalog.soundFor(selectedBellId).name)
                                    Text("$startChimes at start · $endChimes at end",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Text(BellCatalog.soundFor(selectedBellId).name, Modifier.weight(1f))
                                Text("$startChimes at start · $endChimes at end",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null)
                        }
                        if (expanded) {
                            BellSection(selectedBellId, startChimes, endChimes,
                                onSelectedBellChange = { selectedBellId = it },
                                onStartChimesChange = { startChimes = it.coerceIn(1, 12) },
                                onEndChimesChange = { endChimes = it.coerceIn(1, 12) })
                        }
                        HorizontalDivider()
                    }
                    BellHealthBanner()
                }
            }
        }
    }
}

@Composable
private fun DurationSection(minutes: Int, onChange: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) { PaperLabel("Duration") }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        OutlinedIconButton(onClick = { onChange(minutes - 1) }, enabled = minutes > 1,
            modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Remove, "Subtract one minute")
        }
        Text("$minutes min", Modifier.weight(1f).semantics {
            customActions = listOf(
                CustomAccessibilityAction("Subtract 5 minutes") { onChange(minutes - 5); true },
                CustomAccessibilityAction("Add 5 minutes") { onChange(minutes + 5); true }
            )
        }, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        OutlinedIconButton(onClick = { onChange(minutes + 1) }, enabled = minutes < 180,
            modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Add, "Add one minute")
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = ((maxWidth - 32.dp) / 5).coerceAtLeast(48.dp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(5, 10, 15, 20, 30, 45, 60, 75, 90, 120, 150, 180)) { preset ->
                val chosen = minutes == preset
                val colors = MaterialTheme.colorScheme
                Button(
                    onClick = { onChange(preset) },
                    modifier = Modifier.widthIn(min = width).heightIn(min = 48.dp).semantics {
                        selected = chosen
                        contentDescription = "Set quick sit to $preset minutes"
                    },
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = if (chosen) ButtonDefaults.buttonColors()
                        else ButtonDefaults.buttonColors(colors.surfaceVariant, colors.onSurface)
                ) { Text(preset.toString()) }
            }
        }
    }
}

@Composable
private fun BellSection(
    selectedBellId: Int,
    startChimes: Int,
    endChimes: Int,
    onSelectedBellChange: (Int) -> Unit,
    onStartChimesChange: (Int) -> Unit,
    onEndChimesChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val bellOptions = BellCatalog.all
        if (bellOptions.size > 1) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(bellOptions.size) { index ->
                val sound = bellOptions[index]
                AssistChip(
                    onClick = { onSelectedBellChange(sound.id) },
                    modifier = Modifier.semantics { selected = selectedBellId == sound.id },
                    label = { Text(sound.name) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = if (selectedBellId == sound.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        labelColor = if (selectedBellId == sound.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
        ChimeCount("Start", startChimes, onStartChimesChange)
        ChimeCount("End", endChimes, onEndChimesChange)
    }
}

@Composable
private fun ChimeCount(label: String, count: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$label chimes: $count", modifier = Modifier.weight(1f))
        OutlinedButton(
            onClick = { onChange(count - 1) },
            enabled = count > 1,
            modifier = Modifier.semantics { contentDescription = "Decrease ${label.lowercase()} chimes" }
        ) { Text("−1") }
        OutlinedButton(
            onClick = { onChange(count + 1) },
            enabled = count < 12,
            modifier = Modifier.semantics { contentDescription = "Increase ${label.lowercase()} chimes" }
        ) { Text("+1") }
    }
}

@Composable
private fun ProgressSection(totalSeconds: Int, secondsRemaining: Int, availableHeight: Dp) {
    val progress = if (totalSeconds == 0) 0f else 1f - secondsRemaining.toFloat() / totalSeconds
    val diameter = (availableHeight - 20.dp).coerceIn(185.dp, 330.dp)
    BoxWithConstraints(
        Modifier.padding(vertical = 10.dp).widthIn(max = diameter).fillMaxWidth(0.92f).aspectRatio(1f),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(),
            strokeWidth = 3.dp, trackColor = MaterialTheme.colorScheme.outlineVariant)
        val size = with(LocalDensity.current) { (maxWidth * 0.145f).toSp() }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PaperLabel("Time remaining")
            Text(
                String.format(java.util.Locale.US, "%02d:%02d:%02d", secondsRemaining / 3600,
                    (secondsRemaining % 3600) / 60, secondsRemaining % 60),
                style = MaterialTheme.typography.displayMedium.copy(fontSize = size, lineHeight = size * 1.2f),
                maxLines = 1
            )
        }
    }
}
