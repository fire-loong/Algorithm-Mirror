package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig
import com.algorithmmirror.experiment.PathTask
import com.algorithmmirror.experiment.TodayPath

@Composable
internal fun HomeScreen(
    resumeLesson: String,
    path: TodayPath?,
    pathDone: Set<String>,
    reviewSummary: String,
    reviewCount: Int?,
    onDisableSuggestions: () -> Unit,
    onPathTask: (PathTask) -> Unit,
    onPathContinue: () -> Unit,
    onPathSkip: () -> Unit,
    onPathPause: () -> Unit,
    binaryResumeLabel: String,
    onResume: () -> Unit,
    onReview: () -> Unit,
    onCatalog: () -> Unit,
    onProblem: () -> Unit,
    onResumeBinary: () -> Unit,
    onCourse: () -> Unit,
    onTraining: () -> Unit,
    onLinked: () -> Unit,
    onGraph: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val showColumns = maxWidth >= 650.dp
        Column(
            Modifier.widthIn(max = 840.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(StudyStyle.gap),
        ) {
            Text("算法镜", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (BuildConfig.LOCAL_TRIAL) {
                Text(
                    "核心课程离线可用，云端识别与讲解需联网并逐次确认。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
            }
            WorkPanel {
                Text("学习进度 · 接着学", color = StudyStyle.active, style = StudyStyle.caption)
                Text(resumeLesson, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().padding(top = StudyStyle.gap).heightIn(min = StudyStyle.touch)) {
                    Text("继续学习")
                }
            }
            EntryCard(
                title = "今日复习",
                description = reviewSummary,
                onClick = onReview,
                badge = reviewCount?.takeIf { it > 0 }?.let { "$it 项" },
            )
            if (path != null) {
                TodayPathPanel(path, pathDone, onPathTask, onPathContinue, onPathSkip, onPathPause, onDisableSuggestions)
            } else {
                WorkPanel {
                    Text("今日路径 · 个性化建议已关闭", style = StudyStyle.heading)
                    Text("开启后按到期复习、未解决错因和先修关系安排 2–3 个短任务。", color = SecondaryText)
                }
            }
            EntryCard("课程目录", "27 门微课与完整实验", onCatalog)
            EntryCard("本机题面", "拍照、图片或 PDF，经确认后云端识别与校对", onProblem)
            Text("实验与训练", style = MaterialTheme.typography.titleMedium)
            WorkPanel {
                Text(binaryResumeLabel, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                TextButton(onClick = onResumeBinary, modifier = Modifier.heightIn(min = 48.dp)) { Text("继续二分查找") }
            }
            if (showColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EntryCard("课程学习", "回放查找步骤，同步查看变量和代码。", onCourse, Modifier.weight(1f))
                    EntryCard("竞赛训练", "进入专项练习和内置代码测试。", onTraining, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EntryCard("链表反转", "连接指针，检查后继节点是否仍然可达。", onLinked, Modifier.weight(1f))
                    EntryCard("图最短路径", "切换 BFS 和 Dijkstra，比较边数与权重和。", onGraph, Modifier.weight(1f))
                }
            } else {
                EntryCard("课程学习", "回放查找步骤，同步查看变量和代码。", onCourse)
                EntryCard("竞赛训练", "进入专项练习和内置代码测试。", onTraining)
                EntryCard("链表反转", "连接指针，检查后继节点是否仍然可达。", onLinked)
                EntryCard("图最短路径", "切换 BFS 和 Dijkstra，比较边数与权重和。", onGraph)
            }
        }
    }
}

@Composable
private fun EntryCard(
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics { contentDescription = "$title，$description" },
        shape = StudyStyle.panel,
        color = Panel,
    ) {
        Row(
            Modifier.padding(StudyStyle.inset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = StudyStyle.heading, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }
            if (badge != null) {
                Surface(color = MintPanel, shape = RoundedCornerShape(percent = 50)) {
                    Text(
                        badge,
                        Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = StudyStyle.heading,
                        fontWeight = FontWeight.Bold,
                        color = Amber,
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayPathPanel(
    path: TodayPath,
    done: Set<String>,
    onTask: (PathTask) -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    onPause: () -> Unit,
    onDisable: () -> Unit,
) {
    val active = path.next(done)
    val finished = path.finishedCount(done)
    WorkPanel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("今日路径", style = StudyStyle.heading, modifier = Modifier.weight(1f))
            Text("$finished / ${path.tasks.size}", color = SecondaryText)
        }
        Text("约 ${path.minutes} 分钟 · 到期复习 → 没掌握 → 错因 → 继续练习 → 先修就绪", style = StudyStyle.caption, color = SecondaryText)
        if (path.tasks.isEmpty()) {
            Text("当前没有待安排任务，可以去复习或自由练习。", color = SecondaryText)
        }
        path.tasks.forEachIndexed { index, task ->
            val isDone = task.id in done
            val isSkipped = task.id in path.skipped
            val suffix = when {
                isDone -> " · 已完成"
                isSkipped -> " · 已跳过"
                else -> ""
            }
            Surface(
                onClick = { onTask(task) },
                enabled = !isDone && !isSkipped && !path.paused,
                color = if (task == active) Panel else Color.Transparent,
                shape = StudyStyle.panel,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .semantics { contentDescription = "第 ${index + 1} 项，${task.lesson.title}，${task.reason}" },
            ) {
                Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${index + 1}. ${task.lesson.title}$suffix", style = StudyStyle.heading,
                        color = if (isDone) Mint else SecondaryText)
                    Text("${task.kind.label} · ${task.lesson.estimatedMinutes} 分钟", style = StudyStyle.caption, color = SecondaryText)
                    Text(task.reason, style = StudyStyle.caption, color = SecondaryText)
                }
            }
        }
        if (path.paused) {
            Text("路径已暂停，恢复后从下一项继续。", style = StudyStyle.caption, color = Amber)
            Button(onClick = onPause, modifier = Modifier.heightIn(min = StudyStyle.touch)) { Text("恢复路径") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onContinue, enabled = active != null,
                    modifier = Modifier.weight(1f).heightIn(min = StudyStyle.touch)) {
                    Text(if (finished == 0) "开始今日路径" else "继续今日路径")
                }
                TextButton(onClick = onPause, modifier = Modifier.heightIn(min = StudyStyle.touch)) { Text("暂停") }
            }
        }
        if (active != null) {
            TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = StudyStyle.touch)) {
                Text("跳过「${active.lesson.title}」")
            }
        }
        path.blockedNote?.let { Text("待解锁 · $it", style = StudyStyle.caption, color = Amber) }
        TextButton(onClick = onDisable) { Text("关闭每日建议") }
    }
}
