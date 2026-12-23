package com.github.cjfwls2639.fastingtracker.ui.meal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.ui.LakeIcon
import com.github.cjfwls2639.fastingtracker.ui.display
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
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.util.mealTypeToKorean
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.launch
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import androidx.activity.compose.BackHandler
import androidx.compose.material3.CircularProgressIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealCreateScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit,
    mealId: Long? = null,
    onCreated: ((MealResponse) -> Unit)? = null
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

    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = 22.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !isSaving) {
                LakeIcon(R.drawable.lake_back, "뒤로")
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(if (isEditing) "식사 수정" else "식사 추가",
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(48.dp))
        }
        if (isLoading || loadFailed) {
            Text(if (isLoading) "식사 정보를 불러오는 중입니다." else message)
            return@Column
        }
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            FieldTitle("식사 종류")
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK", "OTHER").forEach { type ->
                    val chosen = type == mealType
                    val colors = MaterialTheme.colorScheme
                    Button(
                        modifier = Modifier.semantics { selected = chosen }.widthIn(min = 57.dp).heightIn(min = 48.dp),
                        enabled = !isSaving,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (chosen) colors.primary else colors.surfaceVariant,
                            contentColor = if (chosen) colors.onPrimary else colors.onSurfaceVariant
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        onClick = { mealType = type }
                    ) { Text(mealTypeToKorean(type)) }
                }
            }
            FieldTitle("식사 종료 시각")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    enabled = !isSaving, onClick = { showDatePicker = true },
                    modifier = Modifier.weight(1.8f).heightIn(min = 56.dp),
                    contentPadding = PaddingValues(6.dp), shape = MaterialTheme.shapes.small
                ) {
                    Text(selectedDateTime.display("yyyy년 M월 d일"), fontSize = 15.sp)
                    LakeIcon(R.drawable.lake_down, "날짜 선택", 18)
                }
                OutlinedButton(
                    enabled = !isSaving, onClick = { showTimePicker = true },
                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                    contentPadding = PaddingValues(6.dp), shape = MaterialTheme.shapes.small
                ) {
                    Text(selectedDateTime.display("HH:mm"), fontSize = 16.sp)
                    LakeIcon(R.drawable.lake_down, "시간 선택", 18)
                }
            }
            FieldTitle("메뉴 (최대 100자)")
            OutlinedTextField(
                enabled = !isSaving, value = menu, onValueChange = { menu = it },
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                placeholder = { Text("무엇을 드셨나요?") }
            )
            FieldTitle("메모 (최대 200자)")
            OutlinedTextField(
                enabled = !isSaving, value = memo, onValueChange = { memo = it },
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small,
                minLines = 4, placeholder = { Text("기억할 내용을 적어 보세요") }
            )
            Spacer(Modifier.height(12.dp))
        }
        if (message.isNotBlank()) {
            Text(message, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = !isSaving,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            onClick = {
                if (isSaving) return@Button
                if (selectedDateTime.isAfter(LocalDateTime.now())) {
                    message = "식사 종료 시각은 현재보다 늦을 수 없어요."
                    return@Button
                }

                val inputError = mealTextError(menu, memo)
                if (inputError != null) {
                    message = inputError
                    return@Button
                }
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
                            val saved = RetrofitClient.mealApi.createMeal(request)
                            runCatching { AnalyticsLogger.logMealCreated() }
                            if (onCreated == null) onSaved() else onCreated(saved)
                        } else {
                            RetrofitClient.mealApi.updateMeal(mealId, request)
                            onSaved()
                        }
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
            if (isSaving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(when {
                isSaving -> "저장 중..."
                isEditing -> "수정 완료"
                else -> "식사 기록 저장"
            }, fontSize = 16.sp)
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

@Composable
private fun FieldTitle(label: String) {
    Text(label, Modifier.padding(top = 26.dp, bottom = 12.dp),
        fontWeight = FontWeight.Bold, fontSize = 16.sp)
}
