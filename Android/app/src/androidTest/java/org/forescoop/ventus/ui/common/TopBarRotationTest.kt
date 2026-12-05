package org.forescoop.ventus.ui.common

import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.forescoop.ventus.MainActivity
import org.forescoop.ventus.R
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TopBarRotationTest {
    init {
        LaunchIntroSession.hasPlayed = true
        TutorialSession.hasShown = true
    }

    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun rotate(orientation: Int) {
        compose.activityRule.scenario.onActivity { it.requestedOrientation = orientation }
        compose.waitForIdle()
        Thread.sleep(1500)
        compose.waitForIdle()
    }

    @Test
    fun menuStaysBelowStatusBarAndOpensAfterRotation() {
        assertMenuUsableAfterRotation()
    }

    @Test
    fun graphMenuStaysBelowStatusBarAndOpensAfterRotation() {
        compose.waitUntil(30_000) {
            compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.menu)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.menu)).onFirst().performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.menu_graph)).performClick()
        compose.waitForIdle()
        assertMenuUsableAfterRotation()
    }

    private fun assertMenuUsableAfterRotation() {
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)

        var statusBarTop = 0
        var density = 1f
        compose.activityRule.scenario.onActivity { activity ->
            val insets = ViewCompat.getRootWindowInsets(activity.window.decorView)
            statusBarTop = insets?.getInsets(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout())?.top ?: 0
            density = activity.resources.displayMetrics.density
        }
        val menuLabel = compose.activity.getString(R.string.menu)
        val menu = compose.onAllNodesWithContentDescription(menuLabel).onFirst()
        val top: Dp = menu.getBoundsInRoot().top
        assertTrue("menu top ${top.value * density}px overlaps status bar ${statusBarTop}px", top.value * density >= statusBarTop)

        menu.performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.menu_settings)).assertIsDisplayed()
        compose.activityRule.scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
}
