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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig

@Composable
internal fun HomeScreen(
    resumeLesson: String,
    todayLesson: String?,
    reviewSummary: String,
    reviewCount: Int?,
    recommendation: com.algorithmmirror.experiment.Recommendation?,
    onDisableSuggestions: () -> Unit,
    binaryResumeLabel: String,
    onResume: () -> Unit,
    onToday: () -> Unit,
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
            val todayDescription = todayLesson ?: "从课程目录选择微课"
            if (showColumns) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EntryCard("今日练习", todayDescription, onToday, Modifier.weight(1f))
                    EntryCard("课程目录", "微课与完整实验", onCatalog, Modifier.weight(1f))
                }
            } else {
                EntryCard("今日练习", todayDescription, onToday)
                EntryCard("课程目录", "微课与完整实验", onCatalog)
            }
            if (recommendation != null) RecommendationDetails(recommendation, onDisableSuggestions)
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
