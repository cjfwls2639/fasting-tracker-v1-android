package com.github.cjfwls2639.fastingtracker.network

import com.google.gson.annotations.SerializedName

internal val VerificationMethods.canSetInitialPassword: Boolean
    get() = this == VerificationMethods.GOOGLE

internal class PasswordChallenge(@field:SerializedName("nonce") val nonce: String?)

internal class InitialPasswordRequest(
    @field:SerializedName("idToken") private val idToken: String,
    @field:SerializedName("password") private val password: String
) {
    override fun toString() = "InitialPasswordRequest[redacted]"
}

internal fun newPasswordError(password: String): String? = when {
    password.isBlank() || password.length !in 8..64 -> "비밀번호는 8~64자로 입력해 주세요."
    password.toByteArray(Charsets.UTF_8).size > 72 ->
        "비밀번호가 너무 길어요. 한글만 입력하면 최대 24자까지 가능해요."
    else -> null
}

internal fun passwordError(password: String, repeat: String): String? =
    newPasswordError(password) ?: if (password != repeat) "두 비밀번호가 일치하지 않아요." else null
