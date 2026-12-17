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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.algorithmmirror.experiment.BinaryExample
import com.algorithmmirror.experiment.BinaryProgress
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.LoopCondition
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

@Composable
private fun MirrorApp() {
    val application = LocalContext.current.applicationContext
    val learning = remember(application) { LearningStore(application) }
    var trainingAnswers by remember { mutableStateOf(learning.trainingAnswers()) }
    var interview by remember { mutableStateOf(learning.interview()) }
    var binary by remember { mutableStateOf(learning.binary()) }
    var trainingPage by rememberSaveable { mutableStateOf<TrainingPage?>(null) }
    var route by rememberSaveable { mutableStateOf<Entry?>(null) }
    var verifying by rememberSaveable { mutableStateOf(false) }
    var courseLab by rememberSaveable { mutableStateOf<CourseLab?>(null) }
    val trace = remember(binary.example, binary.condition) { binary.example.trace(binary.condition) }
    var testRun by remember {
        mutableStateOf(binary.testedCondition?.let { ExampleRun(it, evaluateExamples(it)) })
    }

    fun updateBinary(updated: BinaryProgress) {
        if (updated != binary) {
            binary = updated
            learning.saveBinary(updated)
        }
    }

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
                        route = Entry.TRAINING
                        testRun = ExampleRun(LoopCondition.STRICT, evaluateExamples(LoopCondition.STRICT))
                        updateBinary(BinaryProgress(
                            inTraining = true,
                            example = BinaryExample.SINGLE_HIT,
                            condition = LoopCondition.STRICT,
                            testedCondition = LoopCondition.STRICT,
                        ))
                    },
                    onClear = {
                        learning.clear()
                        trainingAnswers = emptyMap()
                        interview = InterviewDraft()
                        binary = BinaryProgress()
                        testRun = null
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
                    resumeLabel = "${binary.example.label} · 第 ${binary.replay.step + 1} 步",
                    onResume = { route = if (binary.inTraining) Entry.TRAINING else Entry.COURSE },
                    onCourse = {
                        route = Entry.COURSE
                        updateBinary(BinaryProgress())
                        testRun = null
                    },
                    onTraining = { trainingPage = TrainingPage.MENU },
                    onLinked = { courseLab = CourseLab.LINKED },
                    onGraph = { courseLab = CourseLab.GRAPH },
                )
            } else if (verifying) {
                VerificationScreen(
                    trace, binary.replay.attempts, testRun, binary.answers,
                    onAnswers = { updateBinary(binary.copy(answers = it)) }, onBack = { verifying = false },
                )
            } else {
                BinaryLab(
                    entry = entry.label,
                    example = binary.example,
                    trace = trace,
                    replay = binary.replay,
                    testRun = testRun,
                    onBack = { route = null },
                    onExample = { updateBinary(binary.copy(example = it, replay = Replay())) },
                    onCondition = { updateBinary(binary.copy(condition = it, replay = Replay())) },
                    onReplay = { updateBinary(binary.copy(replay = it)) },
                    onTest = {
                        testRun = ExampleRun(binary.condition, evaluateExamples(binary.condition))
                        updateBinary(binary.copy(testedCondition = binary.condition))
                    },
                    onVerify = { verifying = true },
                    backLabel = if (trainingPage != null) "‹ 训练" else "‹ 首页",
                )
            }
        }
    }
}
