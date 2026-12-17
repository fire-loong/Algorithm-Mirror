package com.algorithmmirror

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.UserManager

internal enum class StudyShortcut(val id: String, val action: String, val label: Int) {
    CONTINUE("continue_learning", "com.algorithmmirror.action.CONTINUE_LEARNING", R.string.shortcut_continue),
    REVIEW("today_review", "com.algorithmmirror.action.TODAY_REVIEW", R.string.shortcut_review);

    companion object {
        fun fromAction(action: String?): StudyShortcut? = entries.firstOrNull { it.action == action }
    }
}

internal fun publishStudyShortcuts(activity: Activity) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N_MR1) return
    if (activity.getSystemService(UserManager::class.java)?.isUserUnlocked != true) return
    val manager = activity.getSystemService(ShortcutManager::class.java) ?: return
    if (manager.maxShortcutCountPerActivity < StudyShortcut.entries.size) return

    val published = manager.dynamicShortcuts.map { it.id }.toSet()
    val shortcuts = StudyShortcut.entries.filterNot { it.id in published }.map { shortcut ->
        ShortcutInfo.Builder(activity, shortcut.id)
            .setActivity(ComponentName(activity, MainActivity::class.java))
            .setShortLabel(activity.getString(shortcut.label))
            .setIcon(Icon.createWithResource(activity, R.drawable.ic_mirror))
            .setRank(shortcut.ordinal)
            .setIntent(Intent(activity, MainActivity::class.java).setAction(shortcut.action)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            .build()
    }
    if (shortcuts.isNotEmpty()) manager.addDynamicShortcuts(shortcuts)
}
