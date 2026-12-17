package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import com.github.cjfwls2639.fastingtracker.util.mealTypeToKorean
import com.github.cjfwls2639.fastingtracker.ui.theme.Pine
import java.time.LocalDate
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
    onAddMeal: () -> Unit,
    onBusy: (Boolean) -> Unit,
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

    var changingHistory by remember { mutableIntStateOf(0) }
    var meals by remember { mutableStateOf<List<MealResponse>?>(null) }
    var history by remember { mutableStateOf<List<FastingSessionResponse>?>(null) }
    var mealFailed by remember { mutableStateOf(false) }
    var historyFailed by remember { mutableStateOf(false) }

    // Fetch records only when the screen opens, after a change, or on retry.
    LaunchedEffect(retryCount) {
        mealFailed = false
        try {
            meals = RetrofitClient.mealApi.getMeals()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mealFailed = true
        }
    }
    LaunchedEffect(retryCount, changingHistory) {
        historyFailed = false
        try {
            history = RetrofitClient.fastingSessionApi.getFastingSessions()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            historyFailed = true
        }
    }

    val active = currentFasting
    val latest = remember(meals) { meals?.maxByOrNull { it.endedAt } }
    val lastTime = timestamp(latest?.endedAt)
    val recent = remember(meals, history, active) {
        recentEntries(meals.orEmpty(), history.orEmpty(), active)
    }

    fun toggleFast() {
        if (isFastingActionInProgress || !isFastingStatusKnown || isInitialLoading) return
        isFastingActionInProgress = true
        onBusy(true)
        message = ""
        coroutineScope.launch {
            try {
                val now = LocalDateTime.now().withNano(0).toString()
                if (active == null) {
                    val started = RetrofitClient.fastingSessionApi.startFasting(FastingStartRequest(now))
                    currentFasting = started
                    AnalyticsLogger.logFastingStarted()
                    runCatching {
                        val intent = Intent(context, FastingTimerService::class.java).apply {
                            putExtra(FastingTimerService.EXTRA_START_TIME, started.startTime)
                        }
                        ContextCompat.startForegroundService(context, intent)
                    }.onFailure { message = "단식은 시작됐지만 알림을 시작하지 못했습니다." }
                } else {
                    RetrofitClient.fastingSessionApi.endFasting(FastingEndRequest(now))
                    currentFasting = null
                    AnalyticsLogger.logFastingEnded()
                    runCatching {
                        context.stopService(Intent(context, FastingTimerService::class.java))
                        FastingWidgetProvider.updateWidget(
                            context = context, status = "현재 단식 중이 아닙니다", timer = "00:00:00"
                        )
                    }.onFailure { message = "단식은 종료됐지만 알림 갱신에 문제가 발생했습니다." }
                }
                changingHistory++
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                message = when (e.code()) {
                    401 -> "로그인이 만료되었습니다. 다시 로그인해주세요."
                    409 -> "단식 상태가 변경됐어요. 다시 확인해 주세요."
                    in 500..599 -> "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."
                    else -> "단식 상태를 변경하지 못했습니다."
                }
                if (e.code() == 409) isFastingStatusKnown = false
            } catch (_: IOException) {
                isFastingStatusKnown = false
                message = "연결 상태를 확인한 후 단식 상태를 다시 확인해 주세요."
            } catch (_: Exception) {
                isFastingStatusKnown = false
                message = "단식 상태를 다시 확인해 주세요."
            } finally {
                isFastingActionInProgress = false
                onBusy(false)
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        LakeHeader {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 14.dp).heightIn(min = 72.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { LakeBrand() }
                AccountMenu(onLogout, enabled = !isFastingActionInProgress)
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = 152.dp).padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when {
                    isInitialLoading -> CircularProgressIndicator(color = Pine)
                    !isFastingStatusKnown -> Text("단식 상태 확인 필요", fontWeight = FontWeight.Bold)
                    active != null -> {
                        Text("●  단식 중", color = Pine, fontWeight = FontWeight.Bold)
                        ElapsedClock(active.startTime, large = true)
                        Text(startLabel(active.startTime), fontSize = 15.sp)
                    }
                    else -> {
                        Text(if (lastTime != null) "단식 전 · 마지막 식사" else "단식 전",
                            color = Pine, fontWeight = FontWeight.Bold)
                        val headline = when {
                            lastTime != null -> lastTime.display("a h:mm")
                            mealFailed -> "식사 기록 확인 필요"
                            meals == null -> "기록 확인 중"
                            else -> "첫 식사를 기록해 보세요"
                        }
                        Text(headline, modifier = Modifier.padding(vertical = 8.dp),
                            fontSize = if (lastTime != null) 40.sp else 23.sp, lineHeight = 48.sp,
                            textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        if (latest != null && lastTime != null) {
                            val day = if (lastTime.toLocalDate() == LocalDate.now()) "" else lastTime.dayLabel() + " · "
                            Text(day + mealDetail(latest), fontSize = 15.sp, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        if (!isFastingStatusKnown) retryCount++ else toggleFast()
                    },
                    enabled = !isInitialLoading && !isFastingActionInProgress,
                    modifier = Modifier.weight(1.35f).heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(8.dp)
                ) {
                    if (isFastingStatusKnown && !isFastingActionInProgress) {
                        LakeIcon(if (active == null) R.drawable.lake_play else R.drawable.lake_stop, size = 18)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(when {
                        isInitialLoading -> "확인 중…"
                        !isFastingStatusKnown -> "다시 확인"
                        isFastingActionInProgress -> "처리 중…"
                        active != null -> "단식 종료"
                        else -> "단식 시작"
                    }, fontSize = 16.sp)
                }
                FilledTonalButton(
                    onClick = onAddMeal, enabled = !isFastingActionInProgress,
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium, contentPadding = PaddingValues(6.dp)
                ) {
                    LakeIcon(R.drawable.lake_plus, size = 19)
                    Spacer(Modifier.width(4.dp))
                    Text("식사 추가", fontSize = 16.sp)
                }
            }
            if (message.isNotBlank()) Text(message, Modifier.padding(top = 12.dp))
            Row(Modifier.fillMaxWidth().padding(top = 26.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("최근 기록", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text(LocalDateTime.now().display("M월 d일 EEEE"), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            recent.forEach { item ->
                val time = item.at.display(if (item.at.toLocalDate() == LocalDate.now()) "HH:mm" else "M.d HH:mm")
                RecordRow(item.meal, item.title, item.detail, time)
            }
            when {
                mealFailed || historyFailed -> {
                    Text("일부 기록을 불러오지 못했어요.")
                    androidx.compose.material3.TextButton(
                        enabled = !isFastingActionInProgress,
                        onClick = { retryCount++ }
                    ) { Text("다시 시도") }
                }
                recent.isEmpty() && (meals == null || history == null) -> Text("기록을 불러오는 중…")
                recent.isEmpty() -> Text("식사나 단식을 기록하면 여기에 표시돼요.")
            }
        }
    }
}

@Composable
internal fun ElapsedClock(start: String, large: Boolean = false) {
    val at = remember(start) { timestamp(start) }
    fun elapsed() = if (at == null) 0L else Duration.between(at, LocalDateTime.now()).seconds.coerceAtLeast(0L)
    var seconds by remember(start) { mutableStateOf(elapsed()) }
    LaunchedEffect(start) {
        while (true) {
            delay(1000)
            seconds = elapsed()
        }
    }
    BoxWithConstraints {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        val size = if (large) minOf(62f, maxWidth.value / (if (seconds >= 360000) 5.5f else 5f) / scale) else 21f
        Text(if (at == null) "—" else formatElapsedTime(seconds),
            modifier = Modifier.padding(vertical = if (large) 6.dp else 0.dp),
            fontSize = size.sp, lineHeight = (size * 1.22f).sp,
            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

internal fun startLabel(start: String): String {
    val t = timestamp(start) ?: return start
    return (if (t.toLocalDate() == LocalDate.now()) "오늘 " else t.display("M월 d일 ")) +
        t.display("a h:mm") + " 시작"
}

private data class Entry(val at: LocalDateTime, val meal: Boolean, val title: String, val detail: String)

private fun mealDetail(meal: MealResponse) = listOfNotNull(
    mealTypeToKorean(meal.mealType), meal.menu?.takeIf { it.isNotBlank() }
).joinToString(" · ")

private fun recentEntries(
    meals: List<MealResponse>, history: List<FastingSessionResponse>, active: FastingSessionResponse?
): List<Entry> {
    val rows = mutableListOf<Entry>()
    meals.forEach { meal ->
        timestamp(meal.endedAt)?.let { at ->
            val type = mealTypeToKorean(meal.mealType)
            val menu = meal.menu?.takeIf { it.isNotBlank() }
            rows.add(Entry(at, true, menu ?: type, listOfNotNull(
                type.takeIf { menu != null }, meal.memo?.takeIf { it.isNotBlank() }?.take(35)
            ).joinToString(" · ")))
        }
    }
    history.forEach { session ->
        timestamp(session.endTime)?.let { end ->
            val mins = session.durationMinutes
            val duration = when {
                mins == null -> ""
                mins < 1 -> "1분 미만"
                else -> com.github.cjfwls2639.fastingtracker.util.formatDurationMinutes(mins)
            }
            rows.add(Entry(end, false, "단식 종료", duration))
        }
    }
    timestamp(active?.startTime)?.let { rows.add(Entry(it, false, "단식 시작", "진행 중")) }
    return rows.sortedByDescending { it.at }.take(2)
}
