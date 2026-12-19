package com.algorithmmirror.experiment

import org.junit.Assert.*
import org.junit.Test

class SearchAndOrderTest {
    @Test fun lowerBoundMatchesScan() {
        for (n in 0..8) for (mask in 0 until (1 shl n)) for (target in -1..3) {
            val a = List(n) { (mask shr it) and 1 }.sorted()
            val sample = BoundCase(a, target)
            assertEquals(a.count { it < target }, sample.answer)
            sample.steps.zipWithNext().forEach { (s, next) ->
                assertTrue(s.mid!! in s.lo until s.hi)
                assertTrue(next.hi - next.lo < s.hi - s.lo)
                assertEquals(if (s.moveLeftBoundary) s.mid + 1 else s.lo, next.lo)
                assertEquals(if (s.moveLeftBoundary) s.hi else s.mid, next.hi)
            }
        }
        assertEquals(listOf(1, 3, 0, 0, 2), boundCases.values.map { it.answer })
        assertEquals(trainingChallenges.last().answerId, CourseInteraction.LOWER_BOUND.correctAnswer())
    }

    @Test fun everyLegalChoiceAndCycle() {
        val g = dependencyCases.getValue("dag")
        val orders = mutableSetOf<List<Int>>()
        fun visit(attempt: CourseAttempt) {
            val state = g.replay(attempt.taps)
            if (state.done) {
                assertFalse(state.cyclic)
                assertTrue(g.edges.all { state.output.indexOf(it.first) < state.output.indexOf(it.second) })
                assertTrue("dag" in attempt.explored)
                orders += state.output
                return
            }
            if (state.pending == null) state.ready.forEach { visit(attempt.orderTap(it)) }
            else g.edges.forEachIndexed { i, edge ->
                if (state.errorFor(edge) == null) visit(attempt.orderTap(-i-1))
            }
        }
        visit(CourseAttempt(1))
        assertTrue(orders.size > 1)
        assertTrue(runCatching { g.replay(listOf(2)) }.isFailure)
        assertTrue(runCatching { g.replay(listOf(0, -2)) }.isFailure)
        val cycle = CourseAttempt(1, operation = "cycle").orderTap(0).orderTap(-1)
        assertTrue(dependencyCases.getValue("cycle").replay(cycle.taps).cyclic)
        assertEquals(listOf(0), cycle.backOrder().taps)
        val lesson = CourseLesson("topological-order", 1, "", CourseTopic.GRAPH, "", emptyList(), 2, "",
            CourseInteraction.TOPOLOGICAL, CourseCheck("", emptyList(), ""), "", "", "reviewed")
        assertEquals(cycle, cycle.checked(lesson))
        assertEquals(0, cycle.copy(taps = listOf(9)).checked(lesson).traceStep)
    }
}
