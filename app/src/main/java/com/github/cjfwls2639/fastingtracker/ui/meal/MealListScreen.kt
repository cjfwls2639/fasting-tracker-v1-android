package com.github.cjfwls2639.fastingtracker.ui.meal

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
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatMealDateTime
import com.github.cjfwls2639.fastingtracker.util.mealTypeToKorean
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch

@Composable
fun MealListScreen(
    onCreateClick: () -> Unit,
    onEditClick: (Long) -> Unit
) {
    var message by remember {
        mutableStateOf("")
    }

    var meals by remember {
        mutableStateOf<List<MealResponse>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    var retryCount by remember {
        mutableIntStateOf(0)
    }

    val coroutineScope = rememberCoroutineScope()

    var mealToDelete by remember {
        mutableStateOf<MealResponse?>(null)
    }

    var isDeleting by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(retryCount) {
        isLoading = true
        message = ""

        try {
            meals = RetrofitClient.mealApi.getMeals()

        } catch (e: CancellationException) {
            throw e

        } catch (e: HttpException) {
            message = when (e.code()) {
                401 ->
                    "로그인이 만료되었습니다. 다시 로그인해주세요."

                in 500..599 ->
                    "서버에 문제가 발생했습니다."

                else ->
                    "식사 기록을 불러오지 못했습니다."
            }

        } catch (e: IOException) {
            message =
                "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

        } catch (e: Exception) {
            message =
                "식사 기록 조회 중 문제가 발생했습니다."

        } finally {
            isLoading = false
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 84.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("식사 기록", Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).fillMaxWidth()) contents@{
            when {
                isLoading -> {
                    CircularProgressIndicator()

                    Spacer(modifier = Modifier.height(8.dp))

                    Text("식사 기록을 불러오는 중...")

                    return@contents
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

                    return@contents
                }

                meals.isEmpty() -> {
                    Text("아직 등록된 식사 기록이 없습니다.")

                    return@contents
                }
            }

            val days = remember(meals) {
                meals.sortedByDescending { it.endedAt }.groupBy { timestamp(it.endedAt)?.toLocalDate() }
            }
            LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 20.dp)) {
                days.forEach { (date, records) ->
                    item { DayHeading(date?.atStartOfDay()?.dayLabel() ?: "날짜 미상") }
                    items(records, key = { it.id }) { meal ->
                        val type = mealTypeToKorean(meal.mealType)
                        val menu = meal.menu?.takeIf { it.isNotBlank() }
                        RecordRow(
                            meal = true,
                            title = menu ?: type,
                            subtitle = listOfNotNull(
                                type.takeIf { menu != null }, meal.memo?.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            time = timestamp(meal.endedAt)?.display("HH:mm").orEmpty(),
                            enabled = !isDeleting,
                            edit = { onEditClick(meal.id) },
                            delete = { mealToDelete = meal }
                        )
                    }
                }
            }
        }
        Button(
            onClick = onCreateClick, enabled = !isDeleting,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            LakeIcon(R.drawable.lake_plus, size = 20)
            Spacer(Modifier.width(6.dp))
            Text("식사 추가", fontSize = 16.sp)
        }
    }
    val selectedMeal = mealToDelete
    if (selectedMeal != null) {
        AlertDialog(
            onDismissRequest = { mealToDelete = null },
            title = { Text("식사 기록을 삭제할까요?") },
            text = {
                Text(formatMealDateTime(selectedMeal.endedAt))
            },
            dismissButton = {
                TextButton(onClick = { mealToDelete = null }) {
                    Text("취소")
                }
            },

            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = delete@{
                        if (isDeleting) return@delete

                        mealToDelete = null
                        isDeleting = true
                        message = ""

                        coroutineScope.launch {
                            try {
                                val response = RetrofitClient.mealApi.deleteMeal(selectedMeal.id)
                                if (response.isSuccessful) {
                                    meals = meals.filterNot { it.id == selectedMeal.id }
                                } else {
                                    response.errorBody()?.close()
                                    message = "식사 기록을 삭제하지 못했어요."
                                }
                            } catch (_: IOException) {
                                message = "서버에 연결할 수 없어요. 다시 시도해 주세요."
                            } finally {
                                isDeleting = false
                            }
                        }
                    }
                ) {
                    Text("삭제")
                }
            }
        )
    }
}