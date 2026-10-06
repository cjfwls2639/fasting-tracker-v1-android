package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.network.FastingEndRequest
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.FastingStartRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatElapsedTime
import com.github.cjfwls2639.fastingtracker.util.formatMealDateTime
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import retrofit2.HttpException
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import com.github.cjfwls2639.fastingtracker.service.FastingTimerService
import com.github.cjfwls2639.fastingtracker.widget.FastingWidgetProvider
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger

@Composable
fun HomeScreen(
    onMealListClick: () -> Unit,
    onFastingHistoryClick: () -> Unit,
    onLogout: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    val context = LocalContext.current

    var currentFasting by remember {
        mutableStateOf<FastingSessionResponse?>(null)
    }

    var message by remember {
        mutableStateOf("")
    }

    var elapsedSeconds by remember {
        mutableStateOf(0L)
    }

    LaunchedEffect(Unit) {
        try {
            val fasting =
                RetrofitClient.fastingSessionApi.getCurrentFasting()

            currentFasting = fasting

            val serviceIntent =
                Intent(
                    context,
                    FastingTimerService::class.java
                ).apply {
                    putExtra(FastingTimerService.EXTRA_START_TIME, fasting.startTime)
                }

            ContextCompat.startForegroundService(
                context,
                serviceIntent
            )

        } catch (e: HttpException) {

            if (e.code() == 400 ||
                e.code() == 404 ||
                e.code() == 409
            ) {
                currentFasting = null
            } else {
                message = "단식 상태 조회 실패: ${e.message()}"
            }

        } catch (e: Exception) {
            message = "단식 상태 조회 실패: ${e.message}"
        }
    }

    LaunchedEffect(currentFasting) {

        val fasting = currentFasting

        if (fasting != null) {

            val startTime =
                LocalDateTime.parse(fasting.startTime)

            while (true) {

                elapsedSeconds =
                    Duration.between(
                        startTime,
                        LocalDateTime.now()
                    ).seconds

                delay(1000)
            }

        } else {
            elapsedSeconds = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {

        Text(
            text = "Fasting Tracker",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 4.dp
            )
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = if (currentFasting != null) {
                        "현재 단식 중"
                    } else {
                        "현재 단식 중이 아닙니다"
                    },
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = formatElapsedTime(elapsedSeconds),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )

                if (currentFasting != null) {

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "시작 ${formatMealDateTime(currentFasting!!.startTime)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (currentFasting == null) {

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {

                                    val now =
                                        LocalDateTime.now()
                                            .withNano(0)
                                            .toString()

                                    currentFasting =
                                        RetrofitClient
                                            .fastingSessionApi
                                            .startFasting(
                                                FastingStartRequest(
                                                    startTime = now
                                                )
                                            )

                                    AnalyticsLogger.logFastingStarted()

                                    val serviceIntent =
                                        Intent(
                                            context,
                                            FastingTimerService::class.java
                                        ).apply {
                                            putExtra(
                                                FastingTimerService.EXTRA_START_TIME,
                                                currentFasting!!.startTime
                                            )
                                        }

                                    ContextCompat.startForegroundService(
                                        context,
                                        serviceIntent
                                    )

                                    message = ""

                                } catch (e: Exception) {
                                    message =
                                        "단식 시작 실패: ${e.message}"
                                }
                            }
                        }
                    ) {
                        Text("단식 시작")
                    }

                } else {

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {

                                    val now =
                                        LocalDateTime.now()
                                            .withNano(0)
                                            .toString()

                                    RetrofitClient
                                        .fastingSessionApi
                                        .endFasting(
                                            FastingEndRequest(
                                                endTime = now
                                            )
                                        )

                                    AnalyticsLogger.logFastingEnded()

                                    val serviceIntent =
                                        Intent(
                                            context,
                                            FastingTimerService::class.java
                                        )

                                    context.stopService(serviceIntent)

                                    FastingWidgetProvider.updateWidget(
                                        context = context,
                                        status = "현재 단식 중이 아닙니다",
                                        timer = "00:00:00"
                                    )

                                    currentFasting = null
                                    message = "단식을 종료했습니다."

                                } catch (e: Exception) {
                                    message =
                                        "단식 종료 실패: ${e.message}"
                                }
                            }
                        }
                    ) {
                        Text("단식 종료")
                    }
                }
            }
        }

        if (message.isNotBlank()) {

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "기록",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Button(
                onClick = onMealListClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("식사 기록")
            }

            Button(
                onClick = onFastingHistoryClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("단식 기록")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("로그아웃")
        }
    }
}
