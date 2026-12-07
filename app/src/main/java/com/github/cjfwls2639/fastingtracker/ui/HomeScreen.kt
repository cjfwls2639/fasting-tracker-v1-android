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
import androidx.compose.material3.CircularProgressIndicator
import java.io.IOException
import kotlinx.coroutines.CancellationException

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

    var isInitialLoading by remember {
        mutableStateOf(true)
    }

    var isFastingActionInProgress by remember {
        mutableStateOf(false)
    }

    var isFastingStatusKnown by remember {
        mutableStateOf(false)
    }

    var retryCount by remember {
        mutableIntStateOf(0)
    }

    LaunchedEffect(retryCount) {

        isInitialLoading = true
        isFastingStatusKnown = false
        message = ""

        try {

            val fasting =
                RetrofitClient.fastingSessionApi.getCurrentFasting()

            currentFasting = fasting
            isFastingStatusKnown = true

            val serviceResult = runCatching {

                val serviceIntent =
                    Intent(
                        context,
                        FastingTimerService::class.java
                    ).apply {
                        putExtra(
                            FastingTimerService.EXTRA_START_TIME,
                            fasting.startTime
                        )
                    }

                ContextCompat.startForegroundService(
                    context,
                    serviceIntent
                )
            }

            if (serviceResult.isFailure) {
                message =
                    "단식 상태는 확인했지만 알림을 시작하지 못했습니다."
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: HttpException) {

            when (e.code()) {

                400, 404, 409 -> {
                    currentFasting = null
                    isFastingStatusKnown = true
                }

                401 -> {
                    message =
                        "로그인이 만료되었습니다. 다시 로그인해주세요."
                }

                in 500..599 -> {
                    message =
                        "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."
                }

                else -> {
                    message =
                        "단식 상태를 불러오지 못했습니다."
                }
            }

        } catch (e: IOException) {

            message =
                "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

        } catch (e: Exception) {

            message =
                "단식 상태를 불러오지 못했습니다."

        } finally {

            isInitialLoading = false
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
                    text =
                        when {
                            isInitialLoading ->
                                "단식 상태 확인 중..."

                            !isFastingStatusKnown ->
                                "단식 상태 확인 실패"

                            currentFasting != null ->
                                "현재 단식 중"

                            else ->
                                "현재 단식 중이 아닙니다"
                        },
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(20.dp))

                if (isInitialLoading) {

                    CircularProgressIndicator()

                } else if (isFastingStatusKnown) {

                    Text(
                        text = formatElapsedTime(elapsedSeconds),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!isInitialLoading &&
                    isFastingStatusKnown &&
                    currentFasting != null
                ) {

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "시작 ${formatMealDateTime(currentFasting!!.startTime)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (!isInitialLoading && !isFastingStatusKnown) {

                    Button(
                        onClick = {
                            isInitialLoading = true
                            retryCount++
                        }
                    ) {
                        Text("다시 시도")
                    }

                } else if (!isInitialLoading) {

                    if (currentFasting == null) {

                        Button(
                            enabled = !isFastingActionInProgress,
                            onClick = {

                                coroutineScope.launch {

                                    isFastingActionInProgress = true
                                    message = ""

                                    try {

                                        val now =
                                            LocalDateTime.now()
                                                .withNano(0)
                                                .toString()

                                        val startedFasting =
                                            RetrofitClient
                                                .fastingSessionApi
                                                .startFasting(
                                                    FastingStartRequest(
                                                        startTime = now
                                                    )
                                                )

                                        currentFasting = startedFasting

                                        AnalyticsLogger.logFastingStarted()

                                        val serviceResult =
                                            runCatching {

                                                val serviceIntent =
                                                    Intent(
                                                        context,
                                                        FastingTimerService::class.java
                                                    ).apply {
                                                        putExtra(
                                                            FastingTimerService.EXTRA_START_TIME,
                                                            startedFasting.startTime
                                                        )
                                                    }

                                                ContextCompat.startForegroundService(
                                                    context,
                                                    serviceIntent
                                                )
                                            }

                                        message =
                                            if (serviceResult.isSuccess) {
                                                ""
                                            } else {
                                                "단식은 시작됐지만 알림을 시작하지 못했습니다."
                                            }

                                    } catch (e: HttpException) {

                                        message =
                                            when (e.code()) {
                                                409 ->
                                                    "이미 진행 중인 단식이 있습니다."

                                                401 ->
                                                    "로그인이 만료되었습니다. 다시 로그인해주세요."

                                                in 500..599 ->
                                                    "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."

                                                else ->
                                                    "단식을 시작하지 못했습니다."
                                            }

                                    } catch (e: IOException) {

                                        message =
                                            "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

                                    } catch (e: Exception) {

                                        message =
                                            "단식을 시작하는 중 문제가 발생했습니다."

                                    } finally {

                                        isFastingActionInProgress = false
                                    }
                                }
                            }
                        ) {

                            if (isFastingActionInProgress) {

                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Text("시작 중...")

                            } else {

                                Text("단식 시작")
                            }
                        }

                    } else {

                        Button(
                            enabled = !isFastingActionInProgress,
                            onClick = {

                                coroutineScope.launch {

                                    isFastingActionInProgress = true
                                    message = ""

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

                                        currentFasting = null

                                        val cleanupResult =
                                            runCatching {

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
                                            }

                                        message =
                                            if (cleanupResult.isSuccess) {
                                                "단식을 종료했습니다."
                                            } else {
                                                "단식은 종료됐지만 알림 갱신에 문제가 발생했습니다."
                                            }

                                    } catch (e: HttpException) {

                                        message =
                                            when (e.code()) {
                                                401 ->
                                                    "로그인이 만료되었습니다. 다시 로그인해주세요."

                                                in 500..599 ->
                                                    "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."

                                                else ->
                                                    "단식을 종료하지 못했습니다."
                                            }

                                    } catch (e: IOException) {

                                        message =
                                            "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

                                    } catch (e: Exception) {

                                        message =
                                            "단식을 종료하는 중 문제가 발생했습니다."

                                    } finally {

                                        isFastingActionInProgress = false
                                    }
                                }
                            }
                        ) {

                            if (isFastingActionInProgress) {

                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )

                                Spacer(modifier = Modifier.width(8.dp))

                                Text("종료 중...")

                            } else {

                                Text("단식 종료")
                            }
                        }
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
