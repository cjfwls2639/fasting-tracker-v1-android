package com.github.cjfwls2639.fastingtracker.ui

import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.data.StoredSession
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.AccountDeletionRequest
import com.github.cjfwls2639.fastingtracker.network.CurrentAccount
import com.github.cjfwls2639.fastingtracker.network.VerificationMethods
import com.github.cjfwls2639.fastingtracker.network.DeletionTarget
import com.github.cjfwls2639.fastingtracker.network.GoogleDeletionCheck
import com.github.cjfwls2639.fastingtracker.network.googleCheckError
import java.util.UUID
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.network.SessionChangedException
import com.github.cjfwls2639.fastingtracker.service.FastingTimerService
import com.github.cjfwls2639.fastingtracker.widget.FastingWidgetProvider
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

private const val SESSION_CHANGED = "로그인 상태가 바뀌었어요. 창을 닫고 계정을 확인해 주세요."
private const val UNKNOWN_RESULT = "탈퇴 결과를 확인할 수 없어요. 연결을 확인하고 앱을 다시 열어 주세요."
private val deletionLock = Mutex()

@Composable
internal fun AccountDeletionDialog(account: CurrentAccount, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext
    val manager = remember(app) { TokenManager(app) }
    val clientId = stringResource(R.string.google_web_client_id)
    val scope = rememberCoroutineScope()
    val canUseGoogle = account.methods != VerificationMethods.PASSWORD
    val linked = account.methods == VerificationMethods.BOTH
    var passwordMode by remember(account) {
        mutableStateOf(account.methods == VerificationMethods.PASSWORD)
    }
    // 민감한 값은 화면 복원용 데이터나 로그에 남기지 않는다.
    var password by remember { mutableStateOf("") }
    var google by remember { mutableStateOf<GoogleIdTokenCredential?>(null) }
    var confirming by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun chooseGoogle() {
        if (busy || confirming || !canUseGoogle || passwordMode) return
        busy = true
        error = null
        password = ""
        scope.launch {
            try {
                // 매번 다른 값을 요청하고, 이번 요청에 발급된 ID 토큰인지 서버에서 확인한다.
                val nonce = UUID.randomUUID().toString()
                val option = GetSignInWithGoogleOption.Builder(clientId)
                    .setNonce(nonce)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val result = CredentialManager.create(context)
                    .getCredential(context = MutableContextWrapper(context), request = request).credential
                if (result is CustomCredential &&
                    result.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val selected = GoogleIdTokenCredential.createFrom(result.data)
                    val response = RetrofitClient.accountDeletionApi.checkGoogle(
                        DeletionTarget(account.session),
                        GoogleDeletionCheck(selected.idToken, nonce)
                    )
                    val reason = googleCheckError(response)
                    if (reason == null) {
                        google = selected
                        confirming = true
                    } else {
                        error = reason
                    }
                } else {
                    error = "선택한 Google 계정을 확인할 수 없어요."
                }
            } catch (_: GetCredentialCancellationException) {
                // 선택을 취소하면 탈퇴 요청을 전송하지 않는다.
            } catch (e: CancellationException) {
                throw e
            } catch (_: SessionChangedException) {
                error = SESSION_CHANGED
            } catch (_: IOException) {
                error = "서버에 연결할 수 없어 본인 확인을 마치지 못했어요. 삭제 요청은 전송되지 않았어요."
            } catch (_: GetCredentialException) {
                error = "Google 계정을 선택할 수 없어요. 다시 시도해 주세요."
            } catch (_: GoogleIdTokenParsingException) {
                error = "Google 계정 정보를 읽을 수 없어요."
            } catch (_: Exception) {
                error = "Google 인증을 시작할 수 없어요."
            } finally {
                busy = false
            }
        }
    }

    fun submit() {
        val session = account.session
        if (busy || !confirming) return
        val selected = google
        if (selected == null && (!passwordMode || account.methods == VerificationMethods.GOOGLE)) return
        if (selected != null && !canUseGoogle) return
        val proof = try {
            if (selected == null) AccountDeletionRequest(password = password)
            else AccountDeletionRequest(idToken = selected.idToken)
        } catch (_: IllegalArgumentException) {
            confirming = false
            password = ""
            google = null
            error = "인증 정보를 다시 입력해 주세요."
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                // 화면 회전이 전송된 요청의 결과 처리와 기기 정리를 중단하지 않도록 한다.
                error = withContext(NonCancellable) {
                    deleteAndClear(app, manager, session, proof, selected != null)
                }
                if (error == null) onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: SessionChangedException) {
                error = SESSION_CHANGED
            } catch (_: Exception) {
                error = UNKNOWN_RESULT
            } finally {
                google = null
                password = ""
                confirming = false
                busy = false
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val ready = !busy
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
        title = { Text(if (confirming) "계정을 영구 삭제할까요?" else "회원 탈퇴") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(account.email, style = MaterialTheme.typography.titleSmall)
                if (confirming) {
                    google?.let {
                        @Suppress("DEPRECATION")
                        val selectedAddress = it.id
                        Text("Google 본인 확인 완료\n$selectedAddress", style = MaterialTheme.typography.bodyMedium)
                    }
                    Text("이 앱 계정과 식사·단식 기록이 모두 삭제되고 모든 기기에서 로그아웃돼요.")
                    Text("삭제한 기록은 복구할 수 없어요.", color = colors.error)
                    if (canUseGoogle) {
                        Text("Google 계정은 그대로 유지돼요.", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text("진행 중인 단식을 포함해 모든 식사·단식 기록이 삭제돼요.")
                    error?.let {
                        Surface(color = colors.errorContainer, shape = MaterialTheme.shapes.small) {
                            Text(it, modifier = Modifier.fillMaxWidth().padding(12.dp),
                                color = colors.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (passwordMode) {
                        Text("본인 확인을 위해 앱 비밀번호를 입력해 주세요.")
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                if (it.length <= 64) {
                                    password = it
                                    error = null
                                }
                            },
                            label = { Text("앱 비밀번호") },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = ready,
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            visualTransformation = PasswordVisualTransformation()
                        )
                        if (linked) {
                            TextButton(
                                onClick = { password = ""; error = null; passwordMode = false },
                                enabled = ready
                            ) { Text("인증 방법 다시 선택") }
                        }
                    } else if (linked) {
                        Text("두 방법 중 하나로 본인 확인을 진행해 주세요.")
                        OutlinedButton(
                            onClick = { error = null; passwordMode = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.medium,
                            enabled = ready
                        ) { Text("앱 비밀번호로 계속") }
                        OutlinedButton(
                            onClick = { chooseGoogle() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = MaterialTheme.shapes.medium,
                            enabled = ready
                        ) { Text("Google 계정으로 계속") }
                    } else {
                        if (error == null) {
                            Text("Google 계정을 선택하면 먼저 본인 확인만 진행해요. 다음 화면에서 취소할 수 있어요.")
                        }
                    }
                }
                if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("취소") }
        },
        confirmButton = {
            if (confirming) {
                Button(
                    onClick = { submit() },
                    enabled = ready,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.error, contentColor = colors.onError)
                ) { Text(if (busy) "삭제 중…" else "영구 삭제") }
            } else if (passwordMode) {
                Button(
                    onClick = { if (ready && password.isNotBlank()) confirming = true },
                    enabled = ready && password.isNotBlank()
                ) { Text("계속") }
            } else if (account.methods == VerificationMethods.GOOGLE) {
                Button(onClick = { chooseGoogle() }, enabled = ready) {
                    Text(when {
                        busy -> "확인 중…"
                        error != null -> "인증 다시 시도"
                        else -> "Google 계정 선택"
                    })
                }
            }
        }
    )
}

private suspend fun deleteAndClear(
    app: Context,
    manager: TokenManager,
    session: StoredSession,
    proof: AccountDeletionRequest,
    usesGoogle: Boolean
): String? {
    if (!deletionLock.tryLock()) return "이미 탈퇴 요청을 처리하고 있어요."
    try {
        val target = DeletionTarget(session)
        val response = RetrofitClient.accountDeletionApi.deleteAccount(target, proof)
        if (usesGoogle && response.code() == 403) return googleCheckError(response)
        response.errorBody()?.close()
        if (response.code() != 204) {
            return when (response.code()) {
                400 -> "인증 정보를 다시 입력해 주세요."
                401 -> "로그인이 만료됐어요. 다시 로그인해 주세요."
                403 -> "앱 비밀번호를 확인해 주세요."
                404, 405 -> "현재 서버에서 회원 탈퇴를 지원하지 않아요."
                429 -> "요청이 너무 많아요. 잠시 후 다시 시도해 주세요."
                else -> UNKNOWN_RESULT
            }
        }

        try {
            val current = manager.readSession()
            if (current == null || target.matches(current)) {
                manager.clearLoggedOutSession(session)
                val stopped = runCatching {
                    app.stopService(Intent(app, FastingTimerService::class.java))
                }
                val widget = runCatching {
                    FastingWidgetProvider.updateWidget(
                        context = app, status = "로그인해 주세요", timer = "00:00:00"
                    )
                }
                val message = if (stopped.isSuccess && widget.isSuccess) "회원 탈퇴가 완료됐어요."
                              else "탈퇴가 완료됐어요. 알림과 위젯 상태를 확인해 주세요."
                Toast.makeText(app, message, Toast.LENGTH_LONG).show()
            }
        } catch (_: IOException) {
            return "탈퇴가 완료됐지만 기기에 로그인 정보가 남았어요. 창을 닫고 로그아웃해 주세요."
        }
        return null
    } finally {
        deletionLock.unlock()
    }
}
