package com.github.cjfwls2639.fastingtracker.network

data class FastingSessionResponse (
    val id: Long,
    val startTime: String,
    val endTime: String?,
    val durationMinutes: Long?
)