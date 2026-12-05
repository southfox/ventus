package org.forescoop.ventus.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

data class FoldLayout(
    val kind: Kind,
    val hingeStartPx: Int = 0,
    val hingeEndPx: Int = 0,
    val hingeSize: Dp = 0.dp
) {
    enum class Kind { FLAT, BOOK, TABLETOP }

    companion object {
        val Flat = FoldLayout(Kind.FLAT)

        fun from(
            isSeparating: Boolean,
            vertical: Boolean,
            halfOpened: Boolean,
            left: Int,
            top: Int,
            right: Int,
            bottom: Int,
            density: Float
        ): FoldLayout = when {
            vertical && isSeparating -> FoldLayout(Kind.BOOK, left, right, ((right - left) / density).dp)
            !vertical && halfOpened -> FoldLayout(Kind.TABLETOP, top, bottom, ((bottom - top) / density).dp)
            else -> Flat
        }
    }
}

val LocalFoldLayout = staticCompositionLocalOf { FoldLayout.Flat }

@Composable
fun TabletopLayout(
    fold: FoldLayout,
    modifier: Modifier = Modifier,
    top: @Composable () -> Unit,
    bottom: @Composable () -> Unit
) {
    var originY by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val topHeight = with(density) { (fold.hingeStartPx - originY).coerceAtLeast(0).toDp() }
    Column(modifier = modifier.fillMaxSize().onGloballyPositioned { originY = it.positionInWindow().y.roundToInt() }) {
        Column(modifier = Modifier.fillMaxWidth().height(topHeight).verticalScroll(rememberScrollState())) {
            Box(modifier = Modifier.fillMaxWidth().heightIn(min = topHeight), contentAlignment = Alignment.Center) { top() }
        }
        Spacer(modifier = Modifier.height(fold.hingeSize))
        Column(modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) { bottom() }
    }
}
