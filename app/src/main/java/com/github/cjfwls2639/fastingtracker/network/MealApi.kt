package com.github.cjfwls2639.fastingtracker.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.DELETE
import retrofit2.http.Path
import retrofit2.http.PUT

interface MealApi {
    @GET("/meals")
    suspend fun getMeals(): List<MealResponse>

    @POST("/meals")
    suspend fun createMeal(
        @Body request: MealRequest
    ): MealResponse

    @GET("/meals/{id}")
    suspend fun getMeal(@Path("id") id: Long): MealResponse

    @PUT("/meals/{id}")
    suspend fun updateMeal(
        @Path("id") id: Long,
        @Body request: MealRequest
    ): MealResponse

    @DELETE("/meals/{id}")
    suspend fun deleteMeal(@Path("id") id: Long): Response<Void>
}