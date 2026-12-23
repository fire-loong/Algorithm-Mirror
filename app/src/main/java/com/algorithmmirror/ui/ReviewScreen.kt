package com.algorithmmirror.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.algorithmmirror.experiment.CourseLesson
import com.algorithmmirror.experiment.ReviewProgress
import com.algorithmmirror.experiment.ReviewRating
import com.algorithmmirror.experiment.ReviewReminder
import com.algorithmmirror.requestReviewWidget
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

internal fun reviewDate(day: Int): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(TimeUnit.DAYS.toMillis(day.toLong())))

internal fun relativeDay(day: Int, today: Int): String {
    val delta = day - today
    return when {
        delta <= 0 -> "今天"
        delta == 1 -> "明天"
        delta < 7 -> "$delta 天后"
        else -> "${delta / 7} 周后"
    }
}

@Composable
internal fun ReviewScreen(
    lessons: List<CourseLesson>,
    progress: ReviewProgress,
    today: Int,
    result: String?,
    reminder: ReviewReminder,
    notificationsAvailable: Boolean,
    permissionDenied: Boolean,
    onEnableReminder: () -> Unit,
    onDisableReminder: () -> Unit,
    onPauseReminder: () -> Unit,
    onResumeReminder: () -> Unit,
    onNotificationSettings: () -> Unit,
    onLesson: (CourseLesson) -> Unit,
    onSuggestions: (Boolean) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var confirming by rememberSaveable { mutableStateOf(false) }
    var showWidgetInstructions by rememberSaveable { mutableStateOf(false) }
    val due = progress.due(lessons, today)
    val upcoming = lessons.mapNotNull { lesson ->
        val record = progress.records[lesson.id]?.takeIf { it.version == lesson.version && it.dueDay > today }
        record?.let { lesson to it }
    }.sortedBy { it.second.dueDay }

    LearningPage("今日复习", "‹ 首页", onBack) {
        WorkPanel {
            Text("到期复习 · ${due.size} 项", style = MaterialTheme.typography.titleMedium)
            result?.let {
                Text(it, Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, color = Mint)
            }
            if (due.isEmpty()) {
                Text("今天没有到期复习。", Modifier.padding(top = 8.dp))
                if (upcoming.isEmpty()) Text("在微课里提交检查题即可加入复习计划。", color = SecondaryText)
            }
            due.forEach { lesson ->
                Button(onClick = { onLesson(lesson) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(lesson.title)
                }
            }
        }
        if (upcoming.isNotEmpty()) {
            WorkPanel {
                Text("后续复习", style = MaterialTheme.typography.titleMedium)
                upcoming.forEach { (lesson, record) ->
                    Text(lesson.title, Modifier.padding(top = 8.dp))
                    val label = record.rating?.let { " · ${it.label}" }.orEmpty()
                    Text("${reviewDate(record.dueDay)} · ${relativeDay(record.dueDay, today)}$label", color = SecondaryText)
                }
            }
        }
        WorkPanel {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("每日建议", style = MaterialTheme.typography.titleMedium)
                Switch(
                    checked = progress.suggestionsEnabled, onCheckedChange = onSuggestions,
                    modifier = Modifier.semantics { contentDescription = "首页每日建议" },
                )
            }
            Text("按自评、到期日和错因推荐一课。关闭后隐藏首页推荐与到期数量，学习记录和复习仍可使用。", color = SecondaryText)
            TextButton(
                onClick = { confirming = true }, enabled = progress.records.isNotEmpty(),
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("清除复习记录") }
        }
        WorkPanel {
            Text("复习提醒", style = MaterialTheme.typography.titleMedium)
            Text("到期后每天最多一次。每天 9 点后检查，省电等设置可能延后提醒。", color = SecondaryText)
            val blocked = !notificationsAvailable && (reminder.enabled || permissionDenied)
            val status = when {
                blocked -> "系统通知不可用，仍可查看今日复习。"
                reminder.paused(today) -> "已暂停到明天。"
                reminder.enabled -> "已开启。"
                else -> "已关闭。"
            }
            Text(status, Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite })
            if (reminder.enabled) {
                if (reminder.paused(today)) {
                    ReminderButton("恢复提醒", onResumeReminder)
                } else if (!blocked) {
                    ReminderButton("暂停到明天", onPauseReminder)
                }
                ReminderButton("关闭复习提醒", onDisableReminder)
            } else {
                ReminderButton("开启复习提醒", onEnableReminder)
            }
            if (blocked) ReminderButton("打开系统通知设置", onNotificationSettings)
        }
        WorkPanel {
            ReminderButton("添加待学小组件") { showWidgetInstructions = !requestReviewWidget(context) }
            if (showWidgetInstructions) Text("在桌面的组件列表中选择「算法镜 · 待学」。", color = SecondaryText)
        }
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false }, title = { Text("清除本机复习记录？") },
            text = { Text("将删除各课的复习日期和自评。再次提交微课检查题即可加入复习计划。") },
            confirmButton = {
                TextButton(onClick = {
                    onClear()
                    confirming = false
                }) { Text("清除") }
            },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("取消") } },
        )
    }
}

@Composable
private fun ReminderButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(label) }
}

@Composable
internal fun ReviewQuiz(lesson: CourseLesson, onRate: (String, ReviewRating) -> Unit, onBack: () -> Unit) {
    var answer by rememberSaveable(lesson.id) { mutableStateOf<String?>(null) }
    LearningPage("复习检查", "‹ 今日复习", onBack) {
        WorkPanel {
            Text(lesson.title, style = MaterialTheme.typography.titleLarge)
            Text(lesson.check.prompt, Modifier.padding(vertical = 8.dp))
            lesson.check.options.forEach { option ->
                OutlinedButton(
                    onClick = { answer = option.id }, enabled = answer == null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (answer == option.id) "已选 · ${option.label}" else option.label) }
            }
            answer?.let { choice ->
                val correct = choice == lesson.answerId
                Column(Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(if (correct) "作答正确" else "作答有误", color = if (correct) Mint else Amber)
                    Text(lesson.check.basis, Modifier.padding(top = 4.dp))
                }
            }
        }
        answer?.let { choice ->
            WorkPanel {
                Text("你对这道题有多熟悉？", style = MaterialTheme.typography.titleMedium)
                Text(if (choice == lesson.answerId) "选择熟悉程度后安排下次复习。" else "本次答错，安排明天再复习。", color = SecondaryText)
                ReviewRating.entries.forEach { rating ->
                    val timing = if (choice == lesson.answerId) " · ${rating.days} 天后" else ""
                    Button(
                        onClick = { onRate(choice, rating) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) { Text("${rating.label}$timing") }
                }
            }
        }
    }
}
