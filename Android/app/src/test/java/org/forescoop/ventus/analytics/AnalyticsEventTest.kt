package org.forescoop.ventus.analytics

import android.os.Bundle
import org.forescoop.ventus.ui.common.LambdaViewModelFactory
import androidx.lifecycle.ViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AnalyticsEventTest {
    private class Recorder : AnalyticsLogging {
        val events = mutableListOf<Pair<String, Bundle?>>()
        override fun logEvent(name: String, params: Bundle?) { events += name to params }
        override fun logScreenView(screenName: String) {}
        override fun log(message: String) {}
        override fun recordException(throwable: Throwable) {}
    }

    @Test
    fun eventsCarryTheirNamesAndParameters() {
        val recorder = Recorder()
        recorder.log(AnalyticsEvent.SpotSelected("64141"))
        recorder.log(AnalyticsEvent.ForecastLoadSucceeded("64141"))
        recorder.log(AnalyticsEvent.ForecastLoadFailed("64141", "timeout"))
        recorder.log(AnalyticsEvent.FavoriteToggled("64141", true))
        recorder.log(AnalyticsEvent.UnitChanged("wind", "knots"))
        recorder.log(AnalyticsEvent.LoginAttempted)
        recorder.log(AnalyticsEvent.LoginSucceeded)
        recorder.log(AnalyticsEvent.LoginFailed("wrong password"))
        recorder.log(AnalyticsEvent.SpotSearchPerformed("bariloche", 3))
        assertEquals(
            listOf("spot_selected", "forecast_load_succeeded", "forecast_load_failed", "favorite_toggled", "unit_changed",
                "login_attempted", "login", "login_failed", "spot_search_performed"),
            recorder.events.map { it.first }
        )
        assertEquals("timeout", recorder.events[2].second?.getString("reason"))
        assertEquals(true, recorder.events[3].second?.getBoolean("is_favorite"))
        assertNull(recorder.events[5].second)
        assertEquals(9, recorder.events[8].second?.getInt("query_length"))
        assertEquals(3, recorder.events[8].second?.getInt("result_count"))
    }

    @Test
    fun loggersAcceptEveryCall() {
        listOf(NoOpAnalyticsLogger(), DebugAnalyticsLogger()).forEach { logger ->
            logger.logEvent("event", null)
            logger.logScreenView("Dashboard")
            logger.log("breadcrumb")
            logger.recordException(IllegalStateException("test"))
        }
    }

    @Test
    fun factoryReturnsTheViewModelFromItsLambda() {
        val model = object : ViewModel() {}
        assertSame(model, LambdaViewModelFactory { model }.create(ViewModel::class.java))
    }
}
