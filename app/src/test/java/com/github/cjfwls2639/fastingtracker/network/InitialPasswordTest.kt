package com.github.cjfwls2639.fastingtracker.network

import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class InitialPasswordTest {
    @Test fun menuOnlyForGoogleOnlyAccounts() {
        assertTrue(VerificationMethods.GOOGLE.canSetInitialPassword)
        assertFalse(VerificationMethods.BOTH.canSetInitialPassword)
        assertFalse(VerificationMethods.PASSWORD.canSetInitialPassword)
    }

    @Test fun checksConfirmationAndUtf8BytesWithoutTrimming() {
        assertNotNull(passwordError("short", "short"))
        assertNotNull(passwordError("        ", "        "))
        assertNotNull(passwordError("long enough ", "long enough"))
        assertNotNull(passwordError("a".repeat(65), "a".repeat(65)))
        assertNotNull(passwordError("한".repeat(25), "한".repeat(25)))
        assertNull(passwordError("한".repeat(24), "한".repeat(24)))
        assertNull(passwordError("12345678", "12345678"))
    }

    @Test fun sendsOnlyPasswordAndGoogleProof() {
        val body = InitialPasswordRequest("token-example", "sample-password")
        val json = Gson().toJsonTree(body).asJsonObject
        assertEquals(setOf("idToken", "password"), json.keySet())
        assertEquals("token-example", json["idToken"].asString)
        assertEquals("sample-password", json["password"].asString)
        assertFalse(body.toString().contains("token-example"))
        assertFalse(body.toString().contains("sample-password"))
    }
}
