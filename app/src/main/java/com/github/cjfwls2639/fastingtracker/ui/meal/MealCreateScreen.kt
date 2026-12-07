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
import java.time.ZoneId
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
    onBack: () -> Unit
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

        Text("식사 추가")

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
                if (!isSaving) {
                    isSaving = true
                    message = ""

                    coroutineScope.launch {
                        try {
                            RetrofitClient.mealApi.createMeal(
                                MealRequest(
                                    mealType = mealType,
                                    endedAt = selectedDateTime.toString(),
                                    menu = menu.ifBlank { null },
                                    memo = memo.ifBlank { null }
                                )
                            )

                        } catch (e: CancellationException) {
                            throw e

                        } catch (e: HttpException) {
                            message = when (e.code()) {
                                400 ->
                                    "입력한 식사 정보를 확인해주세요."

                                401 ->
                                    "로그인이 만료되었습니다. 다시 로그인해주세요."

                                in 500..599 ->
                                    "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."

                                else ->
                                    "식사 기록을 저장하지 못했습니다."
                            }

                            return@launch

                        } catch (e: IOException) {
                            message =
                                "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

                            return@launch

                        } catch (e: Exception) {
                            message =
                                "식사 기록 저장 중 문제가 발생했습니다."

                            return@launch

                        } finally {
                            isSaving = false
                        }

                        runCatching {
                            AnalyticsLogger.logMealCreated()
                        }

                        onSaved()
                    }
                }
            }
        ) {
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
        val datePickerState = rememberDatePickerState()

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
                                    .atZone(ZoneId.systemDefault())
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