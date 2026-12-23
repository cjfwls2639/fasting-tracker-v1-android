package com.github.cjfwls2639.fastingtracker.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.*
import com.github.cjfwls2639.fastingtracker.widget.FastingWidgetProvider

class FastingTimerService : Service() {
    private var ticker: Job? = null
    private var tickingFrom: LocalDateTime? = null

    companion object {
        private const val CHANNEL_ID = "fasting_timer_channel"
        private const val NOTIFICATION_ID = 1

        const val EXTRA_START_TIME = "extra_start_time"

        internal fun reset(context: Context, status: String): Boolean {
            val stopped = runCatching {
                context.stopService(Intent(context, FastingTimerService::class.java))
            }
            val cleared = runCatching {
                FastingWidgetProvider.updateWidget(context, status, "00:00:00")
            }
            return stopped.isSuccess && cleared.isSuccess
        }
    }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val startTime = intent?.getStringExtra(EXTRA_START_TIME)?.let {
            runCatching { LocalDateTime.parse(it) }.getOrNull()
        }
        if (startTime == null) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        // 홈을 다시 열어도 같은 단식에는 갱신 작업을 하나만 유지한다.
        if (ticker?.isActive == true && tickingFrom == startTime) return START_NOT_STICKY
        ticker?.cancel()
        tickingFrom = startTime
        val manager = getSystemService(NotificationManager::class.java)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Fasting Tracker")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOnlyAlertOnce(true)
            .setOngoing(true)

        fun render(first: Boolean) {
            val elapsed = Duration.between(startTime, LocalDateTime.now()).seconds
            val time = formatElapsedTime(elapsed.coerceAtLeast(0L))
            val notification = builder.setContentText("단식 중 $time").build()
            if (first) startForeground(NOTIFICATION_ID, notification)
            else manager.notify(NOTIFICATION_ID, notification)
            FastingWidgetProvider.updateWidget(this, "단식 중", time)
        }

        render(first = true)
        ticker = serviceScope.launch {
            while (isActive) {
                delay(1000)
                render(first = false)
            }
        }
        return START_NOT_STICKY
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
            SupervisorJob() + Dispatchers.Main.immediate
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