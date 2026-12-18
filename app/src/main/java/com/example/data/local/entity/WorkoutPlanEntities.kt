package com.example.data.local.entity

import androidx.room.Entity

@Entity(tableName = "workout_plan_day", primaryKeys = ["weekday", "effectiveFrom"])
data class WorkoutPlanDayEntity(
    val weekday: Int,
    val effectiveFrom: String,
    val title: String,
    val isRest: Boolean
)