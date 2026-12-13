package com.github.cjfwls2639.fastingtracker.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.Call

interface AuthApi {

    @POST("/login")
    suspend fun login(
        @Body request: LoginRequest
    ): LoginResponse

    @POST("/login/google")
    suspend fun loginWithGoogle(
        @Body request: GoogleLoginRequest
    ): LoginResponse

    @POST("/users")
    suspend fun signup(
        @Body request: SignupRequest
    ): Response<Void>

    @POST("/auth/refresh")
    fun refresh(@Body request: RefreshTokenRequest): Call<LoginResponse>

    @POST("/auth/logout")
    suspend fun logout(@Body request: RefreshTokenRequest): Response<Void>
}

data class GoogleLoginRequest(
    val idToken: String
)

data class SignupRequest(
    val email: String,
    val password: String,
    val nickname: String
)

data class RefreshTokenRequest(
    val refreshToken: String
)