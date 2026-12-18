package com.example.ui.screens.plan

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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.coach.CoachProfile
import com.example.data.coach.DietPreference
import com.example.data.local.entity.UserProfileEntity

internal fun DietPreference.labelResource(): Int = when (this) {
    DietPreference.VEGAN -> R.string.diet_vegan
    DietPreference.VEGETARIAN -> R.string.diet_vegetarian
    DietPreference.EGGETARIAN -> R.string.diet_eggetarian
    DietPreference.NON_VEGETARIAN -> R.string.diet_non_vegetarian
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DietChoices(selected: DietPreference, enabled: Boolean, onSelect: (DietPreference) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(DietPreference.VEGETARIAN, DietPreference.VEGAN, DietPreference.EGGETARIAN, DietPreference.NON_VEGETARIAN).forEach { diet ->
            FilterChip(selected == diet, { onSelect(diet) }, enabled = enabled,
                label = { Text(stringResource(diet.labelResource())) }, modifier = Modifier.testTag("diet_${diet.name}"))
        }
    }
}

@Composable
internal fun MealPreferencesDialog(profile: UserProfileEntity, saving: Boolean, onDismiss: () -> Unit,
    onSave: (DietPreference, List<String>, Boolean) -> Unit) {
    var diet by rememberSaveable { mutableStateOf(DietPreference.parse(profile.dietaryPreference).name) }
    var avoided by rememberSaveable { mutableStateOf(profile.avoidedFoods) }
    var suggest by rememberSaveable { mutableStateOf(profile.usesRecommendedPlan) }
    val validWords = remember(avoided) { runCatching { CoachProfile.validateAvoidedFoods(avoided) }.getOrNull() }

    Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 560.dp).fillMaxWidth(0.94f).heightIn(max = 560.dp), shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.meal_preferences), style = MaterialTheme.typography.headlineSmall)
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DietChoices(DietPreference.valueOf(diet), !saving) { diet = it.name }
                    OutlinedTextField(avoided, { avoided = it }, modifier = Modifier.fillMaxWidth().testTag("meal_avoided_foods"),
                        label = { Text(stringResource(R.string.foods_to_avoid)) },
                        supportingText = { Text(stringResource(if (validWords == null) R.string.avoid_food_limits else R.string.avoid_food_separator)) },
                        isError = validWords == null, enabled = !saving, maxLines = 4)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.suggest_meals_each_day), Modifier.weight(1f))
                        Switch(suggest, { suggest = it }, enabled = !saving, modifier = Modifier.testTag("meal_suggestions_switch"))
                    }
                    Text(stringResource(R.string.meal_avoidance_note), style = MaterialTheme.typography.bodySmall)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { validWords?.let { onSave(DietPreference.valueOf(diet), it, suggest) } },
                        enabled = !saving && validWords != null, modifier = Modifier.testTag("save_meal_preferences")) {
                        Text(stringResource(if (saving) R.string.saving else R.string.save))
                    }
                }
            }
        }
    }
}