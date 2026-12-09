package org.forescoop.ventus.data.model

import org.forescoop.ventus.core.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

class ForecastMoonCalendarTest {
    private val bariloche = SpotForecast(
        idSpot = "bariloche", spotName = "Bariloche", latitude = -41.13, longitude = -71.35,
        tz = "America/Argentina/Buenos_Aires"
    )

    private fun localNoon(year: Int, month: Int, day: Int): Date =
        Calendar.getInstance(TimeZone.getTimeZone("America/Argentina/Buenos_Aires")).apply {
            clear()
            set(year, month - 1, day, 12, 0)
        }.time

    @Test
    fun fullMoonIsReportedAsFull() {
        val info = ForecastMoonCalendar.info(bariloche, localNoon(2025, 1, 14))!!
        assertEquals("moonphase.full.moon", info.symbolName)
        assertEquals(R.string.moon_full, info.phaseNameResId)
        assertTrue(info.illumination > 0.95)
    }

    @Test
    fun newMoonIsReportedAsNew() {
        val info = ForecastMoonCalendar.info(bariloche, localNoon(2025, 1, 29))!!
        assertEquals("moonphase.new.moon", info.symbolName)
        assertTrue(info.illumination < 0.05)
    }

    @Test
    fun phaseAfterFullMoonIsWaning() {
        assertEquals("moonphase.waning.gibbous", ForecastMoonCalendar.info(bariloche, localNoon(2025, 1, 17))!!.symbolName)
        assertEquals("moonphase.last.quarter", ForecastMoonCalendar.info(bariloche, localNoon(2025, 1, 22))!!.symbolName)
        assertEquals("moonphase.waning.crescent", ForecastMoonCalendar.info(bariloche, localNoon(2025, 1, 26))!!.symbolName)
    }

    @Test
    fun phaseBeforeFullMoonIsWaxing() {
        assertEquals("moonphase.waxing.crescent", ForecastMoonCalendar.info(bariloche, localNoon(2025, 2, 2))!!.symbolName)
        assertEquals("moonphase.waxing.gibbous", ForecastMoonCalendar.info(bariloche, localNoon(2025, 2, 9))!!.symbolName)
    }

    @Test
    fun missingCoordinatesHaveNoMoonInfo() {
        assertEquals(null, ForecastMoonCalendar.info(SpotForecast(), localNoon(2025, 1, 14)))
    }
}
