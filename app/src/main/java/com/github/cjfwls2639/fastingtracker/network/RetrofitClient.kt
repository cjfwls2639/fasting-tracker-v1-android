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
    internal lateinit var accountDeletionApi: AccountDeletionApi
        private set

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

        // 동일한 JWT 인증 및 갱신 경로를 사용하되, 연결 실패와 리다이렉트로 재전송하지 않는다.
        accountDeletionApi = retrofit.newBuilder()
            .client(
                client.newBuilder()
                    .retryOnConnectionFailure(false)
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .build()
            )
            .build()
            .create(AccountDeletionApi::class.java)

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