package com.algorithmmirror.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.BuildConfig

@Composable
internal fun HomeScreen(
    resumeLabel: String,
    onResume: () -> Unit,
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = MintPanel) {
                    Text("⌘", Modifier.padding(horizontal = 9.dp, vertical = 4.dp), color = Mint)
                }
                Text("算法镜", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            if (BuildConfig.LOCAL_TRIAL) {
                Text(
                    "离线试用。学习记录仅保存在此设备，可在竞赛训练查看和删除。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText,
                )
            }
            WorkPanel {
                Text("二分查找", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(5.dp))
                Text("在有序数组中逐步缩小搜索区间。", color = SecondaryText)
                SearchIllustration()
                Text(resumeLabel, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
                Spacer(Modifier.height(6.dp))
                Button(onClick = onResume) { Text("继续二分查找") }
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
private fun EntryCard(title: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Panel,
        border = androidx.compose.foundation.BorderStroke(1.dp, Divider),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = SecondaryText)
            }
            Text("→", color = Mint, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun SearchIllustration() {
    Canvas(Modifier.fillMaxWidth().height(74.dp).padding(vertical = 10.dp)) {
        val pitch = minOf(size.width / 7f, 55.dp.toPx())
        val cell = pitch * 0.78f
        val top = 6.dp.toPx()
        val height = size.height - top * 2
        for (index in 0..6) {
            val left = index * pitch
            val middle = index == 3
            val fill = if (index in 2..4) MintPanel else Ink
            val stroke = if (middle) Mint else Divider
            val radius = CornerRadius(7.dp.toPx())
            drawRoundRect(fill, Offset(left, top), Size(cell, height), radius)
            drawRoundRect(stroke, Offset(left, top), Size(cell, height), radius, style = Stroke(1.dp.toPx()))
            drawLine(stroke, Offset(left + cell * .3f, size.height / 2), Offset(left + cell * .7f, size.height / 2), 2.dp.toPx())
        }
    }
}
