package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.TokenManager
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class UnauthorizedInterceptor(
    private val tokenManager: TokenManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val response = chain.proceed(chain.request())

        if(response.code == 401){
            runBlocking {
                tokenManager.clearToken()
            }
        }
        return response;
    }
}