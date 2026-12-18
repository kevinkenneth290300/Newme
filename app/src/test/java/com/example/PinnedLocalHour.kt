package com.example

import org.junit.rules.ExternalResource
import java.time.LocalTime
import java.time.ZoneOffset
import java.util.TimeZone

internal class PinnedLocalHour(private val hour: Int) : ExternalResource() {
    private lateinit var previousZone: TimeZone

    init {
        require(hour in 0..23)
    }

    override fun before() {
        previousZone = TimeZone.getDefault()
        val utc = LocalTime.now(ZoneOffset.UTC)
        val offsetMinutes = Math.floorMod(hour * 60 - utc.hour * 60 - utc.minute + 720, 1440) - 720
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneOffset.ofTotalSeconds(offsetMinutes * 60)))
    }

    override fun after() {
        TimeZone.setDefault(previousZone)
    }
}