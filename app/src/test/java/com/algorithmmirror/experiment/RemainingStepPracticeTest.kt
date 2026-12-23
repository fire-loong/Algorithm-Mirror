package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemainingStepPracticeTest {
    private fun variants(kind: CourseInteraction): Pair<StepPractice, StepPractice> {
        val even = checkNotNull(stepPractice(kind, 0)) { "$kind 缺少偶数 seed 练习" }
        val odd = checkNotNull(stepPractice(kind, 1)) { "$kind 缺少奇数 seed 练习" }
        assertNotEquals("$kind 两种固定 seed 必须产生不同变式", even, odd)
        listOf(even, odd).forEach { practice ->
            assertEquals(practice, stepPractice(kind, practice.seed))
            assertTrue(practice.code.isNotEmpty())
            assertTrue("$kind 至少一道预测题", practice.steps.any { it.question != null })
            practice.steps.forEach { step ->
                assertTrue("$kind 代码行越界", step.codeLine in 1..practice.code.size)
                step.question?.let { question ->
                    assertEquals("$kind 选项必须互不相同", question.options.distinct(), question.options)
                    assertTrue(question.answer in question.options.indices)
                    assertTrue(question.hint.isNotBlank())
                }
            }
        }
        return even to odd
    }

    private fun answers(practice: StepPractice) = practice.steps.mapNotNull { step ->
        step.question?.let { it.options[it.answer] }
    }

    @Test fun linkedPracticeShowsLostNodesOnlyWithoutSavedNext() {
        val (saved, omitted) = variants(CourseInteraction.LINKED_SUCCESSOR)
        assertTrue(saved.steps.none { step -> step.lines.any { it.startsWith("暂时失去入口") } })
        assertTrue(omitted.steps.any { step -> step.lines.any { it.startsWith("暂时失去入口") } })
        assertTrue(answers(saved).contains("能，后继仍然可达"))
        assertTrue(answers(omitted).any { it.startsWith("会丢失") })
    }

    @Test fun bracketPracticeDistinguishesBalancedAndMismatch() {
        val (balanced, mismatch) = variants(CourseInteraction.BRACKET_STACK)
        assertTrue(balanced.steps.last().lines.any { it.contains("括号匹配") })
        assertTrue(mismatch.steps.last().lines.any { it.contains("栈顶括号类型不匹配") })
        assertTrue(answers(mismatch).contains("拒绝匹配"))
        assertTrue(answers(balanced).contains("弹出栈顶"))
    }

    @Test fun fifoPracticePredictsHeadAndEmptyBoundary() {
        val (bfs, empty) = variants(CourseInteraction.FIFO_QUEUE)
        assertTrue(answers(bfs).any { it.startsWith("队头") })
        assertTrue(answers(empty).contains("返回无元素"))
        assertTrue(empty.steps.any { it.text.contains("没有元素可取") })
    }

    @Test fun bubblePracticePredictsSwapsIncludingEqualValues() {
        val (sample, small) = variants(CourseInteraction.BUBBLE_SORT)
        assertTrue(answers(sample).containsAll(listOf("交换", "不交换")))
        assertTrue(sample.steps.any { it.question?.hint?.contains("相等也不交换") == true })
        assertTrue(small.steps.last().text.contains("已有序"))
    }

    @Test fun insertionPracticePredictsShiftOrInsert() {
        val (sample, small) = variants(CourseInteraction.INSERTION_SORT)
        assertTrue(answers(sample).contains("右移这个元素"))
        assertTrue(answers(small).containsAll(listOf("右移这个元素", "停止并插入 key")))
        assertTrue(sample.steps.any { it.text == "右移一格，空位左移。" })
    }

    @Test fun mergePracticePredictsStableHeadChoice() {
        val (sample, other) = variants(CourseInteraction.MERGE_SORT)
        assertTrue(sample.steps.any { it.question?.hint?.contains("相等时取左首") == true })
        assertTrue(answers(sample).containsAll(listOf("取左首", "取右首")))
        assertTrue(other.steps.any { it.actionIsMerged() })
    }

    private fun PracticeStep.actionIsMerged() = text == "这一区间已经有序。"

    @Test fun quickPracticePredictsBothSidesOfPartition() {
        val (sample, equal) = variants(CourseInteraction.QUICK_PARTITION)
        assertTrue(answers(sample).containsAll(listOf("换入左区，边界右移", "留在右区")))
        assertTrue(answers(equal).isNotEmpty())
        assertTrue(answers(equal).all { it == "留在右区" })
        assertTrue(equal.steps.last().text == "基准落到最终位置。")
    }

    @Test fun pathPracticeSeparatesBfsAndDijkstraObjectives() {
        val (bfs, dijkstra) = variants(CourseInteraction.GRAPH_OBJECTIVE)
        assertTrue(bfs.code.any { it.contains("popFront") })
        assertTrue(dijkstra.code.any { it.contains("popMinimumDistance") })
        assertTrue(bfs.steps.last().text.contains("A → B"))
        assertTrue(dijkstra.steps.last().text.contains("A → C → B"))
        assertTrue(answers(dijkstra).contains("更新距离并入队"))
    }

    @Test fun dfsPracticePredictsRecursionAndDisconnectedBoundary() {
        val (connected, disconnected) = variants(CourseInteraction.GRAPH_DFS)
        assertEquals("DFS · 已访问 4 个节点", connected.steps.last().title)
        assertEquals("DFS · 已访问 2 个节点", disconnected.steps.last().title)
        assertEquals("访问顺序：A → B", disconnected.steps.last().lines.first())
        assertTrue(answers(connected).any { it.startsWith("递归访问") })
    }

    @Test fun treePracticePredictsVisitOrderForTwoOrders() {
        val (inorder, postorder) = variants(CourseInteraction.TREE_TRAVERSALS)
        assertTrue(inorder.steps.last().lines.any { it == "已记录：D → B → E → A → C" })
        assertTrue(postorder.steps.last().lines.any { it == "已记录：D → E → B → C → A" })
        assertTrue(inorder.code != postorder.code)
        assertTrue(answers(postorder).isNotEmpty())
    }

    @Test fun kruskalPracticePredictsAcceptOrSkipForTreeAndForest() {
        val (tree, forest) = variants(CourseInteraction.KRUSKAL)
        assertTrue(tree.steps.last().lines.any { it.startsWith("总权重：6") })
        assertTrue(forest.steps.last().lines.any { it.startsWith("总权重：3") })
        assertTrue(answers(tree).containsAll(listOf("接受这条边", "跳过这条边")))
        assertTrue(answers(forest).contains("跳过这条边"))
    }

    @Test fun boundPracticePredictsBoundaryMovesAndFinalAnswer() {
        val (repeat, missing) = variants(CourseInteraction.LOWER_BOUND)
        assertTrue(repeat.steps.last().lines.any { it.contains("答案下标：1") })
        assertTrue(missing.steps.last().lines.any { it.contains("答案下标：3") })
        assertTrue(answers(repeat).containsAll(listOf("lo = mid + 1", "hi = mid")))
        assertTrue(answers(missing).all { it == "lo = mid + 1" })
    }

    @Test fun windowPracticePredictsLeftBoundaryAfterDuplicate() {
        val (repeat, other) = variants(CourseInteraction.SLIDING_WINDOW)
        assertTrue(answers(repeat).contains("left = 1"))
        assertTrue(answers(other).contains("left = 2"))
        assertTrue(repeat.steps.last().title.contains("best = 3"))
        assertTrue(other.steps.last().title.contains("best = 3"))
    }

    @Test fun knapsackPracticePredictsTakeSkipAndCapacityBoundary() {
        val (sample, tight) = variants(CourseInteraction.ZERO_ONE_KNAPSACK)
        assertTrue(answers(sample).containsAll(listOf("取这个物品", "装不下，沿用上一行")))
        assertTrue(answers(tight).isNotEmpty())
        assertTrue(answers(tight).all { it == "装不下，沿用上一行" })
        assertTrue(tight.steps.last().lines.any { it.contains("当前最优=0") })
    }

    @Test fun practiceSeedAndStepSurviveAttemptRestore() {
        CourseInteraction.entries.forEach { kind ->
            val lesson = lesson(kind)
            val stored = CourseAttempt(1, practiceSeed = 3, practiceSolved = 1, practiceStep = 2).checked(lesson)
            assertEquals("$kind seed 恢复", 3, stored.practiceSeed)
            assertEquals("$kind 步位置恢复", 2, stored.practiceStep)
            assertEquals(stepPractice(kind, 3), stepPractice(kind, stored.practiceSeed))
            assertEquals(0, CourseAttempt(1, practiceStep = -1).checked(lesson).practiceStep)
            assertEquals(0, CourseAttempt(1, practiceStep = 2).checked(lesson.copy(version = 2)).practiceStep)
        }
    }

    private fun lesson(interaction: CourseInteraction) = CourseLesson(
        id = interaction.name, version = 1, title = "Test", topic = CourseTopic.ARRAY, objective = "Test",
        prerequisites = emptyList(), estimatedMinutes = 1, explanation = "", interaction = interaction,
        check = CourseCheck("Test",
            listOf(TrainingChoice(interaction.correctAnswer(), "Correct"), TrainingChoice("wrong", "Wrong")), "Test"),
        source = "Test", license = "Test", reviewStatus = "reviewed",
    )
}
