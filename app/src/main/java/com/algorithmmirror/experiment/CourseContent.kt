package com.algorithmmirror.experiment

import android.content.res.AssetManager
import org.json.JSONObject

internal fun loadCourseLessons(assets: AssetManager): List<CourseLesson> {
    val pack = assets.open("course-lessons.json").bufferedReader().use { JSONObject(it.readText()) }
    require(pack.getInt("version") == 1)
    val entries = pack.getJSONArray("lessons")
    val lessons = (0 until entries.length()).map { entries.getJSONObject(it) }
        .filter { it.getString("reviewStatus") == "reviewed" }
        .map { item ->
            val check = item.getJSONObject("check")
            val options = check.getJSONArray("options")
            val prerequisites = item.getJSONArray("prerequisites")
            val prerequisiteIds = item.optJSONArray("prerequisiteIds")
            CourseLesson(
                id = item.getString("id"), version = item.getInt("version"), title = item.getString("title"),
                topic = CourseTopic.valueOf(item.getString("category")), objective = item.getString("objective"),
                prerequisites = List(prerequisites.length(), prerequisites::getString),
                prerequisiteIds = if (prerequisiteIds == null) emptyList()
                else List(prerequisiteIds.length(), prerequisiteIds::getString),
                estimatedMinutes = item.getInt("estimatedMinutes"), explanation = item.getString("explanation"),
                interaction = CourseInteraction.valueOf(item.getString("interactionType")),
                check = CourseCheck(check.getString("prompt"), List(options.length()) { index ->
                    val option = options.getJSONObject(index)
                    TrainingChoice(option.getString("id"), option.getString("label"))
                }, check.getString("basis")),
                source = item.getString("source"), license = item.getString("license"),
                reviewStatus = item.getString("reviewStatus"),
            ).also { lesson ->
                val choices = lesson.check.options.map { it.id }
                require(lesson.version > 0 && lesson.estimatedMinutes in 1..3)
                require(choices.size >= 2 && choices.distinct() == choices && lesson.answerId in choices)
            }
        }
    require(lessons.isNotEmpty() && lessons.distinctBy { it.id } == lessons)
    requireDependencies(lessons)
    return lessons
}
