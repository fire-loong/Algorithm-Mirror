package com.algorithmmirror.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.Action
import com.algorithmmirror.experiment.BinaryTrace
import com.algorithmmirror.experiment.Comparison
import com.algorithmmirror.experiment.Prediction
import com.algorithmmirror.experiment.PredictionAttempt
import com.algorithmmirror.experiment.TraceFrame

@Composable
internal fun SearchArray(
    trace: BinaryTrace,
    frame: TraceFrame,
    lastAttempt: PredictionAttempt?,
    onPrediction: (Prediction) -> Unit,
) {
    Text("候选区间", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text("目标 ${trace.target}", color = Mint, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(10.dp))
    if (trace.values.isEmpty()) {
        Text("数组为空", Modifier.padding(vertical = 9.dp), color = SecondaryText)
    } else {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            trace.values.forEachIndexed { index, value ->
                val active = index in frame.left..frame.right
                val middle = index == frame.mid
                val choice = if (frame.correctPrediction != null && active) {
                    when {
                        middle -> Prediction.MATCH
                        index < checkNotNull(frame.mid) -> Prediction.LEFT
                        else -> Prediction.RIGHT
                    }
                } else {
                    null
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(index.toString(), color = SecondaryText, style = MaterialTheme.typography.labelSmall)
                    ArrayCell(value, index, active, middle, choice, onPrediction)
                }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Variable("left", frame.left, Modifier.weight(1f))
        Variable("mid", frame.mid, Modifier.weight(1f))
        Variable("right", frame.right, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Text(explainFrame(trace, frame), style = MaterialTheme.typography.bodyMedium, color = PrimaryText)
    if (frame.correctPrediction != null) {
        Text(
            "点击数组或下方选项，预测下一步保留的区间。",
            color = SecondaryText,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Prediction.entries.forEach { choice ->
                OutlinedButton(
                    onClick = { onPrediction(choice) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 3.dp),
                ) { Text(choice.label, style = MaterialTheme.typography.labelMedium) }
            }
        }
        if (lastAttempt != null) {
            Text(
                predictionFeedback(lastAttempt),
                color = if (lastAttempt.correct) Mint else Coral,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun ArrayCell(
    value: Int,
    index: Int,
    active: Boolean,
    middle: Boolean,
    choice: Prediction?,
    onPrediction: (Prediction) -> Unit,
) {
    val fill = motionColor(
        when {
            middle -> Amber
            active -> MintPanel
            else -> Ink
        },
    )
    val foreground = motionColor(
        when {
            middle -> Ink
            active -> Mint
            else -> SecondaryText
        },
    )
    val border = BorderStroke(1.dp, if (middle) Amber else Divider)
    val shape = RoundedCornerShape(8.dp)
    val modifier = Modifier.widthIn(min = 48.dp).heightIn(min = 48.dp)
    val body: @Composable () -> Unit = {
        Box(Modifier.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
            Text(value.toString(), color = foreground, fontFamily = FontFamily.Monospace)
        }
    }
    if (choice == null) {
        Surface(modifier, shape = shape, color = fill, border = border, content = body)
    } else {
        Surface(
            onClick = { onPrediction(choice) },
            modifier = modifier.semantics { contentDescription = "下标 ${index}，值 ${value}，${choice.label}" },
            shape = shape,
            color = fill,
            border = border,
            content = body,
        )
    }
}

@Composable
private fun Variable(label: String, value: Int?, modifier: Modifier) {
    Surface(modifier, color = Ink, shape = RoundedCornerShape(8.dp)) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = SecondaryText, style = MaterialTheme.typography.labelSmall)
            Text(value?.toString() ?: "—", color = Mint, fontFamily = FontFamily.Monospace)
        }
    }
}

private fun explainFrame(trace: BinaryTrace, frame: TraceFrame): String = when (frame.action) {
    Action.INITIALIZE -> "初始化闭区间 [${frame.left}, ${frame.right}]。"
    Action.CHECK_INTERVAL -> {
        val check = "${frame.left} ${trace.condition.operator} ${frame.right}"
        if (trace.condition.keepsSearching(frame.left, frame.right)) {
            "$check 成立，进入循环。"
        } else {
            "$check 不成立，退出循环。"
        }
    }
    Action.CHOOSE_MID -> "取中点 mid = ${frame.mid}。"
    Action.COMPARE -> {
        val mid = checkNotNull(frame.mid)
        val operator = when (checkNotNull(frame.comparison)) {
            Comparison.SMALLER -> "<"
            Comparison.MATCH -> "="
            Comparison.LARGER -> ">"
        }
        "当前比较 a[$mid] = ${trace.values[mid]}，${trace.values[mid]} $operator ${trace.target}。"
    }
    Action.SEARCH_RIGHT -> "舍弃中点及左侧，下一步从 left = ${frame.left} 开始。"
    Action.SEARCH_LEFT -> "舍弃中点及右侧，下一步在 right = ${frame.right} 结束。"
    Action.FOUND -> "查找结束，命中下标 ${frame.result}。"
    Action.NOT_FOUND -> "查找结束，返回 ${frame.result}。"
}
