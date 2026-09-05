package com.github.cjfwls2639.fastingtracker.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface MealApi {
    @GET("/meals")
    suspend fun getMeals(): List<MealResponse>

    @POST("/meals")
    suspend fun createMeal(
        @Body request: MealRequest
    ): MealResponse
}