package com.github.cjfwls2639.fastingtracker.network

import com.google.gson.annotations.SerializedName
import retrofit2.Response

internal class GoogleDeletionCheck(
    @field:SerializedName("idToken") val idToken: String,
    @field:SerializedName("nonce") val nonce: String
) {
    override fun toString() = "GoogleDeletionCheck[redacted]"
}

internal fun googleCheckError(response: Response<Void>): String? {
    response.errorBody()?.close()
    return when (response.code()) {
        204 -> null
        400 -> "Google 인증 요청을 확인할 수 없어요. 앱 버전을 확인해 주세요."
        401 -> "앱 로그인이 만료됐어요. 다시 로그인해 주세요."
        403 -> when (response.headers()["X-Google-Check"]) {
            "ACCOUNT_MISMATCH" -> "선택한 Google 계정이 현재 앱 계정에 연결되어 있지 않아요."
            "TOKEN_STALE" -> "Google 인증 시간이 지났어요. 새 인증으로 다시 시도해 주세요."
            "REQUEST_MISMATCH" -> "이전 요청의 인증 정보가 돌아왔어요. Google 인증을 다시 시작해 주세요."
            "TOKEN_INVALID" -> "서버가 Google 인증 정보를 검증하지 못했어요. (G-403)"
            else -> "서버가 본인 확인을 거부했어요. (HTTP 403)"
        }
        404, 405 -> "서버에 Google 본인 확인 기능이 아직 적용되지 않았어요."
        429 -> "요청이 너무 많아요. 잠시 후 다시 시도해 주세요."
        else -> "서버에서 Google 계정을 확인할 수 없어요. (HTTP ${response.code()})"
    }
}
