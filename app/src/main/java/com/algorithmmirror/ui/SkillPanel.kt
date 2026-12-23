package com.algorithmmirror.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.*

@Composable
internal fun RecommendationDetails(item: Recommendation, disable: () -> Unit) {
    var open by rememberSaveable(item.lesson.id) { mutableStateOf(false) }
    TextButton(onClick = { open = !open }) { Text(if (open) "收起依据" else "为什么推荐这道题？") }
    if (open) WorkPanel {
        Text(item.reason)
        TextButton(onClick = disable) { Text("关闭每日建议") }
        Text("可在今日复习里重新开启。", color = SecondaryText)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SkillPanel(lesson: CourseLesson, attempt: CourseAttempt, state: SkillState, save: (CourseAttempt) -> Unit) {
    val evidence = attempt.evidence
    WorkPanel {
        Text("技能 · ${lesson.interaction.skill ?: lesson.title}", style = StudyStyle.heading)
        Text(state.label + if (evidence.manual == null) " · 依据作答与复习" else " · 我的标记", color = Mint)
        Text(evidence.describe(), style = StudyStyle.caption)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(SkillState.REVIEW to "没掌握", SkillState.LEARNING to "继续练习",
                SkillState.MASTERED to "已掌握", null to "自动判断").forEach { (mark, label) ->
                FilterChip(selected = evidence.manual == mark,
                    onClick = { save(attempt.copy(evidence = evidence.copy(manual = mark))) },
                    label = { Text(label) }, modifier = Modifier.heightIn(min = StudyStyle.touch))
            }
        }
        val stepPractice = stepPractice(lesson.interaction, attempt.practiceSeed)
        if (stepPractice != null) {
            StepPracticePanel(stepPractice, attempt, lesson.interaction.practiceIssue, save)
        } else {
            val variant = practiceVariant(lesson.interaction, attempt.practiceSeed)
            if (variant != null) {
                var answer by remember(variant) { mutableStateOf<String?>(null) }
                val issue = lesson.interaction.practiceIssue
                Text("换题练习 · ${variant.prompt}", style = StudyStyle.heading)
                if (attempt.practiceSolved > 0) Text("已答对 ${attempt.practiceSolved} 道换题练习。", style = StudyStyle.caption)
                FlowRow {
                    variant.options.forEach { option ->
                        TextButton(onClick = {
                            answer = option
                            if (option != variant.answer) save(attempt.copy(evidence = evidence.miss(issue)))
                        }, modifier = Modifier.semantics { selected = answer == option }) {
                            Text(option)
                        }
                    }
                }
                if (answer != null) {
                    val ok = answer == variant.answer
                    Text((if (ok) "正确。" else "再试一次。") + variant.basis,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (ok) Mint else Amber)
                    if (ok) TextButton(onClick = {
                        save(attempt.copy(
                            practiceSeed = attempt.practiceSeed + 1,
                            practiceSolved = attempt.practiceSolved + 1,
                            evidence = evidence.solved(issue),
                        ))
                    }) { Text("再来一题") } else TextButton(onClick = { answer = null }) { Text("再试一次") }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StepPracticePanel(
    practice: StepPractice,
    attempt: CourseAttempt,
    issue: Difficulty,
    save: (CourseAttempt) -> Unit,
) {
    val index = attempt.practiceStep.coerceIn(0, practice.lastIndex)
    val step = practice.steps[index]
    val question = step.question
    var picked by remember(practice.seed, index) { mutableStateOf<Int?>(null) }
    Text("步骤练习 · ${index + 1} / ${practice.steps.size}", style = StudyStyle.heading)
    if (attempt.practiceSolved > 0) Text("已答对 ${attempt.practiceSolved} 组步骤练习。", style = StudyStyle.caption)
    Text(step.title, style = StudyStyle.heading)
    step.lines.forEach { line -> Text(line, style = StudyStyle.caption) }
    Text("伪代码 · 第 ${step.codeLine} 行", style = StudyStyle.caption, color = SecondaryText)
    Text(practice.code.getOrElse(step.codeLine - 1) { practice.code.last() }, style = StudyStyle.caption, color = Mint)
    Text(step.text)
    fun advance() {
        val next = (index + 1).coerceAtMost(practice.lastIndex)
        save(attempt.copy(
            practiceStep = next,
            practiceSolved = attempt.practiceSolved + if (next == practice.lastIndex) 1 else 0,
            evidence = attempt.evidence.solved(issue),
        ))
    }
    if (question != null) {
        Text(question.prompt, Modifier.padding(top = StudyStyle.gap))
        FlowRow {
            question.options.forEachIndexed { optionIndex, option ->
                TextButton(onClick = {
                    picked = optionIndex
                    if (optionIndex != question.answer) save(attempt.copy(evidence = attempt.evidence.miss(issue)))
                }, modifier = Modifier.semantics { selected = picked == optionIndex }) { Text(option) }
            }
        }
        if (picked != null) {
            val ok = picked == question.answer
            Text((if (ok) "正确。" else "再试一次。") + question.hint,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (ok) Mint else Amber)
            when {
                !ok -> TextButton(onClick = { picked = null }) { Text("重新选择") }
                index >= practice.lastIndex -> {
                    Text("本组步骤练习完成。", color = Mint)
                    TextButton(onClick = {
                        save(attempt.copy(practiceSeed = attempt.practiceSeed + 1, practiceStep = 0))
                    }) { Text("再来一组") }
                }
                else -> TextButton(onClick = { advance() }) { Text("进入下一步") }
            }
        }
    } else if (index < practice.lastIndex) {
        TextButton(onClick = { advance() }) { Text("下一步") }
    } else {
        Text("本组步骤练习完成。", color = Mint)
        TextButton(onClick = {
            save(attempt.copy(practiceSeed = attempt.practiceSeed + 1, practiceStep = 0))
        }) { Text("再来一组") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(onClick = { save(attempt.copy(practiceStep = (index - 1).coerceAtLeast(0))) },
            enabled = index > 0, modifier = Modifier.heightIn(min = StudyStyle.touch)) { Text("上一步") }
        TextButton(onClick = { save(attempt.copy(practiceStep = 0)) },
            modifier = Modifier.heightIn(min = StudyStyle.touch)) { Text("重置") }
    }
}
