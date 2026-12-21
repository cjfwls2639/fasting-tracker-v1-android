package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.TokenManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

internal class RequestSession(val id: String?)
class AuthInterceptor(
    private val tokenManager: TokenManager
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val session = runBlocking { tokenManager.readSession() }

        // 확인 도중 다른 계정으로 바뀌었다면 그 계정의 JWT를 붙이지 않는다.
        val target = request.tag(DeletionTarget::class.java)
        if (target != null && (session == null || !target.matches(session))) {
            throw SessionChangedException()
        }
        if (session == null) return chain.proceed(request)

        val authenticatedRequest = request.newBuilder()
            .header("Authorization", "Bearer ${session.accessToken}")
            .tag(RequestSession::class.java, RequestSession(session.id))
            .build()

        return chain.proceed(authenticatedRequest)
    }
}