package org.forescoop.ventus.ui.dashboard

import org.forescoop.ventus.ui.R as UiR
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.test.platform.app.InstrumentationRegistry
import org.forescoop.ventus.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ForecastUnavailableTest {
    @get:Rule val compose = createComposeRule()
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun unitMenuSelectsTheChosenUnitDirectly() {
        var selected = ""
        compose.setContent {
            UnitMenu(listOf("knots", "m/s", "km/h"), { it }, { selected = it }, selected = "m/s") { open ->
                TextButton(onClick = open) { Text("Wind unit") }
            }
        }
        compose.onNodeWithText("Wind unit").performClick()
        compose.onNodeWithText("m/s").assertIsSelected()
        compose.onNodeWithText("km/h").performClick()
        compose.runOnIdle { assertEquals("km/h", selected) }
    }

    @Test
    fun emptyForecastOffersRetryAndSearch() {
        var retries = 0
        var searches = 0
        compose.setContent { ForecastUnavailable(onRetry = { retries++ }, onSearch = { searches++ }) }

        compose.onNodeWithText(context.getString(UiR.string.forecast_unavailable)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(UiR.string.retry)).performClick()
        compose.onNodeWithText(context.getString(UiR.string.search_placeholder)).performClick()
        compose.runOnIdle {
            assertEquals(1, retries)
            assertEquals(1, searches)
        }
    }

    @Test
    fun errorIncludesItsMessageAndRetryAction() {
        var retries = 0
        compose.setContent { ForecastUnavailable(message = "Network unavailable", onRetry = { retries++ }, onSearch = {}) }

        compose.onNodeWithText("Network unavailable").assertIsDisplayed()
        compose.onNodeWithText(context.getString(UiR.string.retry)).performClick()
        compose.runOnIdle { assertEquals(1, retries) }
    }
}
