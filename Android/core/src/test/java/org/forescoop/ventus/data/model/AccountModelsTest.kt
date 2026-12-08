package org.forescoop.ventus.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountModelsTest {
    private val gson = Gson()

    @Test
    fun userParsesWindguruAccountFields() {
        val json = """
            {"id_user":7,"username":"rider","id_country":32,"wind_units":"knots","temp_units":"c",
             "wave_units":"m","pro":1,"no_ads":1,"view_hours_from":3,"view_hours_to":21,"temp_limit":12,
             "wind_rating_limits":[10,15.5],
             "colors":{"wind":[["calm",0.1,0.2,0.3],["strong",0.4,0.5,0.6,0.5],["bad",1]]}}
        """.trimIndent()
        val user = gson.fromJson(json, User::class.java)
        assertEquals(7, user.idUser)
        assertEquals("rider", user.username)
        assertEquals(32, user.idCountry)
        assertEquals("knots", user.windUnits)
        assertEquals("c", user.tempUnits)
        assertEquals("m", user.waveUnits)
        assertEquals(1, user.noAds)
        assertEquals(3, user.viewHoursFrom)
        assertEquals(21, user.viewHoursTo)
        assertEquals(12, user.tempLimit)
        assertEquals(listOf(10f, 15.5f), user.windRatingLimits)
        assertTrue(user.isPro)
        assertFalse(user.isAnonymous)
        assertEquals(
            listOf(
                CustomColor("calm", 1f, 0.1f, 0.2f, 0.3f),
                CustomColor("strong", 0.5f, 0.4f, 0.5f, 0.6f)
            ),
            user.customColors?.get("wind")
        )
    }

    @Test
    fun userDefaultsWhenFieldsAreMissing() {
        val user = gson.fromJson("{}", User::class.java)
        assertEquals(0, user.idUser)
        assertEquals(emptyList<Float>(), user.windRatingLimits)
        assertEquals(emptyMap<String, List<CustomColor>>(), user.customColors)
        assertFalse(user.isPro)
        assertTrue(user.isAnonymous)
        assertTrue(User(username = "").isAnonymous)
    }

    @Test
    fun customColorDefaults() {
        assertEquals(CustomColor(null, 1f, 0f, 0f, 0f), CustomColor())
    }

    @Test
    fun spotResultParsesArraysOfSpots() {
        val json = """{"count":1,"spots":[{"id_spot":"64141","spotname":"Bariloche","country":"Argentina","id_user":"9"}]}"""
        val result = gson.fromJson(json, SpotResult::class.java)
        assertEquals(1, result.count)
        val spot = result.spots.single()
        assertEquals("64141", spot.idSpot)
        assertEquals("Bariloche", spot.spotName)
        assertEquals("9", spot.idUser)
        assertEquals("Spot, 64141, Bariloche, Argentina, SpotOwner: 9", spot.toString())
    }

    @Test
    fun spotResultParsesCountryNameLabels() {
        val json = """{"count":2,"spots":{"64141":"Argentina - Bariloche","1":"No separator","2":"A - B - C"}}"""
        val result = gson.fromJson(json, SpotResult::class.java)
        assertEquals(2, result.count)
        val spot = result.spots.single()
        assertEquals("64141", spot.idSpot)
        assertEquals("Argentina", spot.country)
        assertEquals("Bariloche", spot.spotName)
        assertEquals("SpotResult: 2 spots, [$spot]", result.toString())
    }

    @Test
    fun spotResultWithoutSpots() {
        val result = gson.fromJson("{}", SpotResult::class.java)
        assertEquals(0, result.count)
        assertEquals(emptyList<SpotOwner>(), result.spots)
    }
}
