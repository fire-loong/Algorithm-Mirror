package com.algorithmmirror.experiment

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KmpCourseTest {
    private val alphabet = listOf('a', 'b')

    private fun strings(length: Int): List<String> =
        if (length == 0) listOf("")
        else strings(length - 1).flatMap { prefix -> alphabet.map { prefix + it } }

    /** 独立前缀函数参考：直接比较每个前缀的真前后缀。 */
    private fun prefixReference(pattern: String): List<Int> = pattern.indices.map { end ->
        (1..end).filter { length ->
            pattern.substring(0, length) == pattern.substring(end - length + 1, end + 1)
        }.maxOrNull() ?: 0
    }

    private fun lastFrame(text: String, pattern: String) = kmpTrace(text, pattern).last()

    @Test fun everyScenarioMatchesBruteForce() {
        listOf(
            "sample", "full", "none", "single", "repeat", "fallback",
            "overlap", "longPattern", "emptyText", "emptyPattern",
        ).forEach { scenario ->
            val (text, pattern) = kmpCase(scenario)
            val frames = kmpTrace(text, pattern)
            assertEquals(scenario, kmpBruteForce(text, pattern), frames.last().matches)
            assertEquals(scenario, frames, kmpTrace(text, pattern))
            assertEquals(scenario, prefixReference(pattern), frames.last().pi.map { it ?: 0 })
        }
        assertEquals(listOf(0, 2, 4), lastFrame("abababab", "abab").matches)
        assertEquals(listOf(0, 1, 2, 3), lastFrame("aaaaa", "aa").matches)
        assertEquals(listOf(0, 1, 2), lastFrame("aaaa", "aa").matches)
        assertEquals("0,2,4", CourseInteraction.KMP_MATCH.correctAnswer())
    }

    @Test fun exhaustiveSmallInputsAgreeWithBruteForce() {
        (0..4).forEach { textLength ->
            strings(textLength).forEach { text ->
                (0..3).forEach { patternLength ->
                    strings(patternLength).forEach { pattern ->
                        assertEquals(
                            "text=$text pattern=$pattern",
                            kmpBruteForce(text, pattern),
                            kmpTrace(text, pattern).last().matches,
                        )
                    }
                }
            }
        }
    }

    @Test fun failureOnlyMovesPatternIndexAndSupportsOverlap() {
        listOf("sample", "fallback", "repeat", "overlap").forEach { scenario ->
            val (text, pattern) = kmpCase(scenario)
            val frames = kmpTrace(text, pattern)
            val search = frames.filter { it.phase == KmpPhase.SEARCH && it.i >= 0 }
            assertEquals("$scenario i 不应后退", search.map { it.i }.sorted(), search.map { it.i })
            frames.forEach { frame ->
                assertTrue("$scenario 代码行越界", frame.action.line in 1..kmpCode.size)
                assertTrue("$scenario j 越界", frame.j in 0..pattern.length)
                assertTrue("$scenario pi 长度", frame.pi.size == pattern.length)
            }
            val emitted = frames.filter { it.action == KmpAction.EMIT }
            assertEquals(frames.last().matches.size, emitted.size)
        }
        val fallbackFrames = kmpTrace("ababac", "ababab").filter { it.action == KmpAction.FALLBACK }
        assertTrue("连续回退至少发生两次", fallbackFrames.size >= 2)
        assertEquals(fallbackFrames.map { it.i }.distinct().size, 1)
        assertTrue(fallbackFrames.map { it.j }.let { values -> values == values.sortedDescending() })
    }

    @Test fun emptyAndOversizedInputsAreDefinedAsNoMatch() {
        assertEquals(emptyList<Int>(), lastFrame("", "ab").matches)
        assertEquals(emptyList<Int>(), lastFrame("abc", "").matches)
        assertEquals(emptyList<Int>(), lastFrame("ab", "abcde").matches)
        assertTrue(kmpTrace("abc", "").last().pi.isEmpty())
        assertTrue(kmpTrace("", "ab").last().pi.toList() == listOf(0, 0))
        assertEquals(listOf(0), lastFrame("a", "a").matches)
    }

    @Test fun interactionMetadataCoversScenariosAndIssue() {
        val ids = CourseInteraction.KMP_MATCH.operations.map { it.id }
        assertTrue(ids.containsAll(listOf(
            "sample", "full", "none", "single", "repeat", "fallback",
            "overlap", "longPattern", "emptyText", "emptyPattern",
        )))
        assertEquals(listOf("sample", "none", "overlap"),
            CourseInteraction.KMP_MATCH.requiredOperations.map { it.id })
        assertEquals(Difficulty.KMP, CourseInteraction.KMP_MATCH.practiceIssue)
        assertEquals("KMP · 前缀函数与失配回退", CourseInteraction.KMP_MATCH.skill)
    }

    @Test fun stepPracticeHasTwoStableVariants() {
        val sample = stepPractice(CourseInteraction.KMP_MATCH, 0)
        val fallback = stepPractice(CourseInteraction.KMP_MATCH, 1)
        assertTrue(sample != fallback)
        listOf(sample, fallback).forEach { practice ->
            assertEquals(practice, stepPractice(CourseInteraction.KMP_MATCH, practice.seed))
            practice.steps.forEach { step ->
                assertTrue(step.codeLine in 1..practice.code.size)
                step.question?.let { question ->
                    assertEquals(question.options.distinct(), question.options)
                    assertTrue(question.answer in question.options.indices)
                    assertTrue(question.hint.isNotBlank())
                }
            }
        }
        assertTrue(sample.steps.any { it.question?.prompt?.contains("命中起点") == true })
        assertTrue(fallback.steps.any { it.question?.prompt?.contains("j 回退") == true })
        assertTrue(sample.steps.any { it.text.contains("命中起点") })
        assertTrue(sample.steps.last().text.contains("0, 2, 4"))
        assertTrue(fallback.steps.last().text.contains("无"))
    }

    @Test fun visualsShareTraceAndStayInRange() {
        for (seed in 0..3) {
            val practice = stepPractice(CourseInteraction.KMP_MATCH, seed)
            val visuals = practice.steps.indices.map {
                checkNotNull(practiceVisual(CourseInteraction.KMP_MATCH, seed, it))
            }
            assertEquals(practice.steps.size, visuals.size)
            assertTrue(visuals.all { visual ->
                visual.hasVisual { it is TextAlignVisual } && visual.hasVisual { it is ArrayVisual }
            })
            assertEquals(visuals.map { it.describe() }.distinct().size, visuals.size)
        }
    }

    private fun PracticeVisual.hasVisual(predicate: (PracticeVisual) -> Boolean): Boolean =
        predicate(this) || (this is CompositeVisual && parts.any { it.hasVisual(predicate) })

    @Test fun attemptRestoreKeepsStepAndVersionMigrationResetsIt() {
        val lesson = CourseLesson(
            id = "kmp", version = 1, title = "KMP", topic = CourseTopic.STRING, objective = "",
            prerequisites = emptyList(), estimatedMinutes = 4, explanation = "",
            interaction = CourseInteraction.KMP_MATCH,
            check = CourseCheck("", listOf(TrainingChoice("x", "x"), TrainingChoice("y", "y")), ""),
            source = "", license = "", reviewStatus = "reviewed",
        )
        val stored = CourseAttempt(1, practiceSeed = 1, practiceStep = 3).checked(lesson)
        assertEquals(1, stored.practiceSeed)
        assertEquals(3, stored.practiceStep)
        assertEquals(stored, stored.checked(lesson))
        val migrated = stored.copy(version = 0).checked(lesson)
        assertEquals(0, migrated.practiceStep)
        assertEquals(0, migrated.practiceSolved)
    }
}
