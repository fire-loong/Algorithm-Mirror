package com.algorithmmirror

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.RemoteViews
import com.algorithmmirror.experiment.LearningStore
import com.algorithmmirror.experiment.loadCourseLessons
import com.algorithmmirror.experiment.localReviewDay
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val STUDY_JOB = 6101
private const val REVIEW_NOTIFICATION = 6102
private const val REVIEW_CHANNEL = "review_reminders"

class StudyUpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        syncStudySurfaces(this, deliverReminder = true)
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}

class ReviewWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        syncStudySurfaces(context)
    }

    override fun onDisabled(context: Context) {
        syncStudySurfaces(context)
    }
}

internal fun reviewNotificationsAvailable(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return false
    val manager = context.getSystemService(NotificationManager::class.java) ?: return false
    if (!manager.areNotificationsEnabled()) return false
    return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
        manager.getNotificationChannel(REVIEW_CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

internal fun reviewNotificationSettings(context: Context): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
} else {
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
}

internal fun requestReviewWidget(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val manager = AppWidgetManager.getInstance(context)
    return manager.isRequestPinAppWidgetSupported &&
        manager.requestPinAppWidget(ComponentName(context, ReviewWidget::class.java), null, null)
}

internal fun syncStudySurfaces(context: Context, deliverReminder: Boolean = false) {
    val widgets = AppWidgetManager.getInstance(context)
    val widgetIds = widgets.getAppWidgetIds(ComponentName(context, ReviewWidget::class.java))
    val store = LearningStore(context)
    val settings = store.reminder()
    val canRemind = settings.enabled && reviewNotificationsAvailable(context)
    val notifications = context.getSystemService(NotificationManager::class.java)
    val jobs = context.getSystemService(JobScheduler::class.java)
    if (widgetIds.isEmpty() && !canRemind) {
        notifications?.cancel(REVIEW_NOTIFICATION)
        jobs?.cancel(STUDY_JOB)
        return
    }

    val lessons = loadCourseLessons(context.assets)
    val review = store.review(lessons)
    val now = Calendar.getInstance()
    val today = localReviewDay(now.timeInMillis, now.timeZone)
    val due = review?.due(lessons, today)?.size ?: 0
    if (widgetIds.isNotEmpty()) {
        val view = RemoteViews(context.packageName, R.layout.review_widget).apply {
            setTextViewText(R.id.review_widget_count, if (due > 0) context.getString(R.string.review_widget_due, due)
                else context.getString(R.string.review_widget_empty))
            setOnClickPendingIntent(R.id.review_widget_root, reviewEntry(context))
        }
        widgets.updateAppWidget(widgetIds, view)
    }
    if (!canRemind || settings.paused(today) || due == 0) {
        notifications?.cancel(REVIEW_NOTIFICATION)
    } else if (deliverReminder && notifications != null &&
        settings.shouldNotify(today, now.get(Calendar.HOUR_OF_DAY), due, store.lastReviewNotification()) &&
        postReviewNotification(context, notifications)
    ) {
        store.markReviewNotification(today)
    }

    // Widget placement and opt-in share one offline job. Record changes render the widget immediately.
    val hasPlans = review?.records?.isNotEmpty() == true
    if (!hasPlans) {
        jobs?.cancel(STUDY_JOB)
    } else if (jobs != null && jobs.getPendingJob(STUDY_JOB) == null) {
        jobs.schedule(JobInfo.Builder(STUDY_JOB, ComponentName(context, StudyUpdateJob::class.java))
            .setPeriodic(TimeUnit.HOURS.toMillis(1))
            .setPersisted(true)
            .build())
    }
}

private fun reviewEntry(context: Context): PendingIntent = PendingIntent.getActivity(
    context, REVIEW_NOTIFICATION,
    Intent(context, MainActivity::class.java).setAction(StudyShortcut.REVIEW.action)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    PendingIntent.FLAG_IMMUTABLE,
)

@Suppress("DEPRECATION")
@SuppressLint("MissingPermission") // Availability is checked immediately before posting.
private fun postReviewNotification(context: Context, manager: NotificationManager): Boolean {
    if (!reviewNotificationsAvailable(context)) return false
    val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(NotificationChannel(
            REVIEW_CHANNEL, context.getString(R.string.review_notification_channel), NotificationManager.IMPORTANCE_DEFAULT,
        ))
        Notification.Builder(context, REVIEW_CHANNEL)
    } else {
        Notification.Builder(context)
    }
    return try {
        manager.notify(REVIEW_NOTIFICATION, builder
            .setSmallIcon(R.drawable.ic_review_notification)
            .setContentTitle(context.getString(R.string.review_notification_title))
            .setContentText(context.getString(R.string.review_notification_open))
            .setContentIntent(reviewEntry(context))
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .build())
        true
    } catch (_: SecurityException) {
        false
    }
}
