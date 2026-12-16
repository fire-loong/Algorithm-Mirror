package com.algorithmmirror.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.BinaryExample
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.PredictionAttempt
import com.algorithmmirror.experiment.binarySearchCode
import com.algorithmmirror.experiment.evaluateExamples

@Composable
internal fun CodePanel(condition: LoopCondition, activeLine: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("C++ 示例代码", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text("第 $activeLine 行", color = Mint, style = MaterialTheme.typography.bodyMedium)
    }
    Spacer(Modifier.height(8.dp))
    Surface(Modifier.fillMaxWidth(), color = Ink, shape = RoundedCornerShape(10.dp)) {
        Column(Modifier.horizontalScroll(rememberScrollState()).width(IntrinsicSize.Max).padding(vertical = 6.dp)) {
            binarySearchCode(condition).forEachIndexed { index, line ->
                val isActive = index + 1 == activeLine
                Row(
                    Modifier.fillMaxWidth().background(if (isActive) MintPanel else Ink)
                        .semantics { selected = isActive }.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text((index + 1).toString().padStart(2), color = SecondaryText, fontFamily = FontFamily.Monospace)
                    Text(
                        line,
                        color = if (isActive) Mint else PrimaryText,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BoundaryTests(
    condition: LoopCondition,
    testRun: ExampleRun?,
    onChange: (LoopCondition) -> Unit,
    onTest: () -> Unit,
) {
    val baseline = remember { evaluateExamples(LoopCondition.STRICT) }
    val counterexample = baseline.first { it.example == BinaryExample.SINGLE_HIT }
    Text("闭区间边界测试", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(5.dp))
    Text(
        "示例 [5]，目标 5。严格小于时返回 ${counterexample.actual}，参考下标为 ${counterexample.expected}。",
        color = SecondaryText,
        style = MaterialTheme.typography.bodyMedium,
    )
    Spacer(Modifier.height(8.dp))
    Text("循环条件", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LoopCondition.entries.forEach { choice ->
            FilterChip(
                selected = condition == choice,
                onClick = { if (condition != choice) onChange(choice) },
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text("left ${choice.operator} right", fontFamily = FontFamily.Monospace) },
            )
        }
    }
    Button(onClick = onTest, modifier = Modifier.heightIn(min = 48.dp)) { Text("运行边界测试") }
    if (testRun != null) {
        val results = testRun.results
        val previousPasses = baseline.count { it.passed }
        val passes = results.count { it.passed }
        Spacer(Modifier.height(8.dp))
        Text(
            "上次运行 · left ${testRun.condition.operator} right",
            style = MaterialTheme.typography.labelLarge,
            color = SecondaryText,
        )
        Text(
            "通过 ${passes}/${results.size} 项 · 错误条件基线 ${previousPasses}/${baseline.size} 项",
            color = if (passes == results.size) Mint else Coral,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (condition != testRun.condition) {
            Text("条件已修改，请重新运行测试。", color = Amber, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(5.dp))
        results.forEach { result ->
            val reference = "参考 ${result.expected} / 实际 ${result.actual}"
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                Text(
                    "${result.example.label} · ${if (result.passed) "通过" else "失败"}",
                    color = if (result.passed) Mint else Coral,
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(reference, style = MaterialTheme.typography.bodySmall, color = SecondaryText)
            }
        }
    }
}

internal fun predictionFeedback(attempt: PredictionAttempt): String = if (attempt.correct) {
    "选择正确 · ${attempt.selection.label}"
} else {
    "选择 ${attempt.selection.label} · 当前比较应${attempt.expected.label}"
}

@Composable
internal fun OperationHistory(attempts: List<PredictionAttempt>, onUndo: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Text("区间预测记录 · ${attempts.size} 次", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { expanded = !expanded }) {
            Text(if (expanded) "收起记录" else "查看记录")
        }
        OutlinedButton(onClick = onUndo) { Text("撤销最近操作") }
    }
    if (expanded) {
        attempts.asReversed().forEach { attempt ->
            Text(
                "第 ${attempt.step + 1} 步 · ${predictionFeedback(attempt)}",
                modifier = Modifier.padding(vertical = 4.dp),
                color = if (attempt.correct) Mint else Coral,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
