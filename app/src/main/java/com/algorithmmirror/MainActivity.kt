package com.algorithmmirror

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.algorithmmirror.experiment.BinaryExample
import com.algorithmmirror.experiment.ExampleResult
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.Prediction
import com.algorithmmirror.experiment.PredictionAttempt
import com.algorithmmirror.experiment.Replay
import com.algorithmmirror.experiment.evaluateExamples
import com.algorithmmirror.ui.BinaryLab
import com.algorithmmirror.ui.GraphLab
import com.algorithmmirror.ui.HomeScreen
import com.algorithmmirror.ui.InterviewScreen
import com.algorithmmirror.ui.LinkedLab
import com.algorithmmirror.ui.MirrorTheme
import com.algorithmmirror.ui.TrainingMenu
import com.algorithmmirror.ui.TrainingPractice
import com.algorithmmirror.ui.VerificationScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.rgb(11, 17, 26)),
        )
        setContent { MirrorTheme { MirrorApp() } }
    }
}

private enum class Entry(val label: String) {
    COURSE("课程学习"),
    TRAINING("竞赛训练"),
}

private enum class CourseLab { LINKED, GRAPH }
private enum class TrainingPage { MENU, PRACTICE, INTERVIEW }

private val ReplaySaver = listSaver<Replay, Int>(
    save = { replay ->
        listOf(replay.step) + replay.attempts.flatMap {
            listOf(it.step, it.selection.ordinal, it.expected.ordinal)
        }
    },
    restore = { saved ->
        Replay(saved.first(), saved.drop(1).chunked(3).map { (step, selection, expected) ->
            PredictionAttempt(step, Prediction.entries[selection], Prediction.entries[expected])
        })
    },
)

private val ExampleRunSaver = listSaver<ExampleRun?, Int>(
    save = { run ->
        run?.let { listOf(it.condition.ordinal) + it.results.map(ExampleResult::actual) }.orEmpty()
    },
    restore = { saved ->
        saved.firstOrNull()?.let { condition ->
            ExampleRun(
                LoopCondition.entries[condition],
                BinaryExample.entries.zip(saved.drop(1), ::ExampleResult),
            )
        }
    },
)

private val VerificationAnswerSaver = listSaver<Map<String, String>, String>(
    save = { answers -> answers.flatMap { (task, option) -> listOf(task, option) } },
    restore = { saved -> saved.chunked(2).associate { (task, option) -> task to option } },
)

@Composable
private fun MirrorApp() {
    val application = LocalContext.current.applicationContext
    val learning = remember(application) { LearningStore(application) }
    var trainingAnswers by remember { mutableStateOf(learning.trainingAnswers()) }
    var interview by remember { mutableStateOf(learning.interview()) }
    var trainingPage by rememberSaveable { mutableStateOf<TrainingPage?>(null) }
    var route by rememberSaveable { mutableStateOf<Entry?>(null) }
    var lastEntry by rememberSaveable { mutableStateOf(Entry.COURSE) }
    var example by rememberSaveable { mutableStateOf(BinaryExample.TYPICAL) }
    var condition by rememberSaveable { mutableStateOf(LoopCondition.INCLUSIVE) }
    var replay by rememberSaveable(stateSaver = ReplaySaver) { mutableStateOf(Replay()) }
    var testRun by rememberSaveable(stateSaver = ExampleRunSaver) { mutableStateOf<ExampleRun?>(null) }
    var verifying by rememberSaveable { mutableStateOf(false) }
    var courseLab by rememberSaveable { mutableStateOf<CourseLab?>(null) }
    var answers by rememberSaveable(stateSaver = VerificationAnswerSaver) {
        mutableStateOf<Map<String, String>>(emptyMap())
    }
    val trace = remember(example, condition) { example.trace(condition) }

    BackHandler(route != null || courseLab != null || trainingPage != null) {
        when {
            courseLab != null -> courseLab = null
            verifying -> verifying = false
            route != null -> route = null
            trainingPage == TrainingPage.PRACTICE || trainingPage == TrainingPage.INTERVIEW -> {
                trainingPage = TrainingPage.MENU
            }
            else -> trainingPage = null
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            val entry = route
            if (courseLab == CourseLab.LINKED) {
                LinkedLab(onBack = { courseLab = null })
            } else if (courseLab == CourseLab.GRAPH) {
                GraphLab(onBack = { courseLab = null })
            } else if (entry == null && trainingPage == TrainingPage.MENU) {
                TrainingMenu(
                    answers = trainingAnswers,
                    interview = interview,
                    onBack = { trainingPage = null },
                    onPractice = { trainingPage = TrainingPage.PRACTICE },
                    onInterview = { trainingPage = TrainingPage.INTERVIEW },
                    onCodeTest = {
                        lastEntry = Entry.TRAINING
                        route = lastEntry
                        example = BinaryExample.SINGLE_HIT
                        condition = LoopCondition.STRICT
                        replay = Replay()
                        testRun = ExampleRun(condition, evaluateExamples(condition))
                        answers = emptyMap()
                    },
                    onClear = {
                        learning.clear()
                        trainingAnswers = emptyMap()
                        interview = InterviewDraft()
                        lastEntry = Entry.COURSE
                        example = BinaryExample.TYPICAL
                        condition = LoopCondition.INCLUSIVE
                        replay = Replay()
                        testRun = null
                        answers = emptyMap()
                    },
                )
            } else if (entry == null && trainingPage == TrainingPage.PRACTICE) {
                TrainingPractice(
                    answers = trainingAnswers,
                    onAnswer = { id, choice ->
                        trainingAnswers = trainingAnswers + (id to choice)
                        learning.saveTraining(trainingAnswers)
                    },
                    onBack = { trainingPage = TrainingPage.MENU },
                )
            } else if (entry == null && trainingPage == TrainingPage.INTERVIEW) {
                InterviewScreen(
                    draft = interview,
                    onDraft = {
                        interview = it
                        learning.saveInterview(it)
                    },
                    onBack = { trainingPage = TrainingPage.MENU },
                )
            } else if (entry == null) {
                HomeScreen(
                    resumeLabel = "${example.label} · 第 ${replay.step + 1} 步",
                    onResume = { route = lastEntry },
                    onCourse = {
                        lastEntry = Entry.COURSE
                        route = lastEntry
                        example = BinaryExample.TYPICAL
                        condition = LoopCondition.INCLUSIVE
                        replay = Replay()
                        testRun = null
                        answers = emptyMap()
                    },
                    onTraining = { trainingPage = TrainingPage.MENU },
                    onLinked = { courseLab = CourseLab.LINKED },
                    onGraph = { courseLab = CourseLab.GRAPH },
                )
            } else if (verifying) {
                VerificationScreen(
                    trace, replay.attempts, testRun, answers,
                    onAnswers = { answers = it }, onBack = { verifying = false },
                )
            } else {
                BinaryLab(
                    entry = entry.label,
                    example = example,
                    trace = trace,
                    replay = replay,
                    testRun = testRun,
                    onBack = { route = null },
                    onExample = {
                        example = it
                        replay = Replay()
                    },
                    onCondition = {
                        condition = it
                        replay = Replay()
                    },
                    onReplay = { replay = it },
                    onTest = { testRun = ExampleRun(condition, evaluateExamples(condition)) },
                    onVerify = { verifying = true },
                    backLabel = if (trainingPage != null) "‹ 训练" else "‹ 首页",
                )
            }
        }
    }
}
