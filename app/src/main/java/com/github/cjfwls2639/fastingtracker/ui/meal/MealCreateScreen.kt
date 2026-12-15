package com.github.cjfwls2639.fastingtracker.ui.meal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.network.MealRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.formatMealDateTime
import com.github.cjfwls2639.fastingtracker.util.mealTypeToKorean
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.launch
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import androidx.activity.compose.BackHandler
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealCreateScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    mealId: Long? = null
){
    val coroutineScope = rememberCoroutineScope()

    var isSaving by remember {
        mutableStateOf(false)
    }

    BackHandler(enabled = isSaving) {
        // 저장 중에는 시스템 뒤로 가기를 차단
    }

    var message by remember {
        mutableStateOf("")
    }

    var mealType by remember{
        mutableStateOf("BREAKFAST")
    }

    var selectedDateTime by remember{
        mutableStateOf(
            LocalDateTime.now()
                .withSecond(0)
                .withNano(0)
        )
    }

    var showDatePicker by remember{
        mutableStateOf(false)
    }

    var showTimePicker by remember{
        mutableStateOf(false)
    }

    var menu by remember{
        mutableStateOf("")
    }

    var memo by remember{
        mutableStateOf("")
    }

    var mealTypeMenuexpanded by remember{
        mutableStateOf(false)
    }

    val isEditing = mealId != null

    var isLoading by remember(mealId) {
        mutableStateOf(isEditing)
    }

    var loadFailed by remember(mealId) {
        mutableStateOf(false)
    }

    LaunchedEffect(mealId) {
        if (mealId != null) {
            try {
                val meal = RetrofitClient.mealApi.getMeal(mealId)

                mealType = meal.mealType
                selectedDateTime = LocalDateTime.parse(meal.endedAt)
                menu = meal.menu.orEmpty()
                memo = meal.memo.orEmpty()

            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                loadFailed = true
                message = "식사 정보를 불러오지 못했습니다."
            } finally {
                isLoading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Button(
            enabled = !isSaving,
            onClick = onBack
        ) {
            Text("뒤로")
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(if (isEditing) "식사 수정" else "식사 추가")

        if (isLoading) {
            Text("식사 정보를 불러오는 중입니다.")
            return@Column
        }

        if (loadFailed) {
            Text(message)
            return@Column
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text("식사 종류")

        Box{
            Button(
                enabled = !isSaving,
                onClick = {
                    mealTypeMenuexpanded = true
                }
            ) {
                Text(mealTypeToKorean(mealType))
            }
            DropdownMenu(
                expanded = mealTypeMenuexpanded,
                onDismissRequest = {
                    mealTypeMenuexpanded = false
                }
            ) {
                val mealTypes = listOf(
                    "BREAKFAST",
                    "LUNCH",
                    "DINNER",
                    "SNACK",
                    "OTHER"
                )

                mealTypes.forEach {type ->
                    DropdownMenuItem(
                        text = {
                            Text(mealTypeToKorean(type))
                        },
                        onClick = {
                            mealType = type
                            mealTypeMenuexpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            enabled = !isSaving,
            onClick = {
                showDatePicker = true
            }
        ) { Text(
            formatMealDateTime(selectedDateTime.toString())
        )
        }

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            enabled = !isSaving,
            value = menu,
            onValueChange = {
                menu = it
            },
            label = {
                Text("메뉴")
            }
        )

        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            enabled = !isSaving,
            value = memo,
            onValueChange = {
                memo = it
            },
            label = {
                Text("메모")
            }
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            enabled = !isSaving,
            onClick = {
                if (isSaving) return@Button

                isSaving = true
                message = ""

                coroutineScope.launch {
                    try {
                        val request = MealRequest(
                            mealType = mealType,
                            endedAt = selectedDateTime.toString(),
                            menu = menu.ifBlank { null },
                            memo = memo.ifBlank { null }
                        )

                        if (mealId == null) {
                            RetrofitClient.mealApi.createMeal(request)
                            AnalyticsLogger.logMealCreated()
                        } else {
                            RetrofitClient.mealApi.updateMeal(
                                mealId,
                                request
                            )
                        }

                        onSaved()

                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        message = if (isEditing) {
                            "식사 수정에 실패했습니다."
                        } else {
                            "식사 추가에 실패했습니다."
                        }
                    } finally {
                        isSaving = false
                    }
                }
            }
        ) {
            Text(
                when {
                    isSaving -> "저장 중..."
                    isEditing -> "수정 완료"
                    else -> "식사 기록 저장"
                }
            )

            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text("저장 중...")
            } else {
                Text("식사 기록 저장")
            }
        }

        if(message.isNotBlank()){
            Spacer(modifier = Modifier.height(16.dp))

            Text(message)
        }
    }

    if(showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDateTime
                .toLocalDate()
                .atStartOfDay(java.time.ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        )

        DatePickerDialog(
            onDismissRequest = {
                showDatePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis =
                            datePickerState.selectedDateMillis

                        if (selectedMillis != null){
                            val selectedDate =
                                Instant.ofEpochMilli(selectedMillis)
                                    .atZone(java.time.ZoneOffset.UTC)
                                    .toLocalDate()

                            selectedDateTime =
                                selectedDateTime
                                    .withYear(selectedDate.year)
                                    .withMonth(selectedDate.monthValue)
                                    .withDayOfMonth(selectedDate.dayOfMonth)

                            showDatePicker = false
                            showTimePicker = true
                        }
                    }
                ) {
                    Text("확인")
                }
            }
        ) {
            DatePicker(
                state = datePickerState
            )
        }
    }

    if(showTimePicker){
        val timePickerState = rememberTimePickerState(
            initialHour = selectedDateTime.hour,
            initialMinute = selectedDateTime.minute
        )

        AlertDialog(
            onDismissRequest = {
                showTimePicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedDateTime =
                            selectedDateTime
                                .withHour(timePickerState.hour)
                                .withMinute(timePickerState.minute)
                                .withSecond(0)
                                .withNano(0)

                        showTimePicker = false
                    }
                ) {
                    Text("확인")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showTimePicker = false
                    }
                ) {
                    Text("취소")
                }
            },
            text = {
                TimePicker(
                    state = timePickerState
                )
            }
        )
    }

}