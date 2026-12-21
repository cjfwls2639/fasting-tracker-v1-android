package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.StoredSession
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Tag
import java.io.IOException

internal interface AccountDeletionApi {
    @GET("/users/me")
    suspend fun currentUser(@Tag target: DeletionTarget): Response<CurrentUserResponse>

    // 삭제 권한을 부여하지 않는 사전 확인용 요청이다.
    @POST("/users/me/verify-google")
    suspend fun checkGoogle(
        @Tag target: DeletionTarget,
        @Body request: GoogleDeletionCheck
    ): Response<Void>

    // 계정 전환 방지 태그와 리다이렉트를 차단한 인증 클라이언트를 공유한다.
    @POST("/users/me/password/challenge")
    suspend fun passwordChallenge(@Tag target: DeletionTarget): Response<PasswordChallenge>

    @POST("/users/me/password")
    suspend fun setInitialPassword(
        @Tag target: DeletionTarget,
        @Body request: InitialPasswordRequest
    ): Response<Void>

    @POST("/users/me/delete")
    suspend fun deleteAccount(
        @Tag target: DeletionTarget,
        @Body request: AccountDeletionRequest
    ): Response<Void>
}

// @Tag는 기기에서 요청 대상을 확인할 때만 쓰고 서버에는 보내지 않는다.
internal class DeletionTarget(private val original: StoredSession) {
    fun matches(current: StoredSession): Boolean =
        if (original.id != null) original.id == current.id
        else current.id == null && original.accessToken == current.accessToken
}

internal class SessionChangedException : IOException("Account session changed")

internal class AccountDeletionRequest(
    @field:SerializedName("password") private val password: String? = null,
    @field:SerializedName("idToken") private val idToken: String? = null
) {
    @field:SerializedName("confirmed") private val confirmed = true

    init {
        require((password == null) != (idToken == null))
        require(password == null || (password.isNotBlank() && password.length <= 64))
        require(idToken == null || (idToken.isNotBlank() && idToken.length <= 8192))
    }

    override fun toString() = "AccountDeletionRequest[redacted]"
}
