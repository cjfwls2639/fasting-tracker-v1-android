package com.github.cjfwls2639.fastingtracker.ui.fasting

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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

@Composable
fun FastingHistoryScreen(
    onBack: () -> Unit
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Button(
            onClick = onBack
        ) {
            Text("홈으로")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "단식 기록",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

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

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sessions) { session ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 4.dp
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = formatMealDateTime(session.startTime),
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "시작: ${
                                formatMealDateTime(session.startTime)
                            }"
                        )

                        Text(
                            text = if (session.endTime != null){
                                "종료: ${
                                    formatMealDateTime(session.endTime)
                                }"
                            } else {
                                "종료: 진행 중"
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (session.durationMinutes != null){
                                "총 단식 시간: ${
                                    formatDurationMinutes(
                                        session.durationMinutes
                                    )
                                }"
                            } else {
                                "현재 진행 중인 단식"
                            }
                        )
                    }
                }
            }
        }
    }
}