package com.github.cjfwls2639.fastingtracker.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.*
import com.github.cjfwls2639.fastingtracker.widget.FastingWidgetProvider

class FastingTimerService : Service() {
    companion object{
        private const val CHANNEL_ID = "fasting_timer_channel"
        private const val NOTIFICATION_ID = 1

        const val EXTRA_START_TIME = "extra_start_time"
    }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val startTimeString = intent?.getStringExtra(EXTRA_START_TIME)

        if (startTimeString == null){
            stopSelf()
            return START_NOT_STICKY
        }

        val startTime = LocalDateTime.parse(startTimeString)

        val initialNotification =
            NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Fasting Tracker")
                .setContentText("단식 중 00:00:00")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .build()

        startForeground(
            NOTIFICATION_ID,
            initialNotification
        )

        serviceScope.launch {
            while (isActive){
                val elapsedSeconds =
                    Duration.between(
                        startTime,
                        LocalDateTime.now()
                    ).seconds
                        .coerceAtLeast(0)

                val formattedTime =
                    formatElapsedTime(elapsedSeconds)

                val notification =
                    NotificationCompat.Builder(
                        this@FastingTimerService,
                        CHANNEL_ID
                    )
                        .setContentTitle("Fasting Tracker")
                        .setContentText(
                            "단식 중 $formattedTime"
                        )
                        .setSmallIcon(
                            android.R.drawable.ic_lock_idle_alarm
                        )
                        .setOngoing(true)
                        .build()

                val notificationManager =
                    getSystemService(
                        NotificationManager::class.java
                    )

                notificationManager.notify(
                    NOTIFICATION_ID,
                    notification
                )

                FastingWidgetProvider.updateWidget(
                    context = this@FastingTimerService,
                    status = "단식 중",
                    timer = formattedTime
                )

                delay(1000)
            }
        }

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    private fun createNotificationChannel(){
        if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
            val channel = NotificationChannel(
                CHANNEL_ID,
                "단식 타이머",
                NotificationManager.IMPORTANCE_LOW
            )

            val notificationManager = getSystemService(NotificationManager::class.java)

            notificationManager.createNotificationChannel(channel)
        }
    }

    private val serviceScope =
        CoroutineScope(
            SupervisorJob() + Dispatchers.Default
        )

    private fun formatElapsedTime(
        totalSeconds: Long
    ): String {

        val hours = totalSeconds / 3600
        val minutes =
            (totalSeconds % 3600) / 60
        val seconds =
            totalSeconds % 60

        return String.format(
            "%02d:%02d:%02d",
            hours,
            minutes,
            seconds
        )
    }

    override fun onDestroy() {
        super.onDestroy()

        serviceScope.cancel()
    }
}