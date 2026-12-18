package com.example.ui.screens.system

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.entity.UserProfileEntity

@Composable
internal fun EditProfileDialog(
    profile: UserProfileEntity,
    onSave: (UserProfileEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(profile.name) }
    var calories by rememberSaveable { mutableStateOf(profile.calorieTarget.toString()) }
    var protein by rememberSaveable { mutableStateOf(profile.proteinTargetGrams.toString()) }
    var water by rememberSaveable { mutableStateOf(profile.waterTargetLiters.toString()) }
    var sleep by rememberSaveable { mutableStateOf(profile.sleepTargetHours.toString()) }
    var workouts by rememberSaveable { mutableStateOf(profile.weeklyWorkoutsTarget.toString()) }
    var goal by rememberSaveable { mutableStateOf(profile.goalDescription) }
    val calorieTarget = calories.trim().toIntOrNull()?.takeIf { it in 1200..5000 }
    val proteinTarget = protein.trim().toIntOrNull()?.takeIf { it in 20..400 }
    val waterTarget = water.decimal()?.takeIf { it in 0.5f..10f }
    val sleepTarget = sleep.decimal()?.takeIf { it in 3f..14f }
    val workoutTarget = workouts.trim().toIntOrNull()?.takeIf { it in 0..7 }
    val canSave = calorieTarget != null && proteinTarget != null && waterTarget != null && sleepTarget != null && workoutTarget != null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth(0.94f).heightIn(max = 560.dp),
            shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.profile_targets_title), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text(stringResource(R.string.your_name)) })
                    TargetInput(calories, { calories = it }, R.string.calories_kcal, R.string.target_calories_invalid, calorieTarget == null,
                        modifier = Modifier.testTag("calorie_target_value"), helper = R.string.target_calorie_note)
                    TargetInput(protein, { protein = it }, R.string.target_protein_label, R.string.target_protein_invalid, proteinTarget == null)
                    TargetInput(water, { water = it }, R.string.target_water_label, R.string.target_water_invalid, waterTarget == null, decimal = true)
                    TargetInput(sleep, { sleep = it }, R.string.target_sleep_label, R.string.target_sleep_invalid, sleepTarget == null, decimal = true)
                    TargetInput(workouts, { workouts = it }, R.string.target_workouts_label, R.string.target_workouts_invalid, workoutTarget == null)
                    OutlinedTextField(goal, { goal = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.target_goal_label)) })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    Button(enabled = canSave, modifier = Modifier.testTag("save_profile_targets"), onClick = {
                        if (calorieTarget != null && proteinTarget != null && waterTarget != null && sleepTarget != null && workoutTarget != null) {
                            onSave(profile.copy(name = name.trim(), calorieTarget = calorieTarget, proteinTargetGrams = proteinTarget,
                                waterTargetLiters = waterTarget, sleepTargetHours = sleepTarget, weeklyWorkoutsTarget = workoutTarget, goalDescription = goal))
                        }
                    }) { Text(stringResource(R.string.save_profile_targets)) }
                }
            }
        }
    }
}

private fun String.decimal(): Float? = trim().replace(',', '.').toFloatOrNull()

@Composable
private fun TargetInput(value: String, onChange: (String) -> Unit, label: Int, error: Int, invalid: Boolean,
    modifier: Modifier = Modifier, decimal: Boolean = false, helper: Int? = null) {
    val supporting = if (invalid) error else helper
    OutlinedTextField(value, onChange, modifier.fillMaxWidth(), singleLine = true,
        label = { Text(stringResource(label)) }, isError = invalid,
        supportingText = supporting?.let { resource -> { Text(stringResource(resource)) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))
}
