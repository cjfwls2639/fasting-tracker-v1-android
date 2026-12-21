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

class AccountDeletionTest {
    private val gson = Gson()

    @Test
    fun passwordRequestContainsOnlyPasswordAndConfirmation() {
        val proof = AccountDeletionRequest(password = "test-pass")
        val json = gson.toJsonTree(proof).asJsonObject
        assertEquals(2, json.size())
        assertTrue(json.get("confirmed").asBoolean)
        assertEquals("test-pass", json.get("password").asString)
        assertFalse(proof.toString().contains("test-pass"))
    }

    @Test
    fun missingMixedAndBlankCredentialsAreRejected() {
        val invalid = listOf(
            null to null, "test" to "token", " " to null, null to "",
            "a".repeat(65) to null, null to "a".repeat(8193)
        )
        invalid.forEach { (password, token) ->
            val failure = runCatching { AccountDeletionRequest(password, token) }.exceptionOrNull()
            assertTrue(failure is IllegalArgumentException)
        }
    }

    @Test
    fun tokenRotationIsAllowedButAccountChangesAreBlocked() {
        val target = DeletionTarget(StoredSession("a", "old", "refresh"))
        assertTrue(target.matches(StoredSession("a", "new", "rotated")))
        assertFalse(target.matches(StoredSession("b", "old", "refresh")))
        val legacy = DeletionTarget(StoredSession(null, "old", null))
        assertFalse(legacy.matches(StoredSession(null, "other", null)))
    }

    @Test
    fun googleRequestHasLocalTagAndNoUserIdOrPassword() {
        // 네트워크에 나가지 않고 Retrofit이 만든 요청을 확인한다.
        val target = DeletionTarget(StoredSession("test-session", "local-access", null))
        var captured: okhttp3.Request? = null
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            captured = request
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1)
                .code(204).message("No Content").body("".toResponseBody()).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/")
            .client(client).addConverterFactory(GsonConverterFactory.create())
            .build().create(AccountDeletionApi::class.java)
        val result = runBlocking {
            api.deleteAccount(target, AccountDeletionRequest(idToken = "sample-token"))
        }
        assertEquals(204, result.code())
        val request = requireNotNull(captured)
        assertEquals("POST", request.method)
        assertEquals("/users/me/delete", request.url.encodedPath)
        assertSame(target, request.tag(DeletionTarget::class.java))
        val buffer = Buffer()
        requireNotNull(request.body).writeTo(buffer)
        val json = gson.fromJson(buffer.readUtf8(), com.google.gson.JsonObject::class.java)
        assertEquals(2, json.size())
        assertTrue(json.get("confirmed").asBoolean)
        assertEquals("sample-token", json.get("idToken").asString)
    }
}
