package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.StoredSession
import com.google.gson.Gson
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class GoogleDeletionCheckTest {
    @Test
    fun preflightNeverSendsConfirmationOrCallsDelete() {
        val captured = mutableListOf<okhttp3.Request>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            captured.add(request)
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(204).message("No Content").body("".toResponseBody()).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/")
            .client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(AccountDeletionApi::class.java)
        val target = DeletionTarget(StoredSession("test", "access", null))
        val response = runBlocking {
            api.checkGoogle(target, GoogleDeletionCheck("test-token", "test-nonce-abc123456"))
        }
        assertNull(googleCheckError(response))
        val request = captured.single()
        assertEquals("/users/me/verify-google", request.url.encodedPath)
        assertSame(target, request.tag(DeletionTarget::class.java))
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        val json = Gson().fromJson(buffer.readUtf8(), com.google.gson.JsonObject::class.java)
        assertEquals(2, json.size())
        assertFalse(json.has("confirmed"))
        assertEquals("test-token", json.get("idToken").asString)
        assertEquals("test-nonce-abc123456", json.get("nonce").asString)
    }

    @Test
    fun onlyExplicitMismatchIsDescribedAsWrongAccount() {
        fun message(code: String): String {
            val raw = Response.Builder()
                .request(okhttp3.Request.Builder().url("https://example.invalid/").build())
                .protocol(Protocol.HTTP_1_1).code(403).message("Forbidden")
                .header("X-Google-Check", code).build()
            val response = retrofit2.Response.error<Void>("".toResponseBody(), raw)
            return requireNotNull(googleCheckError(response))
        }
        val reasons = listOf("TOKEN_STALE", "TOKEN_INVALID", "REQUEST_MISMATCH", "UNKNOWN")
        assertTrue(message("ACCOUNT_MISMATCH").contains("연결되어 있지"))
        assertTrue(reasons.none { message(it).contains("연결되어 있지") })
        assertEquals(4, reasons.map { message(it) }.distinct().size)
    }
}
