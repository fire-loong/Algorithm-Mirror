package com.algorithmmirror.experiment

import org.junit.Assert.*
import org.junit.Test

class PaperRulesTest {
    @Test fun boundedCrop() {
        assertEquals(listOf(1,4,8,18), PaperCrop(10,20,80,90).bounds(10,20))
        assertEquals(listOf(0,0,1,1), PaperCrop(90,90).bounds(1,1))
        assertTrue(runCatching { PaperCrop(50,0,55,100) }.isFailure)
    }
    @Test fun uncertainTextDoesNotRoute() {
        assertNull(paperSuggestion("x <= 10^5"))
        assertNull(paperSuggestion("Kruskal 和 并查集"))
        assertEquals(CourseInteraction.TOPOLOGICAL, paperSuggestion("拓 扑 排 序"))
        assertEquals(CourseInteraction.LOWER_BOUND, paperSuggestion("LOWER_BOUND"))
    }
}
