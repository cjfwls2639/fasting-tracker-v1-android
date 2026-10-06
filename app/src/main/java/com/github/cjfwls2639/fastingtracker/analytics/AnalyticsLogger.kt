package com.github.cjfwls2639.fastingtracker.analytics

import android.content.Context
import com.google.firebase.analytics.FirebaseAnalytics

object AnalyticsLogger {
    private lateinit var analytics: FirebaseAnalytics

    fun initialize(context: Context){
        analytics = FirebaseAnalytics.getInstance(
            context.applicationContext
        )
    }

    fun logLoginSuccess(){
        analytics.logEvent("login_success", null)
    }

    fun logFastingStarted(){
        analytics.logEvent("fasting_started", null)
    }

    fun logFastingEnded(){
        analytics.logEvent("fasting_ended", null)
    }

    fun logMealCreated(){
        analytics.logEvent("meal_created", null)
    }
}