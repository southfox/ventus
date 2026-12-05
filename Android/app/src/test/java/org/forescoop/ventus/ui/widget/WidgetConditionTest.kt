package org.forescoop.ventus.ui.widget

import org.forescoop.ventus.R
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetConditionTest {
    @Test
    fun precipitationWinsOverClouds() {
        assertEquals(R.string.widget_cond_snow, WidgetCondition.labelRes(listOf("cloud.fill", "cloud.snow.fill")))
        assertEquals(R.string.widget_cond_rain, WidgetCondition.labelRes(listOf("cloud.drizzle.fill")))
    }

    @Test
    fun cloudsAndWind() {
        assertEquals(R.string.widget_cond_overcast, WidgetCondition.labelRes(listOf("cloud.fill")))
        assertEquals(R.string.widget_cond_partly, WidgetCondition.labelRes(listOf("cloud.moon.fill")))
        assertEquals(R.string.widget_cond_cloudy, WidgetCondition.labelRes(listOf("cloud")))
        assertEquals(R.string.widget_cond_windy, WidgetCondition.labelRes(listOf("sun.max.fill", "wind")))
        assertEquals(R.string.widget_cond_clear, WidgetCondition.labelRes(listOf("sun.max.fill")))
    }
}
