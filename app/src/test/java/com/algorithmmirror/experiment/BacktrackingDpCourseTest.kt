package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BacktrackingDpCourseTest {
    /** 独立对照：用位掩码枚举子集，不复用回溯轨迹。 */
    private fun bitmaskSubsets(input: List<Int>): Set<List<Int>> =
        (0 until (1 shl input.size)).map { mask ->
            input.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
        }.toSet()

    /** 独立对照：记忆化递归求 LCS 长度。 */
    private fun lcsLength(a: String, b: String): Int {
        val memo = HashMap<Pair<Int, Int>, Int>()
        fun solve(i: Int, j: Int): Int {
            if (i == a.length || j == b.length) return 0
            return memo.getOrPut(i to j) {
                if (a[i] == b[j]) solve(i + 1, j + 1) + 1
                else maxOf(solve(i + 1, j), solve(i, j + 1))
            }
        }
        return solve(0, 0)
    }

    private fun isSubsequence(candidate: String, text: String): Boolean {
        var index = 0
        text.forEach { if (index < candidate.length && candidate[index] == it) index += 1 }
        return index == candidate.length
    }

    @Test fun subsetTraceMatchesBitmaskReferenceOnAllScenarios() {
        listOf(subsetExample, subsetPairExample, listOf(7), emptyList()).forEach { input ->
            val frames = subsetTrace(input)
            assertEquals(frames, subsetTrace(input))
            val emitted = frames.filter { it.action == SubsetAction.EMIT }.map { it.chosen }
            assertEquals(bitmaskSubsets(input), emitted.toSet())
            assertEquals(emitted.distinct(), emitted)
            assertEquals(1 shl input.size, emitted.size)
            assertEquals(emitted.size, frames.last().emitted.size)
            frames.forEach { frame ->
                assertTrue(frame.action.line in 1..subsetCode.size)
                assertTrue(frame.depth in 0..input.size)
                assertTrue(frame.chosen.size <= frame.depth + 1)
            }
        }
    }

    @Test fun subsetUndoRestoresChosenBeforeSkipBranch() {
        val frames = subsetTrace(subsetExample)
        frames.forEachIndexed { index, frame ->
            if (frame.action == SubsetAction.BACKTRACK) {
                val decide = frames.take(index).last { it.action == SubsetAction.DECIDE && it.depth == frame.depth }
                assertEquals("撤销必须恢复本层进入前的 chosen", decide.chosen, frame.chosen)
                assertEquals(SubsetAction.SKIP, frames[index + 1].action)
                assertEquals(frame.chosen, frames[index + 1].chosen)
            }
        }
        assertEquals(8, CourseInteraction.BACKTRACK_SUBSETS.correctAnswer().toInt())
        assertEquals(listOf("sample", "empty"), CourseInteraction.BACKTRACK_SUBSETS.requiredOperations.map { it.id })
        assertEquals(Difficulty.BACKTRACK, CourseInteraction.BACKTRACK_SUBSETS.practiceIssue)
    }

    @Test fun lcsTraceMatchesIndependentReferenceAndYieldsValidSubsequence() {
        listOf("sample", "repeat", "empty", "nomatch").forEach { scenario ->
            val (a, b) = lcsScenario(scenario)
            val frames = lcsTrace(a, b)
            assertEquals(frames, lcsTrace(a, b))
            val last = frames.last()
            assertEquals(scenario, LcsAction.FINISH, last.action)
            assertEquals(lcsLength(a, b), last.value)
            assertEquals(last.value, last.collected.length)
            assertTrue(isSubsequence(last.collected, a))
            assertTrue(isSubsequence(last.collected, b))
            assertEquals(last.value, last.table[a.length][b.length])
            frames.forEach { frame -> assertTrue(frame.codeLine in 1..lcsCode.size) }
            assertEquals(frames.count { it.action == LcsAction.CELL }, a.length * b.length)
        }
    }

    @Test fun lcsBacktrackingIsDeterministicWithTieBreakUp() {
        assertEquals("ace", lcsTrace("abcde", "ace").last().collected)
        assertEquals("bb", lcsTrace("ababc", "bb").last().collected)
        assertEquals("", lcsTrace("", "abc").last().collected)
        assertEquals(0, lcsTrace("ab", "cd").last().value)
        assertEquals("3", CourseInteraction.LCS_TABLE.correctAnswer())
        assertEquals(listOf("sample", "empty"), CourseInteraction.LCS_TABLE.requiredOperations.map { it.id })
        assertEquals(Difficulty.LCS, CourseInteraction.LCS_TABLE.practiceIssue)
    }

    @Test fun newCoursesHaveTraceSynchronisedPractice() {
        val subsets = checkNotNull(stepPractice(CourseInteraction.BACKTRACK_SUBSETS, 0))
        val pair = checkNotNull(stepPractice(CourseInteraction.BACKTRACK_SUBSETS, 1))
        assertTrue(subsets.steps.any { it.question?.prompt?.contains("撤销") == true })
        assertTrue(pair.steps.any { it.lines.any { line -> line.contains("5") } })
        assertTrue(subsets.steps.last().text.contains("8 个子集"))

        val lcs = checkNotNull(stepPractice(CourseInteraction.LCS_TABLE, 0))
        val repeat = checkNotNull(stepPractice(CourseInteraction.LCS_TABLE, 1))
        assertTrue(lcs.steps.last().text.contains("长度 3"))
        assertTrue(repeat.steps.last().text.contains("长度 2"))
        assertTrue(lcs.steps.any { it.question?.hint?.contains("对角") == true })
        assertTrue(lcs.steps.any { it.question?.hint?.contains("并列时向上") == true })
    }
}
