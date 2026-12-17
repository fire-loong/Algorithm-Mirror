package com.algorithmmirror.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.LinkAction
import com.algorithmmirror.experiment.linkedReversalExample
import com.algorithmmirror.experiment.reversalCode
import com.algorithmmirror.experiment.reversalTrace

@Composable
internal fun LinkedLab(onBack: () -> Unit, backLabel: String) {
    val values = linkedReversalExample
    var preserveNext by rememberSaveable { mutableStateOf(true) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var feedback by rememberSaveable { mutableStateOf<String?>(null) }
    val frames = remember(preserveNext) { reversalTrace(values.size, preserveNext) }
    val frame = frames[step]
    val lost = frame.lost
    val canConnect = frame.action == LinkAction.SAVE_NEXT
    val connect: (Int?) -> Unit = { target ->
        if (frame.acceptsLink(target)) {
            step += 1
            feedback = "连线正确，已更新当前节点的 next。"
        } else if (canConnect) {
            feedback = "请把 current.next 连到 previous 指向的位置。"
        }
    }

    TraceLesson(
        "链表反转",
        onBack,
        backLabel,
        experiment = {
            WorkPanel {
                Text("后继指针", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(preserveNext, onClick = {
                        if (!preserveNext) {
                            step = 0
                            feedback = null
                            preserveNext = true
                        }
                    }, label = { Text("保存 next") })
                    FilterChip(!preserveNext, onClick = {
                        if (preserveNext) {
                            step = 0
                            feedback = null
                            preserveNext = false
                        }
                    }, label = { Text("漏保存 next") })
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    values.forEachIndexed { index, value ->
                        val color = when {
                            index in lost -> Coral
                            index == frame.current -> Amber
                            index == frame.previous -> Mint
                            else -> SecondaryText
                        }
                        Surface(
                            onClick = { connect(index) },
                            enabled = canConnect,
                            modifier = Modifier.widthIn(min = 64.dp).heightIn(min = 56.dp),
                            color = Ink,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, color),
                        ) {
                            Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("节点 ${index + 1}", color = color, style = MaterialTheme.typography.labelMedium)
                                Text(value.toString(), color = PrimaryText, style = MaterialTheme.typography.titleLarge)
                                Text("→ ${nodeName(frame.links[index])}", color = color, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("previous  ${nodeName(frame.previous)}", color = Mint)
                Text("current   ${nodeName(frame.current)}", color = Amber)
                Text("next      ${nodeName(frame.next)}", color = SecondaryText)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (!preserveNext && canConnect) "后继没有保存。选中 previous 指向的位置来修改连线。"
                    else frame.action.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (canConnect) {
                    OutlinedButton(onClick = { connect(null) }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("连到空指针")
                    }
                }
                if (lost.isNotEmpty()) {
                    Text("失去可达性 · ${lost.joinToString("、") { nodeName(it) }}", color = Coral)
                }
                feedback?.let { Text(it, color = if (canConnect) Amber else Mint) }
                if (frame.action == LinkAction.FINISH) {
                    Text("结果链表 · ${frame.resultOrder.joinToString(" → ") { values[it].toString() }}", color = Mint)
                }
            }
            key(preserveNext) {
                LessonPlayback(step, frames.lastIndex) {
                    feedback = null
                    step = it
                }
            }
        },
        code = { WorkPanel { CodePanel(reversalCode(preserveNext), frame.action.line) } },
    )
}

private fun nodeName(index: Int?): String = index?.let { "节点 ${it + 1}" } ?: "空"
