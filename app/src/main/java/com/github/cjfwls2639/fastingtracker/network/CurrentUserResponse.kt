package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.StoredSession
import com.google.gson.annotations.SerializedName

internal enum class VerificationMethods { PASSWORD, GOOGLE, BOTH }

internal class CurrentAccount(
    val session: StoredSession,
    val email: String,
    val nickname: String,
    val methods: VerificationMethods
)

// 누락된 필드를 false로 추측하면 다른 인증 수단을 잘못 표시할 수 있다.
internal class CurrentUserResponse(
    @field:SerializedName("email") private val email: String?,
    @field:SerializedName("nickname") private val nickname: String?,
    @field:SerializedName("hasPassword") private val hasPassword: Boolean?,
    @field:SerializedName("googleLinked") private val googleLinked: Boolean?
) {
    fun toAccount(session: StoredSession): CurrentAccount? {
        if (email.isNullOrBlank() || nickname.isNullOrBlank()) return null
        val password = hasPassword ?: return null
        val google = googleLinked ?: return null
        val methods = when {
            password && google -> VerificationMethods.BOTH
            password -> VerificationMethods.PASSWORD
            google -> VerificationMethods.GOOGLE
            else -> return null
        }
        return CurrentAccount(session, email, nickname, methods)
    }
}
