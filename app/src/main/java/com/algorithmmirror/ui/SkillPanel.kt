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
        var seed by rememberSaveable { mutableIntStateOf(0) }
        val variant = practiceVariant(lesson.interaction, seed + evidence.wrong.values.sum())
        if (variant != null) {
            var answer by remember(variant) { mutableStateOf<String?>(null) }
            Text("换题练习 · ${variant.prompt}", style = StudyStyle.heading)
            FlowRow {
                variant.options.forEach { option ->
                    TextButton(onClick = { answer = option }, modifier = Modifier.semantics { selected = answer == option }) {
                        Text(option)
                    }
                }
            }
            if (answer != null) {
                val ok = answer == variant.answer
                Text((if (ok) "正确。" else "再试一次。") + variant.basis,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = if (ok) Mint else Amber)
                if (ok) TextButton(onClick = { seed++ }) { Text("再来一题") }
            }
        }
    }
}
