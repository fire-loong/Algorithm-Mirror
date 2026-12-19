package com.algorithmmirror.experiment

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewReminderTest {
    @Test fun reminderIsOptInAndOnlyChecksDueReviewsAfterNine() {
        assertFalse(ReviewReminder().shouldNotify(200, 12, 1, null))
        val enabled = ReviewReminder(enabled = true)
        assertFalse(enabled.shouldNotify(200, 8, 1, null))
        assertFalse(enabled.shouldNotify(200, 9, 0, null))
        assertTrue(enabled.shouldNotify(200, 9, 1, null))
    }

    @Test fun pauseResumesTheNextLocalDayAndKeepsTheMorningWindow() {
        val paused = ReviewReminder(enabled = true, pausedUntilDay = 201)
        assertTrue(paused.paused(200))
        assertFalse(paused.shouldNotify(200, 22, 2, null))
        assertFalse(paused.paused(201))
        assertFalse(paused.shouldNotify(201, 8, 2, null))
        assertTrue(paused.shouldNotify(201, 9, 2, 200))
    }

    @Test fun postingAgainOnTheSameOrEarlierLocalDayIsSuppressed() {
        val enabled = ReviewReminder(enabled = true)
        assertFalse(enabled.shouldNotify(199, 15, 2, 200))
        assertFalse(enabled.shouldNotify(200, 18, 2, 200))
        assertTrue(enabled.shouldNotify(201, 13, 2, 200))
    }
}
