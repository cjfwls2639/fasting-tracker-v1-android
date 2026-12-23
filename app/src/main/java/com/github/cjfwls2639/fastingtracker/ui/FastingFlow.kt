package com.github.cjfwls2639.fastingtracker.ui

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import com.github.cjfwls2639.fastingtracker.network.FastingEndRequest
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.FastingStartRequest
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.service.FastingTimerService
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import retrofit2.HttpException

// The signed-in navigation graph owns one instance. Nothing is shared across accounts.
internal class FastingFlow(
    private val context: Context,
    private val scope: CoroutineScope,
    private val goHome: () -> Unit,
    private val addAfterEnd: () -> Unit
) {
    var busy by mutableStateOf(false)
        private set
    var revision by mutableIntStateOf(0)
        private set
    var offer by mutableStateOf<MealResponse?>(null)
        private set
    var ending by mutableStateOf<FastingSessionResponse?>(null)
        private set

    private fun notice(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    fun dismiss() {
        if (!busy) {
            offer = null
            ending = null
        }
    }

    private fun runOnce(afterMeal: Boolean = false, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val detail = when ((e as? HttpException)?.code()) {
                    401 -> "로그인이 만료됐어요. 다시 로그인해 주세요."
                    409 -> "단식 상태가 바뀌었어요. 현재 기록을 확인해 주세요."
                    400, 422 -> "단식 시작·종료 시각을 확인해 주세요."
                    else -> "단식 상태를 확인하지 못했어요. 연결과 기록을 확인해 주세요."
                }
                notice(if (afterMeal) "식사는 저장됐어요. $detail" else detail)
                revision++
            } finally {
                busy = false
            }
        }
    }

    // 오늘 마지막 식사 이후에 다른 단식이 없어야 그 시각부터 시작할 수 있다.
    private suspend fun eligibleTime(
        saved: MealResponse,
        sessions: List<FastingSessionResponse>
    ): LocalDateTime? {
        val at = timestamp(saved.endedAt) ?: return null
        val now = LocalDateTime.now()
        if (at.toLocalDate() != now.toLocalDate() || at > now) return null
        for (session in sessions) {
            val end = timestamp(session.endTime) ?: return null
            if (end > at) return null
        }
        val meals = RetrofitClient.mealApi.getMeals()
        if (meals.none { it.id == saved.id && timestamp(it.endedAt) == at }) return null
        for (meal in meals) {
            val end = timestamp(meal.endedAt) ?: return null
            if (end > at) return null
        }
        return at
    }

    fun mealCreated(saved: MealResponse) {
        runOnce(afterMeal = true) {
            val sessions = RetrofitClient.fastingSessionApi.getFastingSessions()
            val active = sessions.firstOrNull { it.endTime == null }
            val startedAt = timestamp(active?.startTime)
            val ateAt = timestamp(saved.endedAt)
            // 과거 식사를 입력할 수도 있으므로 식사를 저장해도 단식을 자동 종료하지 않는다.
            when {
                startedAt != null && ateAt != null && ateAt >= startedAt ->
                    notice("식사를 저장했어요. 단식은 계속 진행 중이에요.")
                eligibleTime(saved, sessions) != null -> offer = saved
                else -> notice("식사를 저장했어요.")
            }
        }
    }

    fun toggle(active: FastingSessionResponse?) {
        if (busy || offer != null || ending != null) return
        if (active == null) runOnce { start(LocalDateTime.now().withNano(0)) }
        else ending = active
    }

    fun startAfterMeal() {
        val meal = offer ?: return
        if (busy) return
        offer = null
        runOnce(afterMeal = true) {
            // 확인 창이 열린 동안 기록이 바뀌었을 수 있어 다시 조회한다.
            val sessions = RetrofitClient.fastingSessionApi.getFastingSessions()
            val at = eligibleTime(meal, sessions)
            if (at == null) {
                notice("식사는 저장됐어요. 기록이 바뀌어 단식을 시작하지 않았어요.")
                revision++
            } else start(at)
        }
    }

    private suspend fun start(at: LocalDateTime) {
        val started = RetrofitClient.fastingSessionApi.startFasting(FastingStartRequest(at.toString()))
        runCatching { AnalyticsLogger.logFastingStarted() }
        runCatching {
            val intent = Intent(context, FastingTimerService::class.java).apply {
                putExtra(FastingTimerService.EXTRA_START_TIME, started.startTime)
            }
            ContextCompat.startForegroundService(context, intent)
        }.onFailure { notice("단식은 시작됐지만 알림을 시작하지 못했어요.") }
        revision++
        goHome()
    }

    fun confirmEnd(addMeal: Boolean) {
        val expected = ending ?: return
        if (busy) return
        ending = null
        runOnce {
            val api = RetrofitClient.fastingSessionApi
            val current = api.getCurrentFasting()
            if (current.id != expected.id || current.startTime != expected.startTime) {
                revision++
                notice("진행 중인 단식이 바뀌었어요. 다시 확인해 주세요.")
                return@runOnce
            }
            val now = LocalDateTime.now().withNano(0)
            if (timestamp(current.startTime)?.isBefore(now) != true) {
                notice("시작 시각보다 늦게 종료해 주세요.")
                return@runOnce
            }
            api.endFasting(FastingEndRequest(now.toString()))
            runCatching { AnalyticsLogger.logFastingEnded() }
            if (!FastingTimerService.reset(context, "현재 단식 중이 아닙니다")) {
                notice("단식은 종료됐지만 알림 갱신에 문제가 발생했어요.")
            }
            revision++
            if (addMeal) addAfterEnd() else notice("단식을 종료했어요.")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FastingSheet(flow: FastingFlow) {
    val meal = flow.offer
    val session = flow.ending
    if (meal == null && session == null) return
    ModalBottomSheet(
        onDismissRequest = flow::dismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val action = Modifier.fillMaxWidth().heightIn(min = 54.dp)
            val shape = MaterialTheme.shapes.medium
            if (meal != null) {
                val label = timestamp(meal.endedAt)?.display("HH:mm") ?: meal.endedAt
                Text("식사 저장 완료", color = MaterialTheme.colorScheme.primary)
                Text("이어서 단식할까요?", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text("${label}에 식사를 마친 것으로 기록했어요. 이 시각부터 단식 시간을 계산할 수 있어요.")
                Button(onClick = flow::startAfterMeal, modifier = action, shape = shape) {
                    Text("${label}부터 단식 시작")
                }
                TextButton(onClick = flow::dismiss, modifier = action) { Text("식사만 기록") }
            } else if (session != null) {
                Text("단식을 마칠까요?", style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
                Text(startLabel(session.startTime))
                ElapsedClock(session.startTime)
                Button(onClick = { flow.confirmEnd(false) }, modifier = action, shape = shape) {
                    Text("단식만 종료")
                }
                FilledTonalButton(onClick = { flow.confirmEnd(true) }, modifier = action, shape = shape) {
                    Text("종료 후 식사 추가")
                }
                TextButton(onClick = flow::dismiss, modifier = action) { Text("계속 단식") }
            }
        }
    }
}
