package com.github.cjfwls2639.fastingtracker.network

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.Response
import retrofit2.http.DELETE
import retrofit2.http.Path

interface FastingSessionApi {
    @GET("/fasting-sessions/current")
    suspend fun getCurrentFasting(): FastingSessionResponse

    @GET("/fasting-sessions")
    suspend fun getFastingSessions(): List<FastingSessionResponse>

    @POST("/fasting-sessions")
    suspend fun startFasting(
        @Body request: FastingStartRequest
    ): FastingSessionResponse

    @PUT("fasting-sessions/current/end")
    suspend fun endFasting(
        @Body request: FastingEndRequest
    ): FastingSessionResponse

    @DELETE("/fasting-sessions/{id}")
    suspend fun deleteFastingSession(
        @Path("id") id: Long
    ): Response<Void>
}