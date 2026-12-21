package com.neversink.impermanence.ui.screens.days

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.neversink.impermanence.model.Day
import com.neversink.impermanence.ui.components.DayCard
import com.neversink.impermanence.ui.components.PaperAction
import com.neversink.impermanence.ui.components.PaperLabel
import com.neversink.impermanence.ui.components.deletedMessage
import com.neversink.impermanence.ui.components.showUndo
import com.neversink.impermanence.ui.components.undoTimeoutMillis
import com.neversink.impermanence.ui.viewmodel.AppUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaysScreen(
    uiState: AppUiState,
    onDaySelected: (String) -> Unit,
    onQuickSit: () -> Unit,
    onSettings: () -> Unit,
    onAddDay: () -> Unit,
    onDeleteDay: (String) -> Unit,
    onRestoreDay: (Day, Int) -> Unit,
    onMoveDay: (fromIndex: Int, toIndex: Int) -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoMillis = undoTimeoutMillis()
    // Deleting is immediate, with Undo for a few seconds instead of a confirmation (as on iOS).
    fun deleteWithUndo(day: Day, index: Int) {
        onDeleteDay(day.id)
        scope.launch {
            if (snackbarHostState.showUndo(deletedMessage(day.name, fallback = "Day deleted"), undoMillis)) {
                onRestoreDay(day, index)
            }
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    IconButton(onClick = onSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        bottomBar = {
            PaperAction("Quick Sit", onQuickSit, Modifier.semantics { contentDescription = "Quick Sit" }, Icons.Default.Timer)
        }
    ) { innerPadding ->
        val contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = innerPadding.calculateBottomPadding() + 12.dp,
            start = 22.dp,
            end = 22.dp
        )
        DaysList(
            onAddDay = onAddDay,
            isLoading = uiState.isLoading,
            days = uiState.days,
            use24HourClock = uiState.use24HourClock,
            contentPadding = contentPadding,
            onDaySelected = onDaySelected,
            onDeleteDay = ::deleteWithUndo,
            onMoveDay = onMoveDay
        )
    }
}


@Composable
private fun DaysList(
    onAddDay: () -> Unit,
    isLoading: Boolean,
    days: List<Day>,
    use24HourClock: Boolean,
    contentPadding: PaddingValues,
    onDaySelected: (String) -> Unit,
    onDeleteDay: (Day, Int) -> Unit,
    onMoveDay: (fromIndex: Int, toIndex: Int) -> Unit
) {
    LazyColumn(modifier = Modifier.padding(contentPadding).fillMaxSize()) {
        item {
            Text("Days", style = MaterialTheme.typography.headlineLarge)
            PaperLabel("Retreat schedules", Modifier.padding(top = 36.dp, bottom = 12.dp))
        }
        if (!isLoading && days.isEmpty()) {
            item { Text("No days yet. Tap New Day to begin.", Modifier.padding(vertical = 16.dp)) }
        }
        itemsIndexed(days, key = { _, day -> day.id }) { index, day ->
            DayCard(
                day = day,
                index = index,
                lastIndex = days.lastIndex,
                use24HourClock = use24HourClock,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onDaySelected(day.id) },
                onMoveUp = { if (index > 0) onMoveDay(index, index - 1) },
                onMoveDown = { if (index < days.lastIndex) onMoveDay(index, index + 1) },
                onDelete = { onDeleteDay(day, index) }
            )
            HorizontalDivider()
        }
        item {
            TextButton(onClick = onAddDay, modifier = Modifier.semantics { contentDescription = "New Day" }) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("New Day")
            }
        }
    }
}
