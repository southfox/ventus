package org.forescoop.ventus.ui.common

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class FoldLayoutTest {
    @Test
    fun verticalSeparatingFoldIsBook() {
        val layout = FoldLayout.from(isSeparating = true, vertical = true, halfOpened = true, left = 1000, top = 0, right = 1060, bottom = 2000, density = 3f)
        assertEquals(FoldLayout.Kind.BOOK, layout.kind)
        assertEquals(1000, layout.hingeStartPx)
        assertEquals(20.dp, layout.hingeSize)
    }

    @Test
    fun horizontalHalfOpenedFoldIsTabletop() {
        val layout = FoldLayout.from(isSeparating = true, vertical = false, halfOpened = true, left = 0, top = 1100, right = 2000, bottom = 1100, density = 2.5f)
        assertEquals(FoldLayout.Kind.TABLETOP, layout.kind)
        assertEquals(1100, layout.hingeStartPx)
        assertEquals(0.dp, layout.hingeSize)
    }

    @Test
    fun flatFoldsKeepTheNormalLayout() {
        assertEquals(FoldLayout.Flat, FoldLayout.from(isSeparating = false, vertical = true, halfOpened = false, left = 1000, top = 0, right = 1000, bottom = 2000, density = 3f))
        assertEquals(FoldLayout.Flat, FoldLayout.from(isSeparating = true, vertical = false, halfOpened = false, left = 0, top = 1100, right = 2000, bottom = 1160, density = 3f))
    }
}
