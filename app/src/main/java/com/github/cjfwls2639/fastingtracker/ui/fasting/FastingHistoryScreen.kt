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

    LaunchedEffect(Unit) {
        try {
            sessions = RetrofitClient.fastingSessionApi.getFastingSessions()
        } catch (e: Exception){
            message = "단식 기록 조회 실패: ${e.message}"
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

        if (message.isNotBlank()){
            Spacer(modifier = Modifier.height(16.dp))
            Text(message)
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