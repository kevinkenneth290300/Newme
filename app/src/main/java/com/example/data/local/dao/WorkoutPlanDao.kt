package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.WorkoutPlanDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutPlanDao {
    @Query("SELECT * FROM workout_plan_day ORDER BY weekday, effectiveFrom")
    fun observeAll(): Flow<List<WorkoutPlanDayEntity>>

    @Query("SELECT * FROM workout_plan_day ORDER BY weekday, effectiveFrom")
    suspend fun getAll(): List<WorkoutPlanDayEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(row: WorkoutPlanDayEntity)
}