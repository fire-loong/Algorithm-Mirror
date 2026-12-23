package com.algorithmmirror.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RelativeDayTest {
    @Test fun labelsUpcomingReviewsByDistance() {
        assertEquals("今天", relativeDay(10, 10))
        assertEquals("今天", relativeDay(9, 10))
        assertEquals("明天", relativeDay(11, 10))
        assertEquals("3 天后", relativeDay(13, 10))
        assertEquals("1 周后", relativeDay(17, 10))
        assertEquals("2 周后", relativeDay(24, 10))
    }
}
