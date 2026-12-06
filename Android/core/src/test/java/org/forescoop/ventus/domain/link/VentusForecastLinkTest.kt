package org.forescoop.ventus.domain.link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VentusForecastLinkTest {
    private fun spot(url: String?) = VentusForecastLink.parse(url)?.spotId

    @Test
    fun spotIdAndSlug() {
        assertEquals("208", spot("https://ventus.ar/forecast/208"))
        assertEquals("208", spot("https://www.ventus.ar/forecast/208-tarifa"))
        assertEquals("64141", spot("https://ventus-52c5b.web.app/forecast/64141/"))
        assertEquals("208", spot("https://VENTUS.AR/forecast/208?ref=share"))
    }

    @Test
    fun legacyAndDefault() {
        assertEquals("64141", spot("https://ventus-52c5b.web.app/forecast/bariloche-dina-huapi"))
        assertEquals("64141", spot("https://ventus.ar/forecast"))
        assertEquals("64141", spot("https://ventus.ar/forecast/"))
    }

    @Test
    fun rejectsOtherLinks() {
        assertNull(spot("https://example.com/forecast/208"))
        assertNull(spot("http://ventus.ar/forecast/208"))
        assertNull(spot("https://ventus.ar/account/login/"))
        assertNull(spot("https://ventus.ar/forecast/tarifa"))
        assertNull(spot("https://ventus.ar/forecast/208tarifa"))
        assertNull(spot("https://ventus.ar/forecast/12345678901"))
        assertNull(spot("not a url"))
        assertNull(spot(null))
    }

    @Test
    fun buildsShareLink() {
        assertEquals("https://ventus.ar/forecast/208", VentusForecastLink("208").url())
    }
}
