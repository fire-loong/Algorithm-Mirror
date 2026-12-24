package com.algorithmmirror

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.algorithmmirror.experiment.recommend
import com.algorithmmirror.experiment.skillState
import com.algorithmmirror.experiment.ExampleRun
import com.algorithmmirror.experiment.GraphMethod
import com.algorithmmirror.experiment.InterviewDraft
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.LoopCondition
import com.algorithmmirror.experiment.PathKind
import com.algorithmmirror.experiment.PathEntry
import com.algorithmmirror.experiment.PathTask
import com.algorithmmirror.experiment.Replay
import com.algorithmmirror.experiment.ReviewProgress
import com.algorithmmirror.experiment.ReviewReminder
import com.algorithmmirror.experiment.TodayPath
import com.algorithmmirror.experiment.buildTodayPath
import com.algorithmmirror.experiment.evaluateExamples
import com.algorithmmirror.experiment.loadCourseLessons
import com.algorithmmirror.experiment.localReviewDay
import com.algorithmmirror.experiment.pathEntry
import com.algorithmmirror.experiment.restoreTodayPath
import com.algorithmmirror.ui.BinaryLab
import com.algorithmmirror.ui.CourseCatalog
import com.algorithmmirror.ui.CourseLessonScreen
import com.algorithmmirror.ui.GraphLab
import com.algorithmmirror.ui.HomeScreen
import com.algorithmmirror.ui.InterviewScreen
import com.algorithmmirror.ui.LinkedLab
import com.algorithmmirror.ui.MirrorTheme
import com.algorithmmirror.ui.ReviewQuiz
import com.algorithmmirror.ui.ReviewScreen
import com.algorithmmirror.ui.TrainingMenu
import com.algorithmmirror.ui.TrainingPractice
import com.algorithmmirror.ui.VerificationScreen
import com.algorithmmirror.ui.reviewDate

class MainActivity : ComponentActivity() {
    private var shortcut by mutableStateOf<StudyShortcut?>(null)
    private var reviewDay by mutableIntStateOf(localReviewDay())
    private var notificationsAvailable by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) shortcut = StudyShortcut.fromAction(intent.action)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.rgb(11, 17, 26)),
        )
        setContent {
            MirrorTheme {
                MirrorApp(shortcut, reviewDay, notificationsAvailable, onShortcutHandled = { shortcut = null },
                    refreshNotificationAccess = { notificationsAvailable = reviewNotificationsAvailable(this) })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        StudyShortcut.fromAction(intent.action)?.let { shortcut = it }
    }

    override fun onPostResume() {
        super.onPostResume()
        reviewDay = localReviewDay()
        notificationsAvailable = reviewNotificationsAvailable(this)
        syncStudySurfaces(this)
        publishStudyShortcuts(this)
    }
}

private enum class Entry(val label: String) {
    COURSE("课程学习"),
    TRAINING("竞赛训练"),
}

private enum class TrainingPage { MENU, PRACTICE, INTERVIEW }

@Composable
private fun MirrorApp(
    shortcut: StudyShortcut?,
    dayAtResume: Int,
    notificationsAvailable: Boolean,
    onShortcutHandled: () -> Unit,
    refreshNotificationAccess: () -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext
    val learning = remember(application) { LearningStore(application) }
    val lessons = remember(application) { loadCourseLessons(application.assets) }
    var courseProgress by remember(learning) { mutableStateOf(learning.course(lessons)) }
    val savedReview = remember(learning) { learning.review(lessons) }
    var day by remember(dayAtResume) { mutableIntStateOf(dayAtResume) }
    var review by remember(learning) { mutableStateOf(savedReview ?: ReviewProgress.fromCourses(lessons, courseProgress, day)) }
    var reminder by remember(learning) { mutableStateOf(learning.reminder()) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    var trainingAnswers by remember { mutableStateOf(learning.trainingAnswers()) }
    var interview by remember { mutableStateOf(learning.interview()) }
    var binary by remember { mutableStateOf(learning.binary()) }
    var trainingPage by rememberSaveable { mutableStateOf<TrainingPage?>(null) }
    var route by rememberSaveable { mutableStateOf<Entry?>(null) }
    var verifying by rememberSaveable { mutableStateOf(false) }
    var courseLab by rememberSaveable { mutableStateOf<CourseExperiment?>(null) }
    var catalogOpen by rememberSaveable { mutableStateOf(false) }
    var lessonId by rememberSaveable { mutableStateOf<String?>(null) }
    var practiceFocus by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewOpen by rememberSaveable { mutableStateOf(false) }
    var reviewLessonId by rememberSaveable { mutableStateOf<String?>(null) }
    var reviewResult by rememberSaveable { mutableStateOf<String?>(null) }
    var pathState by remember(learning) { mutableStateOf(learning.pathState()) }
    val activeLesson = lessons.firstOrNull { it.id == lessonId }
    val reviewLesson = lessons.firstOrNull { it.id == reviewLessonId }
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

    val problemLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val kind = result.data?.getStringExtra(ProblemDraftActivity.LESSON)
        lessons.firstOrNull { it.interaction.name == kind }?.let { openLesson(it) }
    }

    fun resumeBinary() {
        route = if (binary.inTraining) Entry.TRAINING else Entry.COURSE
    }

    fun openExperiment(experiment: CourseExperiment) {
        if (experiment == CourseExperiment.BINARY) resumeBinary() else courseLab = experiment
    }

    fun updateReview(next: ReviewProgress) {
        review = next
        learning.saveReview(next)
        syncStudySurfaces(application)
    }

    fun updateReminder(next: ReviewReminder) {
        reminder = next
        learning.saveReminder(next)
        syncStudySurfaces(application, deliverReminder = next.enabled)
    }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        refreshNotificationAccess()
        permissionDenied = !granted
        if (granted) updateReminder(ReviewReminder(enabled = true))
    }

    fun enableReminder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else if (reviewNotificationsAvailable(context)) {
            permissionDenied = false
            updateReminder(ReviewReminder(enabled = true))
        } else {
            context.startActivity(reviewNotificationSettings(context))
        }
    }

    fun openReview() {
        day = localReviewDay()
        reviewResult = null
        reviewOpen = true
    }

    val todayPath = buildTodayPath(lessons, courseProgress, review, day)?.let { restoreTodayPath(it, pathState) }
    val pathDue = if (review.suggestionsEnabled) review.due(lessons, day) else emptyList()
    val pathDone: Set<String> = todayPath?.tasks?.filter { task ->
        if (task.kind == PathKind.REVIEW) task.lesson !in pathDue
        else courseProgress.attempt(task.lesson).completed(task.lesson)
    }?.map { it.id }?.toSet().orEmpty()

    fun updatePath(updated: TodayPath) {
        val state = updated.state()
        pathState = state
        learning.savePath(state)
    }

    fun openPathTask(task: PathTask) {
        when (pathEntry(task, task.lesson in pathDue)) {
            PathEntry.REVIEW -> {
                openReview()
                reviewLessonId = task.lesson.id
            }
            PathEntry.PRACTICE -> {
                openLesson(task.lesson)
                practiceFocus = task.lesson.id
            }
            PathEntry.LESSON -> openLesson(task.lesson)
        }
    }

    LaunchedEffect(learning) {
        if (savedReview == null) updateReview(review)
    }

    LaunchedEffect(shortcut) {
        if (shortcut != null) {
            route = null
            verifying = false
            courseLab = null
            catalogOpen = false
            trainingPage = null
            lessonId = null
            reviewOpen = false
            reviewLessonId = null
            when (shortcut) {
                StudyShortcut.CONTINUE -> openLesson(courseProgress.continueWith(lessons))
                StudyShortcut.REVIEW -> openReview()
            }
            onShortcutHandled()
        }
    }

    BackHandler(route != null || courseLab != null || trainingPage != null || activeLesson != null || catalogOpen || reviewOpen) {
        when {
            courseLab != null -> courseLab = null
            verifying -> verifying = false
            route != null -> route = null
            activeLesson != null -> lessonId = null
            catalogOpen -> catalogOpen = false
            reviewLesson != null -> reviewLessonId = null
            reviewOpen -> reviewOpen = false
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
                    skill = skillState(activeLesson, courseProgress, review, day),
                    onRelated = { kind -> openLesson(lessons.first { it.interaction == kind }) },
                    onAttempt = { updateCourse(courseProgress.update(activeLesson, it)) },
                    onAnswer = { choice ->
                        val answered = courseProgress.attempt(activeLesson).answer(activeLesson, choice)
                        day = localReviewDay()
                        courseProgress = courseProgress.update(activeLesson, answered)
                        review = review.queueAnswer(activeLesson, choice, day)
                        learning.saveCourseAnswer(courseProgress, review)
                        syncStudySurfaces(application)
                    },
                    onExperiment = ::openExperiment,
                    onBack = { lessonId = null },
                    backLabel = if (catalogOpen) "‹ 课程目录" else "‹ 首页",
                    focusPractice = practiceFocus == activeLesson.id,
                    onFocusHandled = { practiceFocus = null },
                )
            } else if (entry == null && catalogOpen) {
                CourseCatalog(
                    lessons = lessons, progress = courseProgress, onLesson = ::openLesson,
                    onExperiment = ::openExperiment,
                    onClear = {
                        learning.clearCourse()
                        courseProgress = CourseProgress()
                        pathState = null
                        learning.clearPath()
                    },
                    onBack = { catalogOpen = false },
                )
            } else if (reviewOpen && reviewLesson != null) {
                ReviewQuiz(
                    lesson = reviewLesson,
                    onRate = { choice, rating ->
                        day = localReviewDay()
                        val updated = review.rate(reviewLesson, choice, rating, day)
                        updateReview(updated)
                        reviewResult = "已记录，下次复习 ${reviewDate(updated.records.getValue(reviewLesson.id).dueDay)}。"
                        reviewLessonId = null
                    },
                    onBack = { reviewLessonId = null },
                )
            } else if (reviewOpen) {
                ReviewScreen(
                    lessons = lessons, progress = review, today = day, result = reviewResult,
                    reminder = reminder, notificationsAvailable = notificationsAvailable,
                    permissionDenied = permissionDenied, onEnableReminder = ::enableReminder,
                    onDisableReminder = { updateReminder(ReviewReminder()) },
                    onPauseReminder = {
                        day = localReviewDay()
                        updateReminder(reminder.copy(pausedUntilDay = day + 1))
                    },
                    onResumeReminder = { updateReminder(reminder.copy(pausedUntilDay = null)) },
                    onNotificationSettings = { context.startActivity(reviewNotificationSettings(context)) },
                    onLesson = {
                        day = localReviewDay()
                        reviewResult = null
                        if (it in review.due(lessons, day)) reviewLessonId = it.id
                    },
                    onSuggestions = { updateReview(review.copy(suggestionsEnabled = it)) },
                    onClear = {
                        updateReview(review.copy(records = emptyMap()))
                        reviewResult = null
                    },
                    onBack = { reviewOpen = false },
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
                        review = ReviewProgress()
                        pathState = null
                        learning.clearPath()
                        reminder = ReviewReminder()
                        permissionDenied = false
                        reviewResult = null
                        syncStudySurfaces(application)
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
                val dueCount = if (review.suggestionsEnabled) review.due(lessons, day).size else null
                val reviewSummary = if (dueCount != null) "到期复习 · $dueCount 项"
                    else "打开本机复习队列"
                HomeScreen(
                    resumeLesson = resume.title,
                    path = todayPath,
                    pathDone = pathDone,
                    reviewSummary = reviewSummary,
                    reviewCount = dueCount,
                    onDisableSuggestions = { updateReview(review.copy(suggestionsEnabled = false)) },
                    onPathTask = ::openPathTask,
                    onPathContinue = { todayPath?.next(pathDone)?.let(::openPathTask) },
                    onPathSkip = { todayPath?.let { updatePath(it.skip(pathDone)) } },
                    onPathPause = { todayPath?.let { updatePath(it.togglePause()) } },
                    binaryResumeLabel = "${binary.example.label} · 第 ${binary.replay.step + 1} 步",
                    onResume = { openLesson(resume) },
                    onReview = ::openReview,
                    onProblem = { problemLauncher.launch(Intent(context, ProblemDraftActivity::class.java)) },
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
