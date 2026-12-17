package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.CourseAttempt
import com.algorithmmirror.experiment.CourseExperiment
import com.algorithmmirror.experiment.CourseLesson
import com.algorithmmirror.experiment.CourseProgress

@Composable
internal fun CourseCatalog(
    lessons: List<CourseLesson>,
    progress: CourseProgress,
    onLesson: (CourseLesson) -> Unit,
    onExperiment: (CourseExperiment) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    LearningPage("课程目录", "‹ 首页", onBack) {
        lessons.groupBy { it.topic }.forEach { (topic, units) ->
            WorkPanel {
                Text(topic.title, style = MaterialTheme.typography.titleLarge)
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { lesson ->
                        val attempt = progress.attempt(lesson)
                        val status = when {
                            attempt.completed(lesson) -> "已完成"
                            lesson.id in progress.attempts -> "学习中"
                            else -> "未开始"
                        }
                        OutlinedButton(
                            onClick = { onLesson(lesson) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(lesson.title) }
                        Text("$status · 约 ${lesson.estimatedMinutes} 分钟", color = SecondaryText)
                    }
                    ExperimentLinks(topic.experiments, onExperiment)
                }
            }
        }
        WorkPanel {
            val finished = lessons.count { progress.attempt(it).completed(it) }
            Text("微课进度 $finished/${lessons.size}", style = MaterialTheme.typography.titleMedium)
            TextButton(
                onClick = { confirmClear = true }, enabled = progress.attempts.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("清除课程进度") }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("清除本机微课进度？") },
            text = { Text("将清除微课的运行记录、检查题作答和继续学习位置。") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    confirmClear = false
                }) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("取消") } },
        )
    }
}

@Composable
internal fun CourseLessonScreen(
    lesson: CourseLesson,
    attempt: CourseAttempt,
    onAttempt: (CourseAttempt) -> Unit,
    onAnswer: (String) -> Unit,
    onExperiment: (CourseExperiment) -> Unit,
    onBack: () -> Unit,
    backLabel: String,
) {
    LearningPage("微课", backLabel, onBack) {
        WorkPanel {
            Text(lesson.title, style = MaterialTheme.typography.headlineSmall)
            Text(
                "约 ${lesson.estimatedMinutes} 分钟 · 先修建议 ${lesson.prerequisites.joinToString("、")}",
                Modifier.padding(vertical = 6.dp), color = SecondaryText,
            )
            Text(lesson.objective, style = MaterialTheme.typography.titleMedium, color = Mint)
            Text(lesson.explanation, Modifier.padding(top = 8.dp))
        }
        if (lesson.interaction.isTrace) {
            GuidedCourseExercise(lesson, attempt, onAttempt)
        } else {
            val result = remember(lesson, attempt.operation) { attempt.operation?.let(lesson.interaction::run) }
            WorkPanel {
                Text("动手比较 · ${attempt.explored.size}/${lesson.interaction.operations.size}", style = MaterialTheme.typography.titleMedium)
                lesson.interaction.operations.forEach { operation ->
                    Button(
                        onClick = { onAttempt(attempt.run(lesson, operation.id)) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text(if (operation.id == attempt.operation) "当前 · ${operation.label}" else operation.label) }
                }
                if (result != null) {
                    Column(Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                        Text(result.summary, style = MaterialTheme.typography.titleMedium, color = Mint)
                        Text(result.detail, color = SecondaryText)
                    }
                }
            }
        }
        WorkPanel {
            Text("理解检查", style = MaterialTheme.typography.titleMedium)
            Text(lesson.check.prompt, Modifier.padding(vertical = 8.dp))
            val ready = attempt.canAnswer(lesson)
            if (!ready) Text(
                if (lesson.interaction.isTrace) "完成常规场景和边界场景后再作答。" else "先运行两种操作，再选择答案。",
                color = SecondaryText,
            )
            lesson.check.options.forEach { option ->
                OutlinedButton(
                    onClick = { onAnswer(option.id) },
                    enabled = ready,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (attempt.answer == option.id) "已选 · ${option.label}" else option.label) }
            }
            if (attempt.answer != null) {
                val completed = attempt.completed(lesson)
                Column(Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(if (completed) "作答正确 · 微课已完成" else "还需核对 · 可改选答案", color = if (completed) Mint else Amber)
                    if (completed) Text(lesson.check.basis, Modifier.padding(top = 4.dp))
                }
            }
            if (attempt.operation != null) {
                TextButton(
                    onClick = { onAttempt(CourseAttempt(lesson.version)) }, modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("重做本课") }
            }
        }
        WorkPanel {
            if (lesson.topic.experiments.isNotEmpty()) {
                Text("完整实验", style = MaterialTheme.typography.titleMedium)
                ExperimentLinks(lesson.topic.experiments, onExperiment)
            }
            Text(lesson.source, Modifier.padding(top = 8.dp), color = SecondaryText, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ExperimentLinks(experiments: List<CourseExperiment>, onOpen: (CourseExperiment) -> Unit) {
    experiments.forEach { experiment ->
        TextButton(onClick = { onOpen(experiment) }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(experiment.title)
        }
    }
}
