package com.github.cjfwls2639.fastingtracker.network

import android.content.Context
import com.github.cjfwls2639.fastingtracker.BuildConfig
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext


object RetrofitClient {

    private lateinit var retrofit: Retrofit
    private lateinit var publicAuthApi: AuthApi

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

        val authClient = OkHttpClient.Builder()
            .retryOnConnectionFailure(false)
            .addInterceptor(loggingInterceptor)
            .build()

        publicAuthApi = Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(authClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(AuthApi::class.java)

        val unauthorizedInterceptor = UnauthorizedInterceptor(tokenManager, publicAuthApi)

        val client =
            OkHttpClient.Builder()
                .addInterceptor(authInterceptor)
                .addInterceptor(unauthorizedInterceptor)
                .addInterceptor(loggingInterceptor)
                .build()

        retrofit =
            Retrofit.Builder()
                .baseUrl(BuildConfig.BASE_URL)
                .client(client)
                .addConverterFactory(
                    GsonConverterFactory.create()
                )
                .build()

        suspend fun logout(tokenManager: TokenManager) {
            val session = tokenManager.readSession() ?: return

            try {
                val refreshToken = session.refreshToken
                if (!refreshToken.isNullOrBlank()) {
                    authApi.logout(RefreshTokenRequest(refreshToken)).errorBody()?.close()
                }
            } catch (_: IOException) {
                // 서버에 연결할 수 없어도 이 기기에서는 로그아웃한다.
            } finally {
                withContext(NonCancellable) {
                    tokenManager.clearLoggedOutSession(session)
                }
            }
        }
    }


    val authApi: AuthApi
        get() = publicAuthApi
    val mealApi: MealApi
        get() = retrofit.create(MealApi::class.java)

    val fastingSessionApi: FastingSessionApi
        get() = retrofit.create(FastingSessionApi::class.java)

    suspend fun logout(tokenManager: TokenManager) {
        val session = tokenManager.readSession() ?: return

        try {
            val refreshToken = session.refreshToken
            if (!refreshToken.isNullOrBlank()) {
                authApi.logout(RefreshTokenRequest(refreshToken)).errorBody()?.close()
            }
        } catch (_: IOException) {
            // 서버에 연결할 수 없어도 이 기기에서는 로그아웃한다.
        } finally {
            withContext(NonCancellable) {
                tokenManager.clearLoggedOutSession(session)
            }
        }
    }

}