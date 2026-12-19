package com.algorithmmirror.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.BinaryExample
import com.algorithmmirror.experiment.BinaryTrace
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.Replay
import com.algorithmmirror.experiment.binarySearchCode
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
internal fun BinaryLab(
    entry: String,
    example: BinaryExample,
    trace: BinaryTrace,
    replay: Replay,
    testRun: ExampleRun?,
    onBack: () -> Unit,
    onExample: (BinaryExample) -> Unit,
    onCondition: (LoopCondition) -> Unit,
    onReplay: (Replay) -> Unit,
    onTest: () -> Unit,
    onVerify: () -> Unit,
    backLabel: String,
) {
    var playing by remember { mutableStateOf(false) }
    val frame = trace.frames[replay.step]
    val lastStep = trace.frames.lastIndex
    LaunchedEffect(playing, trace, replay.step) {
        if (playing && replay.step < lastStep) {
            delay(700)
            onReplay(replay.jump(trace, replay.step + 1))
        } else {
            playing = false
        }
    }

    val experiment: @Composable () -> Unit = {
        WorkPanel {
            ExamplePicker(example) {
                playing = false
                onExample(it)
            }
            Spacer(Modifier.height(10.dp))
            SearchArray(trace, frame, replay.attempts.lastOrNull { it.step == frame.step }) { choice ->
                playing = false
                onReplay(replay.predict(trace, choice))
            }
        }
        WorkPanel {
            ReplayControls(
                step = replay.step,
                lastStep = lastStep,
                playing = playing,
                onPlay = { playing = !playing },
                onJump = {
                    playing = false
                    onReplay(replay.jump(trace, it))
                },
                onReset = {
                    playing = false
                    onReplay(replay.jump(trace, 0))
                },
            )
        }
        if (replay.attempts.isNotEmpty()) {
            WorkPanel {
                OperationHistory(replay.attempts) {
                    playing = false
                    onReplay(replay.undo())
                }
            }
        }
    }
    val codeAndTests: @Composable () -> Unit = {
        WorkPanel { CodePanel(binarySearchCode(trace.condition), frame.action.codeLine) }
        WorkPanel {
            BoundaryTests(trace.condition, testRun, onChange = {
                playing = false
                onCondition(it)
            }, onTest = onTest)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val useColumns = maxWidth >= 680.dp
        Column(Modifier.widthIn(max = 1160.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(backLabel) }
                Column {
                    Text(entry, color = Mint, style = MaterialTheme.typography.labelMedium)
                    Text("二分查找", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onVerify, modifier = Modifier.heightIn(min = 48.dp)) { Text("理解核对") }
            }

            if (useColumns) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabColumn(Modifier.weight(1f), experiment)
                    LabColumn(Modifier.weight(1f), codeAndTests)
                }
            } else {
                LabColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    experiment()
                    codeAndTests()
                }
            }
        }
    }
}

@Composable
private fun LabColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        content()
    }
}

@Composable
private fun ExamplePicker(example: BinaryExample, onChoose: (BinaryExample) -> Unit) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { menuOpen = true }, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("示例 · ${example.label}  ▾")
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            BinaryExample.entries.forEach { option ->
                DropdownMenuItem(text = { Text(option.label) }, onClick = {
                    menuOpen = false
                    onChoose(option)
                })
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun ReplayControls(
    step: Int,
    lastStep: Int,
    playing: Boolean,
    onPlay: () -> Unit,
    onJump: (Int) -> Unit,
    onReset: () -> Unit,
) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("轨迹回放", style = MaterialTheme.typography.titleMedium)
        Text("第 ${step + 1} / ${lastStep + 1} 步", color = SecondaryText)
    }
    Slider(
        value = step.toFloat(),
        onValueChange = { onJump(it.roundToInt()) },
        valueRange = 0f..lastStep.toFloat(),
        steps = lastStep - 1,
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = "跳转到轨迹步骤" },
    )
    FlowRow(
        Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
        maxItemsInEachRow = if (LocalDensity.current.fontScale > 1.1f) 2 else 4,
    ) {
        Button(
            onClick = onPlay,
            enabled = playing || step < lastStep,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp),
        ) { Text(if (playing) "暂停" else "播放") }
        ReplayButton("上一步", step > 0, Modifier.weight(1f)) { onJump(step - 1) }
        ReplayButton("下一步", step < lastStep, Modifier.weight(1f)) { onJump(step + 1) }
        ReplayButton("重置", playing || step != 0, Modifier.weight(1f), onReset)
    }
}

@Composable
private fun ReplayButton(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        enabled = enabled,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 2.dp),
    ) { Text(label) }
}
