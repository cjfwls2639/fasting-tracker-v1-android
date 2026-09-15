package com.github.cjfwls2639.fastingtracker.util

import java.time.LocalDateTime

fun mealTypeToKorean(mealType: String): String {
    return when (mealType) {
        "BREAKFAST" -> "아침"
        "LUNCH" -> "점심"
        "DINNER" -> "저녁"
        "SNACK" -> "간식"
        "OTHER" -> "기타"
        else -> mealType
    }
}

fun formatMealDateTime(dateTime: String): String {
    return try {
        val parsed = LocalDateTime.parse(dateTime)

        String.format(
            "%04d.%02d.%02d %02d:%02d",
            parsed.year,
            parsed.monthValue,
            parsed.dayOfMonth,
            parsed.hour,
            parsed.minute
        )
    } catch (e: Exception) {
        dateTime
    }
}

fun formatElapsedTime(totalSeconds: Long): String {
    val hours = totalSeconds / 3600

    val minutes = (totalSeconds % 3600) / 60

    val seconds = totalSeconds % 60

    return String.format(
        "%02d:%02d:%02d",
        hours,
        minutes,
        seconds
    )
}

fun formatDurationMinutes(minutes: Long): String {
    val hours = minutes / 60
    val remainingMinutes = minutes % 60

    return if (hours > 0) {
        "${hours}시간 ${remainingMinutes}분"
    } else {
        "${remainingMinutes}분"
    }
}
