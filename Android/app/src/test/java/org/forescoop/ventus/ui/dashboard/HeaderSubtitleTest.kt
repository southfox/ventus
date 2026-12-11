//
//  HeaderSubtitleTest.kt
//  Ventus
//

package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.data.model.SpotForecast
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderSubtitleTest {
    @Test
    fun builtInCityShowsItsCountry() {
        val forecast = SpotForecast(idSpot = "bariloche", spotName = "Bariloche", country = "Argentina", latitude = -41.1281, longitude = -71.348)
        assertEquals("Argentina", headerSubtitle(forecast))
    }

    @Test
    fun savedPlaceShowsItsDescriptionNotCoordinates() {
        val forecast = SpotForecast(idSpot = "-41.1000, -71.4000", spotName = "Playa Bonita", country = "Río Negro, Argentina", latitude = -41.1, longitude = -71.4)
        assertEquals("Río Negro, Argentina", headerSubtitle(forecast))
    }

    @Test
    fun mapPointWithoutPlaceInfoShowsCoordinates() {
        val forecast = SpotForecast(idSpot = "-41.1000, -71.4000", latitude = -41.1, longitude = -71.4)
        val text = headerSubtitle(forecast)
        assertTrue(text, text.contains("41") && text.contains("71"))
    }

    @Test
    fun namedSpotWithoutPlaceInfoHasNoSubtitle() {
        assertEquals("", headerSubtitle(SpotForecast(idSpot = "somewhere", spotName = "Somewhere", latitude = 1.0, longitude = 2.0)))
    }
}
