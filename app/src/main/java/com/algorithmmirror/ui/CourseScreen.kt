package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.error
import com.algorithmmirror.experiment.CourseInteraction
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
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
        val finished = lessons.count { progress.attempt(it).completed(it) }
        Text("已完成 $finished / ${lessons.size} 门微课", style = StudyStyle.heading)
        LinearProgressIndicator(progress = { finished.toFloat() / lessons.size }, modifier = Modifier.fillMaxWidth())
        Text("建议顺序 · 二分边界 → lower_bound，FIFO 队列 → 拓扑排序，并查集 → Kruskal",
            style = StudyStyle.caption, color = SecondaryText)
        lessons.groupBy { it.topic }.forEach { (topic, units) ->
            Text(topic.title, style = StudyStyle.heading, color = StudyStyle.active)
            WorkPanel {
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    units.forEach { lesson ->
                        val attempt = progress.attempt(lesson)
                        val status = when {
                            attempt.completed(lesson) -> "已完成"
                            lesson.id in progress.attempts -> "学习中"
                            else -> "未开始"
                        }
                        val ratio = attempt.progress(lesson)
                        Surface(onClick = { onLesson(lesson) }, color = Panel) {
                            Column(Modifier.fillMaxWidth().heightIn(min = StudyStyle.touch).padding(vertical = 6.dp)) {
                                Text(lesson.title, style = StudyStyle.heading)
                                lesson.interaction.skill?.let { Text(it, color = Mint, style = StudyStyle.caption) }
                                Text("$status · 约 ${lesson.estimatedMinutes} 分钟", style = StudyStyle.caption,
                                    color = if (attempt.completed(lesson)) StudyStyle.active else SecondaryText)
                                if (ratio > 0f && ratio < 1f) {
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                        color = Mint,
                                        trackColor = Divider,
                                        drawStopIndicator = {},
                                    )
                                }
                            }
                        }
                    }
                    ExperimentLinks(topic.experiments, onExperiment)
                }
            }
        }
        WorkPanel {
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
    onRelated: (CourseInteraction) -> Unit,
    skill: com.algorithmmirror.experiment.SkillState,
    onExperiment: (CourseExperiment) -> Unit,
    onBack: () -> Unit,
    backLabel: String,
    focusPractice: Boolean = false,
    onFocusHandled: () -> Unit = {},
) {
    androidx.compose.runtime.key(lesson.id) {
        val scroll = androidx.compose.foundation.rememberScrollState()
        var practiceOffset by remember { mutableStateOf<Int?>(null) }
        androidx.compose.runtime.LaunchedEffect(focusPractice, practiceOffset) {
            val target = practiceOffset
            if (focusPractice && target != null) {
                scroll.animateScrollTo((target - 24).coerceAtLeast(0))
                onFocusHandled()
            }
        }
        LearningPage("微课", backLabel, onBack, scroll) {
            LessonBody(lesson, attempt, onAttempt, onAnswer, onRelated, onExperiment)
            androidx.compose.foundation.layout.Box(
                Modifier.onGloballyPositioned { practiceOffset = it.positionInParent().y.toInt() },
            ) { SkillPanel(lesson, attempt, skill, onAttempt) }
        }
    }
}

@Composable
private fun LessonBody(
    lesson: CourseLesson,
    attempt: CourseAttempt,
    onAttempt: (CourseAttempt) -> Unit,
    onAnswer: (String) -> Unit,
    onRelated: (CourseInteraction) -> Unit,
    onExperiment: (CourseExperiment) -> Unit,
) {
    val guided = lesson.interaction.guidedChoice
    val links = lesson.interaction.connectivity
    val union = lesson.interaction == CourseInteraction.UNION_FIND
    val heap = lesson.interaction == CourseInteraction.MIN_HEAP
    val prefix = lesson.interaction == CourseInteraction.PREFIX_SUM
    val difference = lesson.interaction == CourseInteraction.DIFFERENCE_ARRAY
    val monotonic = lesson.interaction == CourseInteraction.MONOTONIC_STACK
    val coin = lesson.interaction == CourseInteraction.COIN_CHANGE
    val backtrack = lesson.interaction == CourseInteraction.BACKTRACK_SUBSETS
    val lcs = lesson.interaction == CourseInteraction.LCS_TABLE
    Column {
        Text(lesson.title, style = MaterialTheme.typography.titleLarge)
        Text(lesson.objective, style = StudyStyle.caption, color = StudyStyle.active)
        var expanded by rememberSaveable(lesson.id) { mutableStateOf(!heap && !links && !guided) }
        TextButton(onClick = {
            expanded = !expanded
            if (expanded) onAttempt(attempt.copy(evidence = attempt.evidence.copy(
                hints = (attempt.evidence.hints + 1).coerceAtMost(9999))))
        }) {
            Text(if (expanded) "收起原理" else if (links || guided) "查看操作规则" else "看原理与下标公式")
        }
        if (expanded) {
            Text(
                "约 ${lesson.estimatedMinutes} 分钟 · 先修建议 ${lesson.prerequisites.joinToString("、")}",
                Modifier.padding(vertical = 6.dp), color = SecondaryText,
            )
            Text(lesson.explanation, Modifier.padding(top = StudyStyle.gap))
        }
    }
    if (guided) {
        SearchOrOrder(lesson, attempt, onAttempt)
    } else if (links) {
        ConnectivityExercise(lesson, attempt, onAttempt)
    } else if (heap) {
        HeapExercise(lesson, attempt, onAttempt)
    } else if (lesson.interaction.isTrace) {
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
            if (links || guided) "完成主场景和变式后再作答。" else if (heap) "任选一个数完成插入，再完成取出最小值。" else if (lesson.interaction.isTrace) "完成常规场景和边界场景后再作答。" else "先运行两种操作，再选择答案。",
            color = SecondaryText,
        )
        if (attempt.answer != null && !attempt.completed(lesson) && (links || guided || prefix || difference || monotonic || coin || backtrack || lcs)) {
            val hint = when {
                backtrack -> "每个元素都有选与不选两条分支；空集也算一个子集，所以是 2^n，不是阶乘。"
                lcs -> "字符相等走对角 +1；不等取上方或左方较大值。回溯时并列向上。"
                prefix -> "prefix[4] − prefix[1] = 9 − 3 = 6；半开区间 [1, 4) 不包含下标 4。"
                difference -> "r = 4 表示到下标 3 为止，a[4] 保持 5 不变。"
                monotonic -> "答案只看右侧且必须严格更大：5 属于 2，3 的右侧是 4。"
                coin -> "5 + 1 只用 2 枚；2 + 2 + 2 要 3 枚，dp 取更小的硬币数。"
                lesson.interaction == CourseInteraction.LOWER_BOUND -> "第一个 5 左边是 2。只命中任意一个 5 还不足以确定左边界。"
                lesson.interaction == CourseInteraction.TOPOLOGICAL -> "试着沿 1 → 2 → 3 → 1 走一圈。没有入度为零的起点。"
                union && attempt.answer == "0" -> "只在同大小时留小编号根。合并 0 与 3 前，两个集合各有几个节点？"
                union -> "3 在第二次合并后已有父节点。沿父指针找根，不能只看端点编号。"
                attempt.answer == "5" -> "最轻的三条边围成三角形，节点 3 还没有接入。"
                else -> "接入节点 3 时还有权重 3 的边。先比较它和权重 4 的边。"
            }
            Text(hint, Modifier.semantics { error(hint); liveRegion = LiveRegionMode.Polite }, color = Amber)
        }
        val retry = heap && attempt.answer != null && !attempt.completed(lesson)
        if (retry) Text(
            "9 只是临时移顶。先排除 9，再比较左右孩子 5 和 3，谁更小？",
            Modifier.semantics { error("请重新比较两个孩子的值") }, color = StudyStyle.warning,
        )
        lesson.check.options.filterNot { retry && it.id == "9" }.forEach { option ->
            OutlinedButton(
                onClick = { onAnswer(option.id) },
                enabled = ready,
                modifier = Modifier.semantics { selected = attempt.answer == option.id }.fillMaxWidth().heightIn(min = 48.dp),
            ) { Text(if (attempt.answer == option.id) "已选 · ${option.label}" else option.label) }
        }
        if (attempt.answer != null) {
            val completed = attempt.completed(lesson)
            Column(Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text(if (completed) "作答正确 · 微课已完成" else "还需核对 · 可改选答案", color = if (completed) Mint else Amber)
                if (completed) Text(lesson.check.basis, Modifier.padding(top = 4.dp))
            }
            if (!completed) CloudExplainPanel(lesson, attempt)
        }
        if (heap && attempt.completed(lesson)) HeapVariant(attempt, onAttempt)
        if (attempt.operation != null) {
            TextButton(
                onClick = { onAttempt(CourseAttempt(lesson.version)) }, modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("重做本课") }
        }
    }
    WorkPanel {
        if (lesson.topic.experiments.isNotEmpty()) {
            Text("完整实验", style = MaterialTheme.typography.titleMedium)
            if (heap) Text("Dijkstra 反复取出当前距离最小的候选。图实验展示优先队列条目和距离变化，不展示堆内部数组与交换。")
            ExperimentLinks(lesson.topic.experiments, onExperiment)
        }
        if (links) {
            TextButton(onClick = { onRelated(if (union) CourseInteraction.KRUSKAL else CourseInteraction.UNION_FIND) }) {
                Text(if (union) "下一课 · Kruskal 最小生成树" else "回看 · 并查集与路径压缩")
            }
        }
        val related = when (lesson.interaction) {
            CourseInteraction.BINARY_BOUNDARY -> CourseInteraction.LOWER_BOUND to "下一课 · lower_bound"
            CourseInteraction.LOWER_BOUND -> CourseInteraction.BINARY_BOUNDARY to "回看 · 二分边界"
            CourseInteraction.FIFO_QUEUE -> CourseInteraction.TOPOLOGICAL to "下一课 · 拓扑排序"
            CourseInteraction.TOPOLOGICAL -> CourseInteraction.FIFO_QUEUE to "回看 · FIFO 队列"
            CourseInteraction.PREFIX_SUM -> CourseInteraction.DIFFERENCE_ARRAY to "下一课 · 差分数组"
            CourseInteraction.DIFFERENCE_ARRAY -> CourseInteraction.PREFIX_SUM to "回看 · 前缀和"
            CourseInteraction.MONOTONIC_STACK -> CourseInteraction.COIN_CHANGE to "下一课 · 零钱兑换"
            CourseInteraction.COIN_CHANGE -> CourseInteraction.ZERO_ONE_KNAPSACK to "回看 · 0-1 背包"
            CourseInteraction.TREE_TRAVERSALS -> CourseInteraction.BACKTRACK_SUBSETS to "下一课 · 回溯子集"
            CourseInteraction.BACKTRACK_SUBSETS -> CourseInteraction.TREE_TRAVERSALS to "回看 · 树的遍历"
            CourseInteraction.ZERO_ONE_KNAPSACK -> CourseInteraction.LCS_TABLE to "下一课 · 最长公共子序列"
            CourseInteraction.LCS_TABLE -> CourseInteraction.COIN_CHANGE to "回看 · 零钱兑换"
            CourseInteraction.SLIDING_WINDOW -> CourseInteraction.MONOTONIC_DEQUE to "下一课 · 单调队列最大值"
            CourseInteraction.MONOTONIC_DEQUE -> CourseInteraction.SLIDING_WINDOW to "回看 · 滑动窗口"
            CourseInteraction.KMP_MATCH -> CourseInteraction.PREFIX_SUM to "回看 · 前缀和"
            CourseInteraction.TRIE_LOOKUP -> CourseInteraction.KMP_MATCH to "回看 · KMP 前缀函数"
            else -> null
        }
        related?.let { (kind, label) -> TextButton(onClick = { onRelated(kind) }) { Text(label) } }
        Text(lesson.source, Modifier.padding(top = 8.dp), color = SecondaryText, style = MaterialTheme.typography.bodySmall)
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
