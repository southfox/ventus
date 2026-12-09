package org.forescoop.ventus.domain.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VentusForecastLinkTest {
    private fun spot(url: String?) = VentusForecastLink.parse(url)?.spotId

    @Test
    fun cityLinks() {
        assertEquals("tarifa", spot("https://ventus.ar/forecast/tarifa"))
        assertEquals("tarifa", spot("https://www.ventus.ar/forecast/Tarifa/"))
        assertEquals("sao-paulo", spot("https://ventus-52c5b.web.app/forecast/sao-paulo/?ref=share"))
        assertEquals("paris", spot("https://ventus.ar/forecast/?city=paris"))
    }

    @Test
    fun coordinateLinksAndDefault() {
        assertEquals("-38.0055, -57.5426", spot("https://ventus.ar/forecast/?lat=-38.00551&lon=-57.54259"))
        assertEquals("bariloche", spot("https://ventus.ar/forecast"))
        assertEquals("bariloche", spot("https://ventus.ar/forecast/"))
    }

    @Test
    fun rejectsOtherLinks() {
        assertNull(spot("https://example.com/forecast/tarifa"))
        assertNull(spot("http://ventus.ar/forecast/tarifa"))
        assertNull(spot("https://ventus.ar/account/login/"))
        assertNull(spot("https://ventus.ar/forecast/64141"))
        assertNull(spot("https://ventus.ar/forecast/bariloche-dina-huapi"))
        assertNull(spot("https://ventus.ar/forecast/?lat=95&lon=10"))
        assertNull(spot(null))
    }

    @Test
    fun buildsShareLink() {
        assertEquals("https://ventus.ar/forecast/tarifa/", VentusForecastLink("tarifa").url())
        assertEquals("https://ventus.ar/forecast/?lat=-38.0055&lon=-57.5426", VentusForecastLink("-38.0055, -57.5426").url())
    }
}
