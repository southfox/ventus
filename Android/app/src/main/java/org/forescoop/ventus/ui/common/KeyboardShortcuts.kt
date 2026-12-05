package org.forescoop.ventus.ui.common

import android.view.KeyEvent
import androidx.annotation.StringRes
import org.forescoop.ventus.R

enum class VentusShortcut(@StringRes val label: Int, val keyCode: Int, val needsCommand: Boolean = true) {
    REFRESH(R.string.shortcut_refresh, KeyEvent.KEYCODE_R),
    SEARCH(R.string.shortcut_search, KeyEvent.KEYCODE_F),
    DASHBOARD(R.string.menu_dashboard, KeyEvent.KEYCODE_1),
    GRID(R.string.menu_grid, KeyEvent.KEYCODE_2),
    GRAPH(R.string.menu_graph, KeyEvent.KEYCODE_3),
    OVERVIEW(R.string.menu_overview, KeyEvent.KEYCODE_4),
    FAVORITES(R.string.menu_favorites, KeyEvent.KEYCODE_B),
    TOGGLE_FAVORITE(R.string.shortcut_toggle_favorite, KeyEvent.KEYCODE_D),
    CURRENT_LOCATION(R.string.current_location, KeyEvent.KEYCODE_L),
    SETTINGS(R.string.menu_settings, KeyEvent.KEYCODE_COMMA),
    PREVIOUS_HOUR(R.string.shortcut_previous_hour, KeyEvent.KEYCODE_DPAD_LEFT),
    NEXT_HOUR(R.string.shortcut_next_hour, KeyEvent.KEYCODE_DPAD_RIGHT);

    val forecastOnly: Boolean get() = this in setOf(REFRESH, TOGGLE_FAVORITE, PREVIOUS_HOUR, NEXT_HOUR)

    companion object {
        const val COMMAND_MODIFIER = KeyEvent.META_CTRL_ON
        val forecastRoutes = setOf("dashboard", "grid", "graph", "overview")

        fun match(keyCode: Int, command: Boolean, shift: Boolean, alt: Boolean): VentusShortcut? {
            if (shift || alt) return null
            if (keyCode == KeyEvent.KEYCODE_F5 && !command) return REFRESH
            if (!command) return null
            return entries.firstOrNull { it.keyCode == keyCode }
        }

        fun isAvailable(shortcut: VentusShortcut, route: String?): Boolean = when {
            route == "search" || route == "login" -> shortcut != SEARCH && !shortcut.forecastOnly &&
                shortcut != CURRENT_LOCATION
            shortcut.forecastOnly -> route in forecastRoutes
            else -> true
        }
    }
}
