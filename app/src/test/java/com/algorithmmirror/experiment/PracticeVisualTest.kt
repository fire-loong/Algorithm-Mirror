package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeVisualTest {
    private fun visuals(kind: CourseInteraction, seed: Int): List<PracticeVisual> {
        val practice = stepPractice(kind, seed)
        return practice.steps.indices.map { index ->
            checkNotNull(practiceVisual(kind, seed, index)) { "$kind seed=$seed 第 $index 步缺少结构化视觉" }
        }
    }

    private fun PracticeVisual.hasVisual(predicate: (PracticeVisual) -> Boolean): Boolean =
        predicate(this) || (this is CompositeVisual && parts.any { it.hasVisual(predicate) })

    @Test fun allInteractionsRenderStructuredStateForEveryStep() {
        CourseInteraction.entries.forEach { kind ->
            for (seed in 0..3) {
                val practice = stepPractice(kind, seed)
                val shown = visuals(kind, seed)
                assertEquals("$kind seed=$seed 视觉数量必须与步骤一致", practice.steps.size, shown.size)
                shown.forEach { visual ->
                    assertTrue("$kind 视觉缺少读屏描述", visual.describe().isNotBlank())
                }
                assertNull("越界步骤不应有视觉", practiceVisual(kind, seed, practice.steps.size))
                val fingerprints = shown.map { it.describe() }
                assertTrue("$kind seed=$seed 状态应随步骤变化", fingerprints.distinct().size >= 2)
            }
        }
    }

    @Test fun linearAndSortingKindsUseArrayState() {
        listOf(
            CourseInteraction.BINARY_BOUNDARY, CourseInteraction.COIN_CHANGE,
            CourseInteraction.GREEDY_INTERVALS, CourseInteraction.BUBBLE_SORT,
            CourseInteraction.INSERTION_SORT, CourseInteraction.MERGE_SORT,
            CourseInteraction.QUICK_PARTITION, CourseInteraction.LOWER_BOUND,
            CourseInteraction.SLIDING_WINDOW, CourseInteraction.PREFIX_SUM,
            CourseInteraction.DIFFERENCE_ARRAY,
        ).forEach { kind ->
            assertTrue("$kind 需要数组视觉", visuals(kind, 0).all { it.hasVisual { part -> part is ArrayVisual } })
        }
    }

    @Test fun linkedStackQueueHeapKindsUseTheirOwnStructure() {
        assertTrue(visuals(CourseInteraction.LINKED_SUCCESSOR, 0).all { it.hasVisual { part -> part is ListVisual } })
        assertTrue(visuals(CourseInteraction.BRACKET_STACK, 0).all { it.hasVisual { part -> part is StackVisual } })
        assertTrue(visuals(CourseInteraction.MONOTONIC_STACK, 0).all { it.hasVisual { part -> part is StackVisual } })
        assertTrue(visuals(CourseInteraction.FIFO_QUEUE, 0).all { it.hasVisual { part -> part is QueueVisual } })
        assertTrue(visuals(CourseInteraction.MIN_HEAP, 0).all { it.hasVisual { part -> part is HeapVisual } })
    }

    @Test fun graphUnionTreeAndDpKindsUseTheirOwnStructure() {
        listOf(CourseInteraction.TOPOLOGICAL, CourseInteraction.GRAPH_OBJECTIVE, CourseInteraction.GRAPH_DFS)
            .forEach { kind ->
                assertTrue("$kind 需要图视觉", visuals(kind, 0).all { it.hasVisual { part -> part is GraphVisual } })
            }
        listOf(CourseInteraction.UNION_FIND, CourseInteraction.KRUSKAL).forEach { kind ->
            assertTrue("$kind 需要并查集视觉", visuals(kind, 0).all { it.hasVisual { part -> part is UnionFindVisual } })
        }
        listOf(CourseInteraction.TREE_TRAVERSALS, CourseInteraction.BACKTRACK_SUBSETS).forEach { kind ->
            assertTrue("$kind 需要树 / 递归状态树视觉", visuals(kind, 0).all { it.hasVisual { part -> part is TreeVisual } })
        }
        listOf(CourseInteraction.ZERO_ONE_KNAPSACK, CourseInteraction.LCS_TABLE).forEach { kind ->
            assertTrue("$kind 需要 dp 表视觉", visuals(kind, 0).all { it.hasVisual { part -> part is DpTableVisual } })
        }
        assertTrue(visuals(CourseInteraction.KMP_MATCH, 0).all {
            it.hasVisual { part -> part is TextAlignVisual } && it.hasVisual { part -> part is ArrayVisual }
        })
    }

    @Test fun visualDimensionsMatchTheTrace() {
        visuals(CourseInteraction.BINARY_BOUNDARY, 0).forEach { visual ->
            val part = (visual as ArrayVisual)
            assertEquals(4, part.values.size)
        }
        visuals(CourseInteraction.ZERO_ONE_KNAPSACK, 0).forEach { visual ->
            val table = visual as DpTableVisual
            assertEquals(4, table.rows.size)
            assertTrue(table.rows.all { it.size == 6 })
            assertTrue(table.row in table.rows.indices)
            assertTrue(table.col in table.rows[table.row].indices)
        }
        visuals(CourseInteraction.TREE_TRAVERSALS, 0).forEach { visual ->
            val tree = (visual as CompositeVisual).parts.filterIsInstance<TreeVisual>().first()
            assertEquals(5, tree.nodes.size)
        }
        visuals(CourseInteraction.BACKTRACK_SUBSETS, 0).forEach { visual ->
            val tree = (visual as CompositeVisual).parts.filterIsInstance<TreeVisual>().first()
            assertEquals(1 + 2 + 4 + 8, tree.nodes.size)
            assertTrue(tree.active != null)
        }
        visuals(CourseInteraction.SLIDING_WINDOW, 0).forEach { visual ->
            assertEquals("abcabcbb".length, (visual as ArrayVisual).values.size)
        }
    }

    @Test fun differentSeedsShowDifferentStructures() {
        listOf(
            CourseInteraction.LINKED_SUCCESSOR, CourseInteraction.BRACKET_STACK,
            CourseInteraction.FIFO_QUEUE, CourseInteraction.BUBBLE_SORT,
            CourseInteraction.GRAPH_OBJECTIVE, CourseInteraction.GRAPH_DFS,
            CourseInteraction.TREE_TRAVERSALS, CourseInteraction.LOWER_BOUND,
            CourseInteraction.SLIDING_WINDOW, CourseInteraction.ZERO_ONE_KNAPSACK,
            CourseInteraction.BACKTRACK_SUBSETS, CourseInteraction.LCS_TABLE,
            CourseInteraction.MONOTONIC_DEQUE, CourseInteraction.KMP_MATCH,
        ).forEach { kind ->
            val even = visuals(kind, 0).map { it.describe() }
            val odd = visuals(kind, 1).map { it.describe() }
            assertTrue("$kind 两种固定 seed 应呈现不同结构", even != odd)
        }
    }

    @Test fun practiceStepRestoreKeepsVisualIndex() {
        val lesson = CourseLesson(
            id = "visual", version = 1, title = "视觉", topic = CourseTopic.ARRAY, objective = "",
            prerequisites = emptyList(), estimatedMinutes = 2, explanation = "",
            interaction = CourseInteraction.MONOTONIC_DEQUE,
            check = CourseCheck("", listOf(TrainingChoice("x", "x"), TrainingChoice("y", "y")), ""),
            source = "", license = "", reviewStatus = "reviewed",
        )
        val stored = CourseAttempt(1, practiceSeed = 1, practiceStep = 2).checked(lesson)
        assertEquals(2, stored.practiceStep)
        assertEquals(stored, stored.checked(lesson))
        assertEquals(stepPractice(CourseInteraction.MONOTONIC_DEQUE, stored.practiceSeed).steps.size,
            visuals(CourseInteraction.MONOTONIC_DEQUE, stored.practiceSeed).size)
    }
}
