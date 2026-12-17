package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TraversalCourseTest {
    @Test fun graphWithCycleSkipsVisitedNeighborsAndReturnsToTheActualCaller() {
        val frames = dfsTrace(dfsExample)
        assertEquals(listOf(0, 1, 3, 2), frames.last().visited)
        assertEquals(listOf(0, 1, 3), frames.first { it.action == DfsAction.ENTER && it.node == 3 }.stack)
        assertEquals(listOf(0, 1), frames.first { it.action == DfsAction.RETURN && it.node == 3 }.stack)
        assertTrue(frames.any { it.action == DfsAction.SKIP && it.neighbor != null && it.neighbor in it.visited })
        assertEquals(4, frames.count { it.action == DfsAction.ENTER })
        assertTrue(frames.last().stack.isEmpty())
        assertEquals("B", CourseInteraction.GRAPH_DFS.correctAnswer())
    }

    @Test fun dfsHandlesEmptyAndSingleNodeGraphs() {
        val empty = dfsTrace(DfsGraph(emptyList()))
        assertEquals(listOf(DfsAction.START, DfsAction.EMPTY), empty.map { it.action })
        assertTrue(empty.last().visited.isEmpty())
        val single = dfsTrace(DfsGraph(listOf(7)))
        assertEquals(listOf(DfsAction.START, DfsAction.ENTER, DfsAction.RETURN, DfsAction.FINISH), single.map { it.action })
        assertEquals(listOf(0), single.last().visited)
        assertTrue(single.last().stack.isEmpty())
    }

    @Test fun dfsUsesNodeIdentityAndStaysInTheRequestedComponent() {
        val graph = DfsGraph(listOf(2, 2, 2, 2), listOf(0 to 1, 2 to 3), source = 3)
        val result = dfsTrace(graph).last().visited
        assertEquals(listOf(3, 2), result)
        assertEquals(listOf(2, 2), result.map(graph.values::get))
    }

    @Test fun preorderVisitsRootBeforeBothChildrenEvenWithEqualValues() {
        verifyTraversal(TreeOrder.PREORDER, listOf(0, 1, 3, 4, 2), listOf(0, 1, 2))
    }

    @Test fun inorderVisitsRootBetweenChildrenEvenWithEqualValues() {
        verifyTraversal(TreeOrder.INORDER, listOf(3, 1, 4, 0, 2), listOf(1, 0, 2))
        assertEquals("D-B-E-A-C", CourseInteraction.TREE_TRAVERSALS.correctAnswer())
    }

    @Test fun postorderVisitsRootAfterBothChildrenEvenWithEqualValues() {
        verifyTraversal(TreeOrder.POSTORDER, listOf(3, 4, 1, 2, 0), listOf(1, 2, 0))
    }

    @Test(expected = IllegalArgumentException::class)
    fun treeRejectsReusingAnIdentityInTwoPositions() {
        treeTrace(LessonTreeNode(0, 2, LessonTreeNode(1, 4), LessonTreeNode(1, 7)), TreeOrder.INORDER)
    }

    @Test fun treeCompletionRequiresEveryOrderAndTheEmptyCase() {
        val lesson = CourseLesson("tree-orders", 1, "Test", CourseTopic.TREE, "Test", emptyList(), 3, "Test",
            CourseInteraction.TREE_TRAVERSALS, CourseCheck("Test", emptyList(), "Test"), "Test", "Test", "reviewed")
        val initial = CourseAttempt(lesson.version)
        val three = listOf("pre", "in", "post").fold(initial) { attempt, scenario ->
            attempt.moveThrough(lesson, scenario, 4, 4)
        }
        assertFalse(three.moveThrough(lesson, "single", 1, 1).canAnswer(lesson))
        assertTrue(three.moveThrough(lesson, "empty", 1, 1).checked(lesson).canAnswer(lesson))
    }

    private fun verifyTraversal(order: TreeOrder, sample: List<Int>, equalValues: List<Int>) {
        val empty = treeTrace(null, order)
        assertEquals(listOf(TreeAction.START, TreeAction.EMPTY), empty.map { it.action })
        assertTrue(empty.last().visited.isEmpty())
        val single = treeTrace(LessonTreeNode(0, 7), order)
        assertEquals(listOf(0), single.last().visited)
        assertTrue(single.last().stack.isEmpty())
        val multi = treeTrace(treeExample, order)
        assertEquals(sample, multi.last().visited)
        assertTrue(multi.filter { it.action == TreeAction.VISIT }.all { it.codeLine == order.visitLine })
        assertTrue(multi.last().stack.isEmpty())
        val equal = LessonTreeNode(0, 9, LessonTreeNode(1, 9), LessonTreeNode(2, 9))
        val visits = treeTrace(equal, order).filter { it.action == TreeAction.VISIT }
        assertEquals(equalValues, visits.map { checkNotNull(it.node).id })
        assertEquals(listOf(9, 9, 9), visits.map { checkNotNull(it.node).value })
    }
}
