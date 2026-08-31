package com.github.cjfwls2639.fastingtracker.network

import retrofit2.http.GET

interface MealApi {

    @GET("/meals")
    suspend fun getMeals(): List<MealResponse>
}