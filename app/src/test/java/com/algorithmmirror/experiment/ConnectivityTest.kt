package com.algorithmmirror.experiment

import org.junit.Assert.*
import org.junit.Test

class ConnectivityTest {
    @Test fun sizesCompressionAndRedundantUnions() {
        val d = DisjointSet(5)
        assertEquals(0, d.union(1, 0).root)
        d.union(3, 2)
        d.union(2, 0)
        val m = d.union(3, 4)
        assertEquals(listOf(3, 2, 0), m.left)
        assertEquals(listOf(0, 0, 0, 0, 4), m.compressed.parent)
        assertEquals(m.before.groups, m.compressed.groups)
        assertEquals(1, m.after.count)
        assertFalse(d.union(4, 3).joins)
        assertFalse(d.union(2, 2).joins)
        assertEquals(1, unionTrace("solo").frames.last().forest.count)
        assertEquals(1, unionTrace("order").frames.last().forest.parent[0])
    }

    @Test fun everyShortSequenceMatchesComponentRelabeling() {
        for (code in 0 until 6561) {
            val d = DisjointSet(3)
            val labels = IntArray(3) { it }
            var digits = code
            repeat(4) {
                val a = digits % 3
                val b = digits / 3 % 3
                digits /= 9
                val old = labels[b]
                val m = d.union(a, b)
                assertEquals(labels[a] != old, m.joins)
                for (i in labels.indices) if (labels[i] == old) labels[i] = labels[a]
                assertEquals(labels.distinct().size, m.after.count)
                for (i in labels.indices) for (j in labels.indices) {
                    assertEquals(labels[i] == labels[j], m.after.path(i).last() == m.after.path(j).last())
                }
            }
        }
    }

    @Test fun allFourVertexGraphsAgainstPrimForest() {
        val pairs = (0..3).flatMap { u -> (u+1..3).map { v -> u to v } }
        for (mask in 0 until 729) {
            var digits = mask
            val edges = pairs.mapNotNull { (u, v) ->
                val value = digits % 3
                digits /= 3
                if (value == 0) null else WeightedEdge(v, u, if (value == 1) -1 else 2)
            }
            val visited = mutableSetOf<Int>()
            var total = 0L
            var components = 0
            while (visited.size < 4) {
                val next = edges.filter { (it.u in visited) != (it.v in visited) }.minByOrNull { it.weight }
                if (next == null) {
                    visited += (0..3).first { it !in visited }
                    components++
                } else {
                    visited += next.u
                    visited += next.v
                    total += next.weight
                }
            }
            val trace = kruskalTrace(4, edges)
            assertEquals(trace, kruskalTrace(4, edges.reversed()))
            trace.frames.forEach {
                assertEquals(4 - it.forest.count, it.accepted.size)
                assertTrue(it.line in 1..kruskalCode.size)
            }
            assertEquals(total, trace.frames.last().total)
            assertEquals(components, trace.frames.last().forest.count)
        }
    }

    @Test fun sortedTiesEarlyStopAndDisconnected() {
        val tree = spanningLesson("tree")
        assertEquals(listOf("0–1", "0–2", "1–2", "2–3", "1–3"), tree.edges.map { it.label })
        val end = tree.frames.last()
        assertEquals(6L, end.total)
        assertEquals(1, end.skipped.size)
        assertEquals(4, tree.frames.count { it.question != null })
        assertEquals(6, spanningLesson("forest").frames.last().line)
        assertEquals(2, spanningLesson("forest").frames.last().forest.count)
        assertEquals(0L, kruskalTrace(1, emptyList()).frames.last().total)
        assertEquals(1L, kruskalTrace(2, listOf(WeightedEdge(0,0,-2), WeightedEdge(0,1,1))).frames.last().total)
    }

    @Test fun retryRestoreCompletionReviewAndClear() {
        for (kind in listOf(CourseInteraction.UNION_FIND, CourseInteraction.KRUSKAL)) {
            val answer = if (kind == CourseInteraction.UNION_FIND) "1" else "6"
            val lesson = CourseLesson(kind.name, 1, "", CourseTopic.CONNECTIVITY, "", emptyList(), 2, "", kind,
                CourseCheck("", listOf("wrong", answer).map { TrainingChoice(it, it) }, ""), "", "", "reviewed")
            assertEquals(answer, lesson.answerId)
            var attempt = CourseAttempt(1, firstNode = 3, secondNode = 3)
            for (op in kind.requiredOperations) {
                attempt = attempt.selectScenario(lesson, op.id)
                val frames = attempt.links(lesson).frames
                for (i in 0 until frames.lastIndex) {
                    val q = frames[i].question
                    if (q != null) {
                        val wrong = attempt.decide(lesson, !q.joins)
                        assertEquals(i, wrong.traceStep)
                        assertEquals(wrong, wrong.checked(lesson))
                        assertTrue(frames[i].feedback(!q.joins).contains("再试"))
                        attempt = wrong.decide(lesson, q.joins)
                        assertNull(attempt.prediction)
                    } else attempt = attempt.moveThrough(lesson, op.id, i + 1, frames.lastIndex)
                    assertEquals(i + 1, attempt.traceStep)
                }
            }
            val wrong = attempt.answer(lesson, "wrong")
            assertFalse(wrong.completed(lesson))
            val done = wrong.answer(lesson, answer).checked(lesson)
            assertTrue(done.completed(lesson))
            val due = ReviewProgress().queueAnswer(lesson, "wrong", 10)
            assertEquals(listOf(lesson), due.due(listOf(lesson), 10))
            assertTrue(due.queueAnswer(lesson, answer, 10).due(listOf(lesson), 10).isEmpty())
            assertEquals(CourseAttempt(1), done.copy(version = 0).checked(lesson))
            assertEquals(CourseAttempt(1), CourseProgress().attempt(lesson))
        }
    }
}
