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
import com.algorithmmirror.experiment.CourseExperiment
import com.algorithmmirror.experiment.CourseLesson
import com.algorithmmirror.experiment.CourseProgress
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.GraphMethod
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.Replay
import com.algorithmmirror.experiment.evaluateExamples
import com.algorithmmirror.experiment.loadCourseLessons
import com.algorithmmirror.ui.BinaryLab
import com.algorithmmirror.ui.CourseCatalog
import com.algorithmmirror.ui.CourseLessonScreen
import com.algorithmmirror.ui.GraphLab
import com.algorithmmirror.ui.HomeScreen
import com.algorithmmirror.ui.InterviewScreen
import com.algorithmmirror.ui.LinkedLab
import com.algorithmmirror.ui.MirrorTheme
import com.algorithmmirror.ui.TrainingMenu
import com.algorithmmirror.ui.TrainingPractice
import com.algorithmmirror.ui.VerificationScreen
import java.util.TimeZone
import java.util.concurrent.TimeUnit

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

private enum class TrainingPage { MENU, PRACTICE, INTERVIEW }

@Composable
private fun MirrorApp() {
    val application = LocalContext.current.applicationContext
    val learning = remember(application) { LearningStore(application) }
    val lessons = remember(application) { loadCourseLessons(application.assets) }
    var courseProgress by remember(learning) { mutableStateOf(learning.course(lessons)) }
    var trainingAnswers by remember { mutableStateOf(learning.trainingAnswers()) }
    var interview by remember { mutableStateOf(learning.interview()) }
    var binary by remember { mutableStateOf(learning.binary()) }
    var trainingPage by rememberSaveable { mutableStateOf<TrainingPage?>(null) }
    var route by rememberSaveable { mutableStateOf<Entry?>(null) }
    var verifying by rememberSaveable { mutableStateOf(false) }
    var courseLab by rememberSaveable { mutableStateOf<CourseExperiment?>(null) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var lessonId by rememberSaveable { mutableStateOf<String?>(null) }
    val activeLesson = lessons.firstOrNull { it.id == lessonId }
    val labBackLabel = when {
        activeLesson != null -> "‹ 微课"
        catalogOpen -> "‹ 课程目录"
        trainingPage != null -> "‹ 训练"
        else -> "‹ 首页"
    }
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

    fun updateCourse(updated: CourseProgress) {
        if (updated != courseProgress) {
            courseProgress = updated
            learning.saveCourse(updated)
        }
    }

    fun openLesson(lesson: CourseLesson) {
        updateCourse(courseProgress.update(lesson))
        lessonId = lesson.id
    }

    fun resumeBinary() {
        route = if (binary.inTraining) Entry.TRAINING else Entry.COURSE
    }

    fun openExperiment(experiment: CourseExperiment) {
        if (experiment == CourseExperiment.BINARY) resumeBinary() else courseLab = experiment
    }

    BackHandler(route != null || courseLab != null || trainingPage != null || activeLesson != null || catalogOpen) {
        when {
            courseLab != null -> courseLab = null
            verifying -> verifying = false
            route != null -> route = null
            activeLesson != null -> lessonId = null
            catalogOpen -> catalogOpen = false
            trainingPage == TrainingPage.PRACTICE || trainingPage == TrainingPage.INTERVIEW -> {
                trainingPage = TrainingPage.MENU
            }
            else -> trainingPage = null
        }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            val entry = route
            if (courseLab == CourseExperiment.LINKED) {
                LinkedLab(onBack = { courseLab = null }, backLabel = labBackLabel)
            } else if (courseLab != null) {
                GraphLab(
                    onBack = { courseLab = null }, backLabel = labBackLabel,
                    initialMethod = if (courseLab == CourseExperiment.DIJKSTRA) GraphMethod.DIJKSTRA else GraphMethod.BFS,
                )
            } else if (entry == null && activeLesson != null) {
                CourseLessonScreen(
                    lesson = activeLesson,
                    attempt = courseProgress.attempt(activeLesson),
                    onAttempt = { updateCourse(courseProgress.update(activeLesson, it)) },
                    onExperiment = ::openExperiment,
                    onBack = { lessonId = null },
                    backLabel = if (catalogOpen) "‹ 课程目录" else "‹ 首页",
                )
            } else if (entry == null && catalogOpen) {
                CourseCatalog(
                    lessons = lessons, progress = courseProgress, onLesson = ::openLesson,
                    onExperiment = ::openExperiment,
                    onClear = {
                        learning.clearCourse()
                        courseProgress = CourseProgress()
                    },
                    onBack = { catalogOpen = false },
                )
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
                        courseProgress = CourseProgress()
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
                val resume = courseProgress.continueWith(lessons)
                val now = System.currentTimeMillis()
                val localDay = TimeUnit.MILLISECONDS.toDays(now + TimeZone.getDefault().getOffset(now)).toInt()
                val today = courseProgress.today(lessons, localDay)
                HomeScreen(
                    resumeLesson = resume.title,
                    todayLesson = today.title,
                    todayIsReview = courseProgress.attempt(today).completed(today),
                    binaryResumeLabel = "${binary.example.label} · 第 ${binary.replay.step + 1} 步",
                    onResume = { openLesson(resume) },
                    onToday = { openLesson(today) },
                    onCatalog = { catalogOpen = true },
                    onResumeBinary = ::resumeBinary,
                    onCourse = {
                        route = Entry.COURSE
                        updateBinary(BinaryProgress())
                        testRun = null
                    },
                    onTraining = { trainingPage = TrainingPage.MENU },
                    onLinked = { openExperiment(CourseExperiment.LINKED) },
                    onGraph = { openExperiment(CourseExperiment.BFS) },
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
                    backLabel = labBackLabel,
                )
            }
        }
    }
}
