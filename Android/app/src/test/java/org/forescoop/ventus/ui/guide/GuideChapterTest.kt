package org.forescoop.ventus.ui.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class GuideChapterTest {
    @Test
    fun indexStartsWithTheEightMainChapters() {
        assertEquals(
            listOf(
                GuideChapter.DASHBOARD, GuideChapter.GRID, GuideChapter.GRAPH, GuideChapter.LOCATIONS,
                GuideChapter.MODELS, GuideChapter.OVERVIEW, GuideChapter.WIDGETS, GuideChapter.SETTINGS
            ),
            GuideChapter.indexChapters.take(8)
        )
        assertFalse(GuideChapter.indexChapters.contains(GuideChapter.WELCOME))
    }

    @Test
    fun chaptersLinkInOrder() {
        assertNull(GuideChapter.WELCOME.previous)
        assertEquals(GuideChapter.GRID, GuideChapter.DASHBOARD.next)
        assertNull(GuideChapter.entries.last().next)
        GuideChapter.entries.forEach { assertFalse(it.pages.isEmpty()) }
    }
}
