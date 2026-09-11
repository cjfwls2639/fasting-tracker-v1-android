package com.github.cjfwls2639.fastingtracker.network

import android.content.Context
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.create

object RetrofitClient {

    private const val BASE_URL = "http://127.0.0.1:8080/"

    private lateinit var retrofit: Retrofit

    fun initialize(context: Context) {

        val tokenManager = TokenManager(
            context.applicationContext
        )

        val authInterceptor =
            AuthInterceptor(tokenManager)

        val loggingInterceptor =
            HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }

        val unauthorizedInterceptor =
            UnauthorizedInterceptor(tokenManager)

        val client =
            OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .addInterceptor(unauthorizedInterceptor)
                .addInterceptor(loggingInterceptor)
                .build()

        retrofit =
            Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(client)
                .addConverterFactory
                .addInterceptor(loggingInterceptor)
                (
                    GsonConverterFactory.create()
                )
                .build()
    }

    val authApi: AuthApi
        get() = retrofit.create(AuthApi::class.java)
    val mealApi: MealApi
        get() = retrofit.create(MealApi::class.java)

    val fastingSessionApi: FastingSessionApi
        get() = retrofit.create(FastingSessionApi::class.java)
}