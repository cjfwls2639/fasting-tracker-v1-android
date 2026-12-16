package com.github.cjfwls2639.fastingtracker.ui.fasting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.FastingUpdateRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

private val dateFormat = DateTimeFormatter.ofPattern("yyyy.MM.dd")
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm:ss")
private val serverZone = ZoneId.of("Asia/Seoul")

private fun parseSessionTime(value: String?): LocalDateTime? {
    if (value == null) return null
    return try {
        LocalDateTime.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }
}

@Composable
fun FastingEditDialog(
    session: FastingSessionResponse,
    onDismiss: () -> Unit,
    onSaved: (FastingSessionResponse) -> Unit
) {
    val originalStart = remember(session.startTime) { parseSessionTime(session.startTime) }
    val originalEnd = remember(session.endTime) { parseSessionTime(session.endTime) }

    if (originalStart == null || originalEnd == null) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("단식 기록을 열 수 없어요") },
            text = { Text("기록 목록을 다시 열고 시작·종료 시각을 확인해 주세요.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
        )
        return
    }

    // 저장 전에는 원본 목록을 그대로 두고, 이 창 안에서만 시간을 바꾼다.
    var start by remember(
        session.id,
        originalStart
    ) { mutableStateOf<LocalDateTime>(originalStart) }
    var end by remember(session.id, originalEnd) { mutableStateOf<LocalDateTime>(originalEnd) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val validOrder = end.isAfter(start)
    val changed = start != originalStart || end != originalEnd

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("단식 기록 수정") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FastingTimeField("시작", start, !saving) {
                    start = it
                    error = null
                }
                FastingTimeField("종료", end, !saving) {
                    end = it
                    error = null
                }

                if (validOrder) {
                    val minutes = Duration.between(start, end).toMinutes()
                    val total = if (minutes == 0L) "1분 미만"
                    else "${minutes / 60}시간 ${minutes % 60}분"
                    Text("총 단식 시간  $total", style = MaterialTheme.typography.titleMedium)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                } else {
                    Text(
                        "종료 시각은 시작 시각보다 늦어야 해요.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !saving, onClick = onDismiss) { Text("취소") }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && validOrder && changed,
                onClick = save@{
                    if (saving) return@save
                    // 백엔드와 같은 한국 시각 기준으로 검사한다.
                    if (end.isAfter(LocalDateTime.now(serverZone))) {
                        error = "미래 시각으로는 저장할 수 없어요."
                        return@save
                    }
                    val request = FastingUpdateRequest(
                        startTime = start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        endTime = end.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    )
                    saving = true
                    error = null
                    scope.launch {
                        try {
                            val updated = RetrofitClient.fastingSessionApi
                                .updateFastingSession(session.id.toLong(), request)
                            // 서버가 다시 계산한 durationMinutes까지 목록에 반영한다.
                            onSaved(updated)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: HttpException) {
                            e.response()?.errorBody()?.close()
                            error = when (e.code()) {
                                400 -> "시작·종료 시각과 미래 시각 여부를 확인해 주세요."
                                401 -> "로그인이 만료됐어요. 다시 로그인해 주세요."
                                404 -> "기록을 찾을 수 없어요. 목록을 다시 열어 주세요."
                                409 -> "다른 단식과 겹치거나 진행 중인 단식이에요."
                                else -> "저장에 실패했어요. (HTTP ${e.code()})"
                            }
                        } catch (_: IOException) {
                            error = "저장 결과를 확인할 수 없어요. 연결 후 목록을 다시 확인해 주세요."
                        } catch (_: Exception) {
                            error = "응답을 처리하지 못했어요. 목록을 다시 확인해 주세요."
                        } finally {
                            saving = false
                        }
                    }
                }
            ) { Text(if (saving) "저장 중…" else "저장") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FastingTimeField(
    label: String,
    value: LocalDateTime,
    enabled: Boolean,
    onChange: (LocalDateTime) -> Unit
) {
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }

    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                modifier = Modifier.weight(1.2f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                enabled = enabled,
                onClick = { pickingDate = true }
            ) { Text(value.format(dateFormat)) }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                enabled = enabled,
                onClick = { pickingTime = true }
            ) { Text(value.format(timeFormat)) }
        }
    }

    if (pickingDate) {
        // DatePicker의 날짜는 UTC 자정의 epoch 밀리초로 표현된다.
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = value.toLocalDate()
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            dismissButton = {
                TextButton(onClick = { pickingDate = false }) { Text("취소") }
            },
            confirmButton = {
                TextButton(
                    enabled = picker.selectedDateMillis != null,
                    onClick = {
                        picker.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC).toLocalDate()
                            onChange(date.atTime(value.toLocalTime()))
                            pickingDate = false
                        }
                    }
                ) { Text("확인") }
            }
        ) { DatePicker(state = picker) }
    }

    if (pickingTime) {
        val picker = rememberTimePickerState(
            initialHour = value.hour,
            initialMinute = value.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("$label 시각") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    TimeInput(state = picker)
                    Text("시·분을 바꾸면 초는 00으로 저장돼요.")
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingTime = false }) { Text("취소") }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (picker.hour != value.hour || picker.minute != value.minute) {
                        onChange(value.toLocalDate().atTime(picker.hour, picker.minute))
                    }
                    pickingTime = false
                }) { Text("확인") }
            }
        )
    }
}