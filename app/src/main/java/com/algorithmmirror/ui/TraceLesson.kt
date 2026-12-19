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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
internal fun TraceLesson(
    title: String,
    onBack: () -> Unit,
    backLabel: String,
    experiment: @Composable () -> Unit,
    code: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val useColumns = maxWidth >= 680.dp
        Column(Modifier.widthIn(max = 1160.dp).fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) { Text(backLabel) }
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            if (useColumns) {
                Row(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LessonColumn(Modifier.weight(1f), experiment)
                    LessonColumn(Modifier.weight(1f), code)
                }
            } else {
                LessonColumn(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                    experiment()
                    code()
                }
            }
        }
    }
}

@Composable
private fun LessonColumn(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
internal fun LessonPlayback(
    step: Int,
    lastStep: Int,
    choose: (@Composable (jump: (Int) -> Unit) -> Unit)? = null,
    pauseHere: Boolean = false,
    onStep: (Int) -> Unit,
) {
    var playing by remember { mutableStateOf(false) }
    val advance by rememberUpdatedState(onStep)
    LaunchedEffect(step) { if (pauseHere) playing = false }
    LaunchedEffect(playing, step, lastStep) {
        if (playing && step < lastStep) {
            delay(700)
            advance(step + 1)
        } else {
            playing = false
        }
    }
    WorkPanel {
        val jump: (Int) -> Unit = {
            playing = false
            onStep(it)
        }
        ReplayControls(
            step, lastStep, playing,
            onPlay = { playing = !playing },
            onJump = jump,
            onReset = { jump(0) },
        )
        choose?.invoke(jump)
    }
}
