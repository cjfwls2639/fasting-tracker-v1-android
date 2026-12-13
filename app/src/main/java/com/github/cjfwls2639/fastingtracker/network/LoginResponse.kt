package com.github.cjfwls2639.fastingtracker.network

data class LoginResponse(
    val token: String,
    val refreshToken: String? = null
)