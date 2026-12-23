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
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatElapsedTime
import java.time.Duration
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import com.github.cjfwls2639.fastingtracker.ui.fasting.FastingEditDialog
import retrofit2.HttpException
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import com.github.cjfwls2639.fastingtracker.service.FastingTimerService
import androidx.compose.material3.CircularProgressIndicator
import java.io.IOException
import kotlinx.coroutines.CancellationException

@Composable
internal fun HomeScreen(
    onAddMeal: () -> Unit,
    flow: FastingFlow,
    onEditMeal: (Long) -> Unit,
    onLogout: () -> Unit
) {
    var editing by remember { mutableStateOf<FastingSessionResponse?>(null) }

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

    val isFastingActionInProgress = flow.busy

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

                // 서버가 진행 중인 단식이 없다고 확인한 경우에만 기존 알림을 정리한다.
                409 -> {
                    FastingTimerService.reset(context, "현재 단식 중이 아닙니다")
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
    LaunchedEffect(retryCount) {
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
    val recent = remember(meals, history) {
        recentEntries(meals.orEmpty(), history.orEmpty())
    }

    editing?.let { selected ->
        FastingEditDialog(
            session = selected,
            onDismiss = { editing = null },
            onSaved = { updated ->
                history = history?.map { if (it.id == updated.id) updated else it }
                editing = null
            }
        )
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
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
                            Text("단식 전",
                                color = Pine, fontWeight = FontWeight.Bold)
                            val headline = when {
                                lastTime != null -> lastTime.display("HH:mm")
                                mealFailed -> "식사 기록 확인 필요"
                                meals == null -> "기록 확인 중"
                                else -> "첫 식사를 기록해 보세요"
                            }
                            Text(headline, modifier = Modifier.padding(vertical = 8.dp),
                                fontSize = if (lastTime != null) 40.sp else 23.sp, lineHeight = 48.sp,
                                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                            if (latest != null && lastTime != null) {
                                val day = if (lastTime.toLocalDate() == LocalDate.now()) "" else lastTime.dayLabel() + " · "
                                Text("마지막 식사 · " + day + mealDetail(latest), fontSize = 15.sp, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                if (message.isNotBlank()) Text(message, Modifier.padding(top = 12.dp))
                Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("최근 기록", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(if (recent.isEmpty()) "" else "눌러서 수정", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                recent.forEach { item ->
                    val time = item.at.display(if (item.at.toLocalDate() == LocalDate.now()) "HH:mm" else "M.d HH:mm")
                    RecordRow(item.meal, item.title, item.detail, time,
                        enabled = !isFastingActionInProgress,
                        edit = {
                            if (item.meal) onEditMeal(item.id)
                            else editing = history?.firstOrNull { it.id == item.id && it.endTime != null }
                        }
                    )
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
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    if (!isFastingStatusKnown) retryCount++ else flow.toggle(active)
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
                    else -> "지금 단식 시작"
                }, fontSize = 15.sp)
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

private data class Entry(val id: Long, val at: LocalDateTime, val meal: Boolean, val title: String, val detail: String)

private fun mealDetail(meal: MealResponse) = listOfNotNull(
    mealTypeToKorean(meal.mealType), meal.menu?.takeIf { it.isNotBlank() }
).joinToString(" · ")

private fun recentEntries(
    meals: List<MealResponse>, history: List<FastingSessionResponse>
): List<Entry> {
    val rows = mutableListOf<Entry>()
    meals.forEach { meal ->
        timestamp(meal.endedAt)?.let { at ->
            val type = mealTypeToKorean(meal.mealType)
            val menu = meal.menu?.takeIf { it.isNotBlank() }
            rows.add(Entry(meal.id, at, true, menu ?: type, listOfNotNull(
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
            val start = timestamp(session.startTime)
            val interval = when {
                start == null -> "단식 종료"
                start.toLocalDate() == end.toLocalDate() -> start.display("HH:mm") + " – " + end.display("HH:mm")
                else -> start.display("M.d HH:mm") + " – " + end.display("M.d HH:mm")
            }
            rows.add(Entry(session.id, end, false, duration.ifBlank { "종료된 단식" }, interval))
        }
    }
    return rows.sortedByDescending { it.at }.take(6)
}
