package com.algorithmmirror.experiment

import org.junit.Assert.*
import org.junit.Test
import java.util.PriorityQueue

class MinHeapTest {
    @Test fun exhaustiveSmallHeaps() {
        fun verify(a: List<Int>) {
            val ref = PriorityQueue(a)
            val frames = heapTrace(a)
            assertEquals(ref.poll(), frames.last().minimum)
            assertEquals(ref.sorted(), frames.last().values.sorted())
            assertTrue(frames.last().violations.isEmpty())
            fun checkFrames(trace: List<HeapFrame>) {
                trace.forEach { frame ->
                    assertTrue(frame.line in 1..heapCode.size)
                    val v = frame.values
                    val bad = v.indices.flatMap { p ->
                        listOf(2*p+1, 2*p+2).filter { c ->
                            if (c in v.indices) assertEquals(p, heapParent(c))
                            c in v.indices && v[p] > v[c]
                        }
                    }
                    assertEquals(bad, frame.violations)
                }
            }
            checkFrames(frames)
            if (a.size < 7) for (x in -1..1) {
                val trace = heapTrace(a, x)
                checkFrames(trace)
                val result = trace.last().values
                assertEquals((a + x).sorted(), result.sorted())
                assertTrue(trace.last().violations.isEmpty())
                verify(result)
            }
        }
        verify(emptyList())
    }

    @Test fun equalChildrenPreferLeftAndEqualParentStays() {
        assertEquals(1, heapVariantAnswer)
        assertFalse(heapTrace(listOf(1, 1, 1, 1)).any { it.line == 13 })
        assertFalse(heapTrace(listOf(1), 1).any { it.line == 4 })
        assertEquals(2, heapTrace(heapSample).firstNotNullOf { it.predictChild })
        assertEquals(listOf(3, 5, 4, 8, 6, 9), heapTrace(heapSample).last().values)
    }

    @Test fun replayAndCorrectAnswer() {
        val lesson = CourseLesson("min-heap-priority-queue", 1, "堆", CourseTopic.HEAP, "", emptyList(), 3,
            "", CourseInteraction.MIN_HEAP, CourseCheck("", listOf("3","5","9").map { TrainingChoice(it,it) }, ""),
            "", "", "reviewed")
        val fresh = CourseAttempt(1)
        val last = heapScenario("insert", 5).lastIndex
        val played = fresh.copy(heapInput = 5).moveThrough(lesson, "insert", last, last)
        val back = played.moveThrough(lesson, "insert", last-1, last)
        assertEquals(back, back.checked(lesson))
        assertEquals(0, back.moveThrough(lesson, "insert", -1, last).traceStep)
        assertFalse(back.canAnswer(lesson))
        val end = heapScenario("extract", -1).lastIndex
        val predicted = back.moveThrough(lesson, "extract", 3, end).copy(prediction = 2)
        val finished = predicted.moveThrough(lesson, "extract", end, end).checked(lesson)
        assertEquals(2, finished.prediction)
        assertNull(finished.moveThrough(lesson, "extract", 0, end).prediction)
        val wrong = finished.answer(lesson, "9")
        assertFalse(wrong.completed(lesson))
        val correct = wrong.answer(lesson, heapTrace(heapSample).last().values.first().toString())
        assertTrue(correct.completed(lesson))
        val saved = correct.copy(variant = 1)
        assertEquals(saved, saved.checked(lesson))
        assertEquals(fresh, saved.copy(version = 0).checked(lesson))
        assertEquals(fresh, CourseProgress().update(lesson, saved).update(lesson, fresh).attempt(lesson))
        assertEquals(fresh, CourseProgress().attempt(lesson))
    }
}
