package com.github.cjfwls2639.fastingtracker.ui.fasting

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.ui.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatDurationMinutes
import com.github.cjfwls2639.fastingtracker.util.formatMealDateTime
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch

@Composable
internal fun FastingHistoryScreen(
    flow: FastingFlow,
    onLogout: () -> Unit
) {
    var sessions by remember {
        mutableStateOf<List<FastingSessionResponse>>(emptyList())
    }

    var message by remember {
        mutableStateOf("")
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var retryCount by remember {
        mutableIntStateOf(0)
    }

    val coroutineScope = rememberCoroutineScope()

    var sessionToDelete by remember {
        mutableStateOf<FastingSessionResponse?>(null)
    }

    var sessionToEdit by remember {
        mutableStateOf<FastingSessionResponse?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    var deleteError by remember {
        mutableStateOf("")
    }

    LaunchedEffect(retryCount) {
        isLoading = true
        message = ""

        try {
            sessions =
                RetrofitClient.fastingSessionApi.getFastingSessions()

        } catch (e: CancellationException) {
            throw e

        } catch (e: HttpException) {
            message = when (e.code()) {
                401 ->
                    "로그인이 만료되었습니다. 다시 로그인해주세요."

                in 500..599 ->
                    "서버에 문제가 발생했습니다."

                else ->
                    "단식 기록을 불러오지 못했습니다."
            }

        } catch (e: IOException) {
            message =
                "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

        } catch (e: Exception) {
            message =
                "단식 기록 조회 중 문제가 발생했습니다."

        } finally {
            isLoading = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 84.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("단식 기록", Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            AccountMenu(onLogout, enabled = !isDeleting && !flow.busy)
        }
        when {
            isLoading -> {
                CircularProgressIndicator()

                Spacer(modifier = Modifier.height(8.dp))

                Text("단식 기록을 불러오는 중...")

                return@Column
            }

            message.isNotBlank() -> {
                Text(message)

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        isLoading = true
                        retryCount++
                    }
                ) {
                    Text("다시 시도")
                }

                return@Column
            }

            sessions.isEmpty() -> {
                Text("아직 등록된 단식 기록이 없습니다.")

                return@Column
            }
        }

        val current = sessions.firstOrNull { it.endTime == null }
        val days = remember(sessions) {
            sessions.filter { it.endTime != null }.sortedByDescending { it.endTime }
                .groupBy { timestamp(it.endTime)?.toLocalDate() }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 20.dp)) {
            if (sessions.isEmpty()) {
                item { Text("아직 등록된 단식 기록이 없습니다.") }
            }
            if (current != null) {
                item {
                    androidx.compose.material3.Surface(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            LakeIcon(R.drawable.lake_watch, size = 25)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                ElapsedClock(current.startTime)
                                Text(startLabel(current.startTime), style = MaterialTheme.typography.bodyMedium)
                            }
                            Text("● 진행 중", color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            days.forEach { (date, records) ->
                item { DayHeading(date?.atStartOfDay()?.dayLabel() ?: "날짜 미상") }
                items(records, key = { it.id }) { session ->
                    val start = timestamp(session.startTime)
                    val end = timestamp(session.endTime)
                    val duration = session.durationMinutes
                    val interval = when {
                        start == null || end == null -> session.startTime + " – " + session.endTime
                        start.toLocalDate() == end.toLocalDate() ->
                            start.display("HH:mm") + " – " + end.display("HH:mm")
                        else -> start.display("M.d HH:mm") + " – " + end.display("M.d HH:mm")
                    }
                    RecordRow(
                        meal = false,
                        title = when {
                            duration == null -> "종료된 단식"
                            duration < 1 -> "1분 미만"
                            else -> formatDurationMinutes(duration)
                        },
                        subtitle = interval, enabled = !isDeleting,
                        edit = { sessionToEdit = session },
                        delete = { sessionToDelete = session; deleteError = "" }
                    )
                }
            }
        }
        Button(
            onClick = { flow.toggle(current) },
            enabled = !flow.busy && !isDeleting,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            LakeIcon(if (current == null) R.drawable.lake_play else R.drawable.lake_stop, size = 18)
            Spacer(Modifier.width(6.dp))
            Text(if (current == null) "지금 단식 시작" else "단식 종료", fontSize = 16.sp)
        }
    }
    sessionToEdit?.let { selected ->
        FastingEditDialog(
            session = selected,
            onDismiss = {
                sessionToEdit = null
            },
            onSaved = { updated ->
                sessions = sessions.map {
                    if (it.id == updated.id) {
                        updated
                    } else {
                        it
                    }
                }

                sessionToEdit = null
            }
        )
    }

    val selectedSession = sessionToDelete

    if (selectedSession != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) {
                    sessionToDelete = null
                }
            },
            title = {
                Text("단식 기록을 삭제할까요?")
            },
            text = {
                Column {
                    Text(
                        formatMealDateTime(
                            selectedSession.startTime
                        )
                    )

                    Text("삭제한 기록은 복구할 수 없습니다.")

                    if (deleteError.isNotBlank()) {
                        Text(deleteError)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        sessionToDelete = null
                    }
                ) {
                    Text("취소")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = delete@{
                        if (isDeleting) return@delete

                        isDeleting = true
                        deleteError = ""

                        coroutineScope.launch {
                            try {
                                val response =
                                    RetrofitClient.fastingSessionApi
                                        .deleteFastingSession(
                                            selectedSession.id.toLong()
                                        )

                                if (response.isSuccessful) {
                                    sessions = sessions.filterNot {
                                        it.id == selectedSession.id
                                    }

                                    sessionToDelete = null

                                } else {
                                    response.errorBody()?.close()

                                    deleteError = when (response.code()) {
                                        401 -> "로그인이 만료되었습니다."
                                        404 -> "단식 기록을 찾을 수 없습니다."
                                        409 -> "진행 중인 단식은 삭제할 수 없습니다."
                                        else -> "삭제에 실패했습니다."
                                    }
                                }

                            } catch (e: IOException) {
                                deleteError = "서버에 연결할 수 없습니다."
                            } finally {
                                isDeleting = false
                            }
                        }
                    }
                ) {
                    Text(
                        if (isDeleting) "삭제 중..." else "삭제"
                    )
                }
            }
        )
    }
}