package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StepPracticeTest {
    private val kinds = listOf(
        CourseInteraction.BINARY_BOUNDARY,
        CourseInteraction.MIN_HEAP,
        CourseInteraction.UNION_FIND,
        CourseInteraction.TOPOLOGICAL,
        CourseInteraction.MONOTONIC_STACK,
        CourseInteraction.COIN_CHANGE,
        CourseInteraction.GREEDY_INTERVALS,
        CourseInteraction.PREFIX_SUM,
        CourseInteraction.DIFFERENCE_ARRAY,
    )

    @Test fun stepPracticeKindsHaveTwoVariants() {
        kinds.forEach { kind ->
            val practices = (0..7).map { seed -> checkNotNull(stepPractice(kind, seed)) { "$kind 缺少步骤练习" } }
            practices.forEach { practice ->
                assertTrue(practice.steps.isNotEmpty())
                assertTrue(practice.code.isNotEmpty())
                practice.steps.forEach { step ->
                    assertTrue("$kind 代码行越界", step.codeLine in 1..practice.code.size)
                    step.question?.let { question ->
                        assertTrue(question.options.size >= 2)
                        assertEquals(question.options.distinct(), question.options)
                        assertTrue(question.answer in question.options.indices)
                        assertTrue(question.hint.isNotBlank())
                    }
                }
                for (seed in 0..7) assertEquals(practice, stepPractice(kind, practice.seed))
            }
            val fingerprints = practices.map { practice ->
                practice.steps.joinToString("|") { it.title + it.lines.joinToString(",") }
            }
            assertTrue("$kind 需要至少两种变式", fingerprints.distinct().size >= 2)
        }
    }

    @Test fun binaryQuestionsFollowTheTraceComparison() {
        val practice = checkNotNull(stepPractice(CourseInteraction.BINARY_BOUNDARY, 0))
        assertTrue(practice.steps.any { it.question?.hint?.contains("命中") == true })
        assertTrue(practice.steps.all { step ->
            step.question == null || step.question.options.any { it.startsWith("保留") || it.startsWith("命中") }
        })
    }

    @Test fun coinPracticeShowsFinalDpState() {
        val practice = checkNotNull(stepPractice(CourseInteraction.COIN_CHANGE, 0))
        assertTrue(practice.steps.last().lines.any { it.contains("2") })
        assertTrue(practice.steps.any { it.question?.hint?.contains("硬币") == true })
    }

    @Test fun heapPracticeCoversInsertAndExtractQuestions() {
        assertTrue(stepPractice(CourseInteraction.MIN_HEAP, 0)!!.steps.any { step ->
            step.question?.prompt?.contains("上浮") == true
        })
        assertTrue(stepPractice(CourseInteraction.MIN_HEAP, 1)!!.steps.any { step ->
            step.question?.prompt?.contains("孩子") == true || step.question?.prompt?.contains("最小值") == true
        })
    }

    @Test fun topologicalPracticeAsksNodeAndEdgeSteps() {
        val practice = checkNotNull(stepPractice(CourseInteraction.TOPOLOGICAL, 0))
        assertTrue(practice.steps.any { it.question?.prompt?.contains("零入度") == true })
        assertTrue(practice.steps.any { it.question?.prompt?.contains("出边") == true })
    }

    @Test fun unionPracticeExplainsJoinOrSkip() {
        val practice = checkNotNull(stepPractice(CourseInteraction.UNION_FIND, 0))
        val answers = practice.steps.mapNotNull { it.question?.answer }.toSet()
        assertTrue(answers.isNotEmpty())
        assertTrue(practice.steps.filter { it.question != null }.all { it.question!!.options.size == 2 })
    }

    @Test fun monotonicPracticeUsesTraceQuestions() {
        val practice = checkNotNull(stepPractice(CourseInteraction.MONOTONIC_STACK, 0))
        assertTrue(practice.steps.any { it.question?.prompt?.contains("下一个更大元素") == true })
    }

    @Test fun otherInteractionsFallBackToStaticPractice() {
        CourseInteraction.entries.filter { it !in kinds }.forEach { kind ->
            assertEquals(null, stepPractice(kind, 0))
            assertTrue(practiceVariant(kind, 0) != null)
        }
    }
}
