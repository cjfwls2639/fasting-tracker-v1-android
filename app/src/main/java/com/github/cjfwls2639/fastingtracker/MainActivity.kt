package com.github.cjfwls2639.fastingtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.cjfwls2639.fastingtracker.ui.theme.FastingTrackerTheme
import com.github.cjfwls2639.fastingtracker.navigation.AppScreen
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger

class MainActivity : ComponentActivity() {
    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                println("알림 권한 허용됨")
            } else {
                println("알림 권한 거부됨")
            }
        }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        RetrofitClient.initialize(this)
        AnalyticsLogger.initialize(this)

        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

        setContent {
            FastingTrackerTheme {
                AppScreen()
            }
        }
    }
}