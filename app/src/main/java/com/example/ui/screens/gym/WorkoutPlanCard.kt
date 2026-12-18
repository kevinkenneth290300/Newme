package com.example.ui.screens.gym

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entity.WorkoutPlanDayEntity
import com.example.data.workout.PlannedWorkout
import com.example.data.workout.WorkoutPlanRules
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun WorkoutPlanCard(week: Map<Int, PlannedWorkout>, latest: List<WorkoutPlanDayEntity>, target: Int,
    onSave: (Map<Int, PlannedWorkout?>) -> Unit) {
    var editing by rememberSaveable { mutableIntStateOf(0) }
    var preview by rememberSaveable { mutableStateOf(false) }
    val suggested = remember(target) { WorkoutPlanRules.suggestLayout(target) }
    Column(Modifier.fillMaxWidth().testTag("workout_week"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.filter_week), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (day in 1..7) {
                AssistChip(onClick = { editing = day }, modifier = Modifier.widthIn(min = 88.dp, max = 156.dp).heightIn(min = 60.dp).testTag("workout_day_$day"),
                    label = {
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(weekdayLabel(day, TextStyle.SHORT), style = MaterialTheme.typography.labelLarge)
                            Text(workoutLabel(week[day]), maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                    })
            }
        }
        if (latest.isEmpty()) TextButton(onClick = { preview = true }, enabled = suggested.isNotEmpty()) {
            Text(stringResource(R.string.workout_suggest_layout))
        }
    }
    if (editing in 1..7) key(editing) {
        val day = editing
        val initial = latest.firstOrNull { it.weekday == day }?.let(WorkoutPlanRules::asWorkout)
        var title by rememberSaveable { mutableStateOf(initial?.title.orEmpty()) }
        var rest by rememberSaveable { mutableStateOf(initial?.isRest == true) }
        WorkoutPlanDialog(stringResource(R.string.workout_edit_day, weekdayLabel(day, TextStyle.FULL)), { editing = 0 }, {
            if (initial != null) TextButton(onClick = { onSave(mapOf(day to null)); editing = 0 }) { Text(stringResource(R.string.workout_clear_day)) }
            TextButton(onClick = { onSave(mapOf(day to PlannedWorkout(title.trim(), rest))); editing = 0 },
                enabled = rest || title.trim().length in 1..80, modifier = Modifier.testTag("save_workout_day")) { Text(stringResource(R.string.save)) }
        }) {
            OutlinedTextField(title, { title = it.take(80) }, Modifier.fillMaxWidth().testTag("workout_plan_title"), enabled = !rest,
                label = { Text(stringResource(R.string.title)) }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.workout_rest_day), Modifier.weight(1f))
                Switch(rest, { rest = it }, modifier = Modifier.testTag("workout_rest_switch"))
            }
            if (latest.isNotEmpty()) Text(stringResource(R.string.workout_plan_effective_tomorrow), style = MaterialTheme.typography.bodySmall)
        }
    }
    if (preview) WorkoutPlanDialog(stringResource(R.string.workout_layout_preview), { preview = false }, {
        TextButton(onClick = { onSave(suggested); preview = false }, enabled = suggested.isNotEmpty()) { Text(stringResource(R.string.workout_apply_layout)) }
    }) {
        for ((day, workout) in suggested) Text(stringResource(R.string.workout_layout_line, weekdayLabel(day, TextStyle.FULL), workoutLabel(workout)))
    }
}

@Composable
private fun WorkoutPlanDialog(title: String, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth(0.94f).heightIn(max = 520.dp),
            shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
                    actions()
                }
            }
        }
    }
}

private fun weekdayLabel(day: Int, style: TextStyle): String = DayOfWeek.of(day).getDisplayName(style, Locale.getDefault())

@Composable
private fun workoutLabel(workout: PlannedWorkout?): String = when {
    workout == null -> stringResource(R.string.workout_unplanned)
    workout.isRest -> stringResource(R.string.workout_rest)
    else -> workout.title
}