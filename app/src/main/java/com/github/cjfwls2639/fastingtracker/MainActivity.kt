package com.github.cjfwls2639.fastingtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.cjfwls2639.fastingtracker.ui.theme.FastingTrackerTheme
import com.github.cjfwls2639.fastingtracker.navigation.AppScreen
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        RetrofitClient.initialize(this)

        setContent {
            FastingTrackerTheme {
                AppScreen()
            }
        }
    }
}