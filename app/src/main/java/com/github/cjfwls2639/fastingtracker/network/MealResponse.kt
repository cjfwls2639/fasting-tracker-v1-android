package com.github.cjfwls2639.fastingtracker.network

data class MealResponse(
    val id: Long,
    val mealType: String,
    val endedAt: String,
    val menu: String?,
    val memo: String?
) {
}