package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.GoogleLinkRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

@Composable
internal fun GoogleLinkDialog(
    google: GoogleIdTokenCredential,
    tokenManager: TokenManager,
    onDismiss: () -> Unit
) {
    // 로그인 폼의 비밀번호를 가져오지 않는다. 팝업을 닫으면 입력값도 사라진다.
    var password by remember(google) { mutableStateOf("") }
    var error by remember(google) { mutableStateOf<String?>(null) }
    var busy by remember(google) { mutableStateOf(false) }
    var restartLogin by remember(google) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // 구버전 googleid와 호환되는 표시용 주소. 서버에는 주소 대신 ID 토큰을 전송한다.
    @Suppress("DEPRECATION")
    val address = google.id

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("기존 계정과 연결할까요?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(address, style = MaterialTheme.typography.titleSmall)
                Text("이 주소로 가입한 단식 앱 계정이 있어요. 연결하면 Google 로그인으로도 기존 식사·단식 기록을 볼 수 있어요.")
                if (!restartLogin) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            if (it.length <= 64) {
                                password = it
                                error = null
                            }
                        },
                        label = { Text("기존 앱 비밀번호") },
                        supportingText = { Text("단식 앱에 가입할 때 설정한 비밀번호를 입력하세요.") },
                        singleLine = true,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy
            ) { Text(if (restartLogin) "닫기" else "취소") }
        },
        confirmButton = {
            if (!restartLogin) {
                Button(
                    enabled = !busy && password.isNotBlank(),
                    onClick = link@{
                        if (busy || restartLogin || password.isBlank()) return@link
                        busy = true
                        error = null

                        // 사용자가 이 버튼을 누른 경우에만 연동 요청을 보낸다.
                        val request = GoogleLinkRequest(
                            idToken = google.idToken,
                            password = password,
                            confirmed = true
                        )
                        password = ""
                        scope.launch {
                            try {
                                val response = RetrofitClient.authApi.linkGoogle(request)
                                // 로그인과 동일한 방식으로 두 토큰을 한 번에 저장한다.
                                try {
                                    tokenManager.saveToken(response.token, response.refreshToken)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    restartLogin = true
                                    error = "계정은 연결됐지만 로그인 정보를 저장하지 못했어요. 창을 닫고 Google로 다시 로그인해 주세요."
                                    return@launch
                                }
                                onDismiss()
                                AnalyticsLogger.logLoginSuccess()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: HttpException) {
                                e.response()?.errorBody()?.close()
                                restartLogin = e.code() != 401
                                error = when (e.code()) {
                                    400 -> "요청을 확인하지 못했어요. 창을 닫고 Google 계정을 다시 선택해 주세요."
                                    401 -> "앱 비밀번호를 확인해 주세요. 계속 실패하면 창을 닫고 Google 계정을 다시 선택해 주세요."
                                    404, 405 -> "서버에서 계정 연결을 지원하지 않아요. 이메일로 로그인해 주세요."
                                    409 -> "이미 연결된 계정이 있어요. 창을 닫고 기존 방식으로 로그인해 주세요."
                                    429 -> "시도가 너무 많아요. 잠시 후 다시 로그인해 주세요."
                                    else -> "연결 결과를 확인할 수 없어요. 잠시 후 Google로 다시 로그인해 주세요."
                                }
                            } catch (_: IOException) {
                                // 서버가 이미 처리했을 수도 있으므로 연결 요청을 자동 재시도하지 않는다.
                                restartLogin = true
                                error = "연결 결과를 확인할 수 없어요. 인터넷 연결을 확인한 후 Google로 다시 로그인해 주세요."
                            } catch (_: Exception) {
                                restartLogin = true
                                error = "응답을 처리하지 못했어요. 창을 닫고 Google로 다시 로그인해 주세요."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "연결 중…" else "동의하고 연결") }
            }
        }
    )
}
