package org.forescoop.ventus.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSettingsTest {
    private val defaults = RemoteSettings()

    @Test
    fun missingValuesKeepDefaults() {
        assertEquals(defaults, RemoteSettings.parse(emptyMap()))
        assertEquals("3", defaults.defaultModelId)
        assertEquals(setOf("100"), defaults.skippedModelIds)
        assertEquals(30 * 60_000L, defaults.freshnessMillis)
    }

    @Test
    fun validValuesOverrideDefaults() {
        val settings = RemoteSettings.parse(mapOf(
            RemoteSettings.KEY_MINIMUM_VERSION to """{"android":"0.2","ios":"1.1"}""",
            RemoteSettings.KEY_WINDGURU_API to """{"baseUrl":"https://api.example.com","client":"wgapp2","appVersion":"1.1.11"}""",
            RemoteSettings.KEY_FORECAST_MODELS to """{"skip":["100","101"],"default":"45","hidden":["69"]}""",
            RemoteSettings.KEY_FEATURES to """{"ventusMix":false}""",
            RemoteSettings.KEY_TUNING to """{"forecastFreshnessMinutes":15,"storedMaxAgeHours":12,"recentForecastsKept":10}""",
            RemoteSettings.KEY_LINKS to """{"help":"https://example.com/help","playStore":"https://example.com/store"}"""
        ))
        assertEquals("0.2", settings.minimumVersion)
        assertEquals("https://api.example.com/", settings.windguruBaseUrl)
        assertEquals("wgapp2", settings.windguruClient)
        assertEquals(setOf("100", "101"), settings.skippedModelIds)
        assertEquals("45", settings.defaultModelId)
        assertEquals(setOf("69"), settings.hiddenModelIds)
        assertFalse(settings.ventusMixEnabled)
        assertEquals(15, settings.forecastFreshnessMinutes)
        assertEquals(12, settings.storedMaxAgeHours)
        assertEquals(10, settings.recentForecastsKept)
        assertEquals("https://example.com/help", settings.helpUrl)
        assertEquals(defaults.modelsHelpUrl, settings.modelsHelpUrl)
        assertEquals("https://example.com/store", settings.storeUrl)
    }

    @Test
    fun appStoreLinkOnlyAcceptsTheAppStore() {
        val valid = RemoteSettings.parse(mapOf(RemoteSettings.KEY_LINKS to """{"appStore":"https://apps.apple.com/app/id123"}"""))
        assertEquals("https://apps.apple.com/app/id123", valid.appStoreUrl)
        listOf("https://example.com/app", "http://apps.apple.com/app/id1", "https://apps.apple.com.example.com/x").forEach { url ->
            val settings = RemoteSettings.parse(mapOf(RemoteSettings.KEY_LINKS to """{"appStore":"$url"}"""))
            assertEquals(url, defaults.appStoreUrl, settings.appStoreUrl)
        }
    }

    @Test
    fun websiteLinkMustBeHttpsWithoutCredentials() {
        assertEquals("https://ventus-52c5b.web.app", defaults.websiteUrl)
        val valid = RemoteSettings.parse(mapOf(RemoteSettings.KEY_LINKS to """{"website":"https://ventus.com.ar"}"""))
        assertEquals("https://ventus.com.ar", valid.websiteUrl)
        listOf("http://ventus.com.ar", "https://user:pass@ventus.com.ar", "javascript:alert(1)").forEach { url ->
            val settings = RemoteSettings.parse(mapOf(RemoteSettings.KEY_LINKS to """{"website":"$url"}"""))
            assertEquals(url, defaults.websiteUrl, settings.websiteUrl)
        }
    }

    @Test
    fun invalidValuesAreIgnored() {
        val settings = RemoteSettings.parse(mapOf(
            RemoteSettings.KEY_MINIMUM_VERSION to """{"android":"latest"}""",
            RemoteSettings.KEY_WINDGURU_API to """{"baseUrl":"http://insecure.example.com","client":"bad client"}""",
            RemoteSettings.KEY_FORECAST_MODELS to """{"skip":["abc"],"default":"","hidden":"69"}""",
            RemoteSettings.KEY_FEATURES to """{"ventusMix":"no"}""",
            RemoteSettings.KEY_TUNING to """{"forecastFreshnessMinutes":0,"storedMaxAgeHours":1000,"recentForecastsKept":2.5}""",
            RemoteSettings.KEY_LINKS to """{"help":"javascript:alert(1)"}""",
            RemoteSettings.KEY_MESSAGE_BANNER to "not json"
        ))
        assertEquals(defaults, settings)
    }

    @Test
    fun malformedUrlsKeepDefaults() {
        listOf("https:///", "https://example.com:bad/", "https://exa mple.com/", "https://", "ftp://example.com/").forEach { url ->
            val settings = RemoteSettings.parse(mapOf(
                RemoteSettings.KEY_WINDGURU_API to """{"baseUrl":"$url"}""",
                RemoteSettings.KEY_LINKS to """{"help":"$url","models":"$url","playStore":"$url"}""",
                RemoteSettings.KEY_MESSAGE_BANNER to """{"title":"Hi","link":"$url"}"""
            ))
            assertEquals(url, defaults.windguruBaseUrl, settings.windguruBaseUrl)
            assertEquals(url, defaults.helpUrl, settings.helpUrl)
            assertEquals(url, defaults.modelsHelpUrl, settings.modelsHelpUrl)
            assertEquals(url, defaults.storeUrl, settings.storeUrl)
            assertNull(url, settings.banner?.link)
        }
        assertEquals("https://example.com:8443/api/", RemoteSettings.parse(mapOf(
            RemoteSettings.KEY_WINDGURU_API to """{"baseUrl":"https://example.com:8443/api"}"""
        )).windguruBaseUrl)
    }

    @Test
    fun versionComparison() {
        assertEquals(0, RemoteSettings.compareVersions("1.1", "1.1.0"))
        assertTrue(RemoteSettings.compareVersions("1.10", "1.9") > 0)
        assertTrue(RemoteSettings.compareVersions("0.1", "0.2") < 0)
        val settings = RemoteSettings(minimumVersion = "0.2")
        assertTrue(settings.requiresUpdate("0.1"))
        assertFalse(settings.requiresUpdate("0.2"))
        assertFalse(defaults.requiresUpdate("0.1"))
    }

    @Test
    fun bannerTargeting() {
        val settings = RemoteSettings.parse(mapOf(RemoteSettings.KEY_MESSAGE_BANNER to
            """{"id":"wg-down","title":"Windguru is having problems","text":"Forecasts may be late.","link":"https://www.windguru.cz","severity":"warning","platforms":["android"],"minVersion":"0.1","maxVersion":"0.5"}"""))
        val banner = settings.bannerFor("0.3")
        assertNotNull(banner)
        assertEquals(RemoteBanner.Severity.WARNING, banner!!.severity)
        assertNull(settings.bannerFor("0.6"))
        assertNull(settings.bannerFor("0.0.9"))
        val iosOnly = RemoteSettings.parse(mapOf(RemoteSettings.KEY_MESSAGE_BANNER to """{"title":"Hi","platforms":["ios"]}"""))
        assertNull(iosOnly.bannerFor("0.3"))
        assertNull(RemoteSettings.parse(mapOf(RemoteSettings.KEY_MESSAGE_BANNER to """{"severity":"critical"}""")).banner)
    }

    @Test
    fun immediateValuesOnlyCopyBannerAndMinimumVersion() {
        val fetched = RemoteSettings(minimumVersion = "9.0", defaultModelId = "45")
        val merged = defaults.withImmediateValues(fetched)
        assertEquals("9.0", merged.minimumVersion)
        assertEquals("3", merged.defaultModelId)
    }
}
