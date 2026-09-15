package com.github.cjfwls2639.fastingtracker.ui.meal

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
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatMealDateTime
import com.github.cjfwls2639.fastingtracker.util.mealTypeToKorean

@Composable
fun MealListScreen(
    onCreateClick: () -> Unit,
    onBack: () -> Unit
){
    var message by remember {
        mutableStateOf("")
    }

    var meals by remember {
        mutableStateOf<List<MealResponse>>(emptyList())
    }
    LaunchedEffect(Unit) {
        try {
            meals = RetrofitClient.mealApi.getMeals()
        } catch (e: Exception) {
            message = "식사 조회 실패: ${e.message}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("식사 기록")

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onCreateClick
        ) {
            Text("식사 추가")
        }

        Button(
            onClick = onBack
        ) {
            Text("홈으로")
        }

        Spacer(modifier = Modifier.height(16.dp))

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
            items(meals){ meal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 4.dp
                    )
                ){
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = mealTypeToKorean(meal.mealType),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = formatMealDateTime(meal.endedAt),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = meal.menu ?: "메뉴 기록 없음",
                            style = MaterialTheme.typography.bodyLarge
                        )

                        if(!meal.memo.isNullOrBlank()){

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = meal.memo,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}