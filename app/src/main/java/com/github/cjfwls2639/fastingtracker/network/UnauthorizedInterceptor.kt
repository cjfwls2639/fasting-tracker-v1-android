package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.google.gson.JsonParseException
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

class UnauthorizedInterceptor(
    private val tokenManager: TokenManager,
    private val authApi: AuthApi
) : Interceptor {

    companion object {
        private val refreshLock = Any()
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.code != 401) return response

        val requestSession = request.tag(RequestSession::class.java) ?: return response
        val sentAuthorization = request.header("Authorization") ?: return response

        val accessToken = try {
            // 여러 요청이 동시에 401을 받아도 같은 갱신 토큰을 두 번 보내면 세션이 폐기된다.
            // 먼저 갱신한 요청이 있으면 잠금 안에서 그 결과를 읽어 재사용한다.
            synchronized(refreshLock) {
                runBlocking { tokenForRetry(requestSession, sentAuthorization) }
            }
        } catch (error: IOException) {
            response.close()
            throw error
        } catch (error: JsonParseException) {
            response.close()
            throw IOException("Invalid refresh response", error)
        } ?: return response

        response.close()
        val retry = request.newBuilder()
            .header("Authorization", "Bearer $accessToken")
            .build()

        return chain.proceed(retry)
    }

    private suspend fun tokenForRetry(
        requestSession: RequestSession,
        sentAuthorization: String
    ): String? {
        val session = tokenManager.readSession() ?: return null
        if (session.id != requestSession.id) return null

        if (sentAuthorization != "Bearer ${session.accessToken}") {
            return session.accessToken
        }

        val refreshToken = session.refreshToken
        if (refreshToken.isNullOrBlank()) {
            tokenManager.clearTokenIfCurrent(session)
            return null
        }

        val result = authApi.refresh(RefreshTokenRequest(refreshToken)).execute()
        if (!result.isSuccessful) {
            result.errorBody()?.close()
            if (result.code() == 400 || result.code() == 401) {
                tokenManager.clearTokenIfCurrent(session)
            }
            return null
        }

        val tokens = result.body() ?: throw IOException("Missing refresh response")
        val nextAccessToken: String? = tokens.token
        val nextRefreshToken = tokens.refreshToken
        if (nextAccessToken.isNullOrBlank() || nextRefreshToken.isNullOrBlank()) {
            throw IOException("Missing tokens in refresh response")
        }

        val saved = tokenManager.replaceTokensIfCurrent(
            session,
            nextAccessToken,
            nextRefreshToken
        )
        return if (saved) nextAccessToken else null
    }
}