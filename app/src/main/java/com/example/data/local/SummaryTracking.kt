package com.example.data.local

import androidx.sqlite.db.SupportSQLiteDatabase

object SummaryTracking {
    private const val VERSION = 2

    fun install(db: SupportSQLiteDatabase, additionalTables: List<String> = emptyList()) {
        val tables = (listOf("daily_state", "daily_checklist", "meal_plans", "protein_logs", "water_logs", "sleep_logs",
            "workout_sessions", "activity_sessions", "cardio_logs", "daily_checkins", "reward_ledger", "routine_completions", "tracking_day_totals") + additionalTables).distinct()
        require(tables.all { it.matches(Regex("[a-z][a-z0-9_]*")) })
        val events = listOf("INSERT", "UPDATE", "DELETE")
        val expected = tables.flatMap { table -> events.map { event -> "summary_v${VERSION}_${table}_${event.lowercase()}" } }.toSet()
        val existing = db.query("SELECT name FROM sqlite_master WHERE type = 'trigger' AND name GLOB 'summary_*'").use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }
        if (existing == expected) return
        val ownsTransaction = !db.inTransaction()
        if (ownsTransaction) db.beginTransaction()
        try {
            existing.forEach { name -> db.execSQL("DROP TRIGGER `${name.replace("`", "``")}`") }
            for (table in tables) {
                for (event in events) {
                    val records = if (event == "UPDATE") listOf("OLD", "NEW") else listOf(if (event == "DELETE") "OLD" else "NEW")
                    val changes = records.joinToString(" ") { "INSERT INTO summary_dirty(date) SELECT $it.date WHERE NOT EXISTS(SELECT 1 FROM summary_dirty WHERE date = $it.date);" }
                    db.execSQL("CREATE TRIGGER summary_v${VERSION}_${table}_${event.lowercase()} AFTER $event ON `$table` BEGIN $changes END")
                }
            }
            if (ownsTransaction) db.setTransactionSuccessful()
        } finally {
            if (ownsTransaction) db.endTransaction()
        }
    }
}