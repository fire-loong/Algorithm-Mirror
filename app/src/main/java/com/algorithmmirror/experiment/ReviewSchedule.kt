package com.algorithmmirror.experiment

import java.util.TimeZone
import java.util.concurrent.TimeUnit

internal enum class ReviewRating(val label: String, val days: Int) {
    UNFAMILIAR("仍不熟", 1),
    HESITANT("有点犹豫", 3),
    MASTERED("已掌握", 7),
}

internal data class ReviewRecord(val version: Int, val dueDay: Int, val rating: ReviewRating? = null, val correct: Boolean? = null)

internal data class ReviewReminder(val enabled: Boolean = false, val pausedUntilDay: Int? = null) {
    fun paused(today: Int): Boolean = enabled && pausedUntilDay?.let { today < it } == true

    fun shouldNotify(today: Int, hour: Int, dueCount: Int, lastNotifiedDay: Int?): Boolean =
        enabled && !paused(today) && hour >= 9 && dueCount > 0 &&
            (lastNotifiedDay == null || lastNotifiedDay < today)
}

internal data class ReviewProgress(
    val suggestionsEnabled: Boolean = true,
    val records: Map<String, ReviewRecord> = emptyMap(),
) {
    fun due(lessons: List<CourseLesson>, today: Int): List<CourseLesson> =
        lessons.filter { lesson -> records[lesson.id]?.let { it.version == lesson.version && it.dueDay <= today } == true }
            .sortedBy { records.getValue(it.id).dueDay }

    fun queueAnswer(lesson: CourseLesson, choice: String, today: Int): ReviewProgress {
        val previous = records[lesson.id]
        if (previous?.version == lesson.version && previous.rating != null) return this
        val firstDay = today + if (choice == lesson.answerId) 1 else 0
        return copy(records = records + (lesson.id to ReviewRecord(lesson.version, firstDay)))
    }

    fun rate(lesson: CourseLesson, choice: String, rating: ReviewRating, today: Int): ReviewProgress {
        val interval = if (choice == lesson.answerId) rating.days else 1
        return copy(records = records + (lesson.id to ReviewRecord(lesson.version, today + interval, rating, choice == lesson.answerId)))
    }

    companion object {
        fun fromCourses(lessons: List<CourseLesson>, course: CourseProgress, today: Int): ReviewProgress =
            ReviewProgress(records = lessons.filter { course.attempt(it).answer != null }
                .associate { it.id to ReviewRecord(it.version, today) })
    }
}

internal fun localReviewDay(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Int =
    Math.floorDiv(now + zone.getOffset(now), TimeUnit.DAYS.toMillis(1)).toInt()
