package org.forescoop.ventus.ui.common

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

fun Modifier.dpadScroll(state: ScrollState, step: Dp = 180.dp): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val stepPx = with(LocalDensity.current) { step.toPx() }
    onKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
        val direction = when (event.key) {
            Key.DirectionDown -> FocusDirection.Down
            Key.DirectionUp -> FocusDirection.Up
            else -> return@onKeyEvent false
        }
        if (focusManager.moveFocus(direction)) return@onKeyEvent true
        val forward = direction == FocusDirection.Down
        if (forward && !state.canScrollForward || !forward && !state.canScrollBackward) {
            return@onKeyEvent focusManager.moveFocus(if (forward) FocusDirection.Next else FocusDirection.Previous)
        }
        scope.launch { state.animateScrollBy(if (forward) stepPx else -stepPx) }
        true
    }
}
