package com.example.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.repository.TrendWindow
import com.example.data.repository.WeightPoint
import com.example.data.repository.WeightTrend
import com.example.data.repository.WeightTrends
import com.example.viewmodel.NewMeViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeightTrendCard(viewModel: NewMeViewModel) {
    val measurements by viewModel.bodyMeasurements.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val saving by viewModel.savingWeight.collectAsStateWithLifecycle()
    var windowName by rememberSaveable { mutableStateOf(TrendWindow.MONTH.name) }
    var logging by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now()
    val target = profile?.targetWeightKg
    val trend = remember(measurements, today, windowName, target) {
        WeightTrends.compute(measurements, today, TrendWindow.valueOf(windowName), target)
    }
    OutlinedCard(Modifier.fillMaxWidth().testTag("weight_trend")) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (measurements.isNotEmpty() || target != null) {
                Text(stringResource(R.string.weight_trend_title), style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TrendWindow.WEEK to R.string.trend_week, TrendWindow.MONTH to R.string.trend_month,
                        TrendWindow.QUARTER to R.string.trend_quarter).forEach { (window, label) ->
                        FilterChip(window == trend.window, { windowName = window.name }, label = { Text(stringResource(label)) },
                            modifier = Modifier.testTag("weight_window_${window.name}"))
                    }
                }
                trend.latest?.let { Text(stringResource(R.string.weight_latest, it.kg), Modifier.testTag("weight_latest")) }
                trend.changeKg?.let { Text(stringResource(R.string.weight_change, it), Modifier.testTag("weight_change")) }
                trend.weeklyRateKg?.let { Text(stringResource(R.string.weight_weekly_rate, it)) }
                trend.etaDate?.let { Text(stringResource(R.string.weight_eta, it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)))) }
                if (trend.points.size < 3) Text(stringResource(R.string.weight_trend_need_logs), style = MaterialTheme.typography.bodySmall)
                else WeightSparkline(trend)
            }
            TextButton(onClick = { logging = true }, modifier = Modifier.testTag("log_weight"), enabled = profile != null) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.log_weight))
            }
        }
    }
    if (logging) WeightLogDialog(saving, { logging = false }) { kg -> viewModel.logWeight(kg) { logging = false } }
}

@Composable
private fun WeightSparkline(trend: WeightTrend) {
    val lineColor = MaterialTheme.colorScheme.primary
    val meanColor = MaterialTheme.colorScheme.tertiary
    val description = stringResource(R.string.weight_trend_chart_description)
    val first = trend.points.first().date.toEpochDay()
    val span = (trend.points.last().date.toEpochDay() - first).coerceAtLeast(1)
    val lowest = trend.points.minOf { it.kg }
    val range = (trend.points.maxOf { it.kg } - lowest).coerceAtLeast(0.1f)
    Canvas(Modifier.fillMaxWidth().height(64.dp).padding(5.dp).semantics { contentDescription = description }) {
        fun position(point: WeightPoint) = Offset(
            (point.date.toEpochDay() - first).toFloat() / span * size.width,
            size.height * (1f - (point.kg - lowest) / range)
        )
        trend.movingAverage.zipWithNext().forEach { (start, end) -> drawLine(meanColor, position(start), position(end), strokeWidth = 2.dp.toPx()) }
        trend.points.zipWithNext().forEach { (start, end) -> drawLine(lineColor, position(start), position(end), strokeWidth = 2.dp.toPx()) }
        trend.points.forEach { drawCircle(lineColor, radius = 3.dp.toPx(), center = position(it)) }
    }
}

@Composable
internal fun WeightLogDialog(saving: Boolean, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    var value by rememberSaveable { mutableStateOf("") }
    val weight = value.trim().replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it in 30f..300f }
    Dialog(onDismissRequest = { if (!saving) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 480.dp).fillMaxWidth(0.94f), shape = AlertDialogDefaults.shape, color = AlertDialogDefaults.containerColor) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.log_weight), style = MaterialTheme.typography.headlineSmall)
                OutlinedTextField(value, { value = it }, Modifier.fillMaxWidth().testTag("weight_value"), enabled = !saving,
                    label = { Text(stringResource(R.string.weight_kg)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = value.isNotBlank() && weight == null,
                    supportingText = { if (value.isNotBlank() && weight == null) Text(stringResource(R.string.weight_invalid)) })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { weight?.let(onSave) }, enabled = !saving && weight != null, modifier = Modifier.testTag("save_weight")) {
                        Text(stringResource(if (saving) R.string.saving else R.string.save))
                    }
                }
            }
        }
    }
}