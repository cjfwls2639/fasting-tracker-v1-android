package com.github.cjfwls2639.fastingtracker.network

import com.github.cjfwls2639.fastingtracker.data.StoredSession
import com.google.gson.Gson
import org.junit.Assert.*
import org.junit.Test

class CurrentUserTest {
    private val session = StoredSession("session-a", "access", "refresh")

    private fun profile(flags: String): CurrentAccount? {
        val json = """{"email":"a@example.com","nickname":"test",$flags}"""
        return Gson().fromJson(json, CurrentUserResponse::class.java).toAccount(session)
    }

    @Test
    fun onlyPassword() {
        val me = requireNotNull(profile("\"hasPassword\":true,\"googleLinked\":false"))
        assertEquals(VerificationMethods.PASSWORD, me.methods)
        assertEquals("a@example.com", me.email)
        assertEquals("test", me.nickname)
        assertSame(session, me.session)
    }

    @Test
    fun onlyGoogle() {
        assertEquals(VerificationMethods.GOOGLE,
            profile("\"hasPassword\":false,\"googleLinked\":true")?.methods)
    }

    @Test
    fun linkedOffersBoth() {
        assertEquals(VerificationMethods.BOTH,
            profile("\"hasPassword\":true,\"googleLinked\":true")?.methods)
    }

    @Test
    fun missingOrUnusableMethodsDoNotEnableDeletion() {
        assertNull(profile("\"hasPassword\":true"))
        assertNull(profile("\"googleLinked\":true"))
        assertNull(profile("\"hasPassword\":false,\"googleLinked\":false"))
        assertNull(CurrentUserResponse(null, "test", true, true).toAccount(session))
    }
}
