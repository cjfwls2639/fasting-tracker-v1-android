package com.github.cjfwls2639.fastingtracker.ui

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
import com.github.cjfwls2639.fastingtracker.network.*
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun InitialPasswordDialog(account: CurrentAccount, onDismiss: () -> Unit) {
    if (!account.methods.canSetInitialPassword) return
    val context = LocalContext.current
    val clientId = stringResource(R.string.google_web_client_id)
    val scope = rememberCoroutineScope()
    val api = RetrofitClient.accountDeletionApi
    val target = remember(account) { DeletionTarget(account.session) }

    // 화면 복원용 번들에 Google 인증 정보나 비밀번호를 저장하지 않는다.
    var proof by remember(account) { mutableStateOf<String?>(null) }
    var password by remember(account) { mutableStateOf("") }
    var confirmation by remember(account) { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var closeOnly by remember { mutableStateOf(false) }

    fun confirm() {
        if (busy || closeOnly) return
        val token = proof
        if (token != null) {
            val reason = passwordError(password, confirmation)
            if (reason != null) {
                error = reason
                return
            }
        }
        busy = true
        error = null
        scope.launch {
            try {
                if (token == null) {
                    val start = api.passwordChallenge(target)
                    start.errorBody()?.close()
                    val nonce = start.body()?.nonce
                    if (start.code() != 200 || nonce.isNullOrBlank()) {
                        closeOnly = start.code() == 409
                        error = when (start.code()) {
                            409 -> "이미 비밀번호가 있거나 설정할 수 없는 계정이에요. 계정 메뉴를 다시 열어 주세요."
                            401 -> "로그인이 만료됐어요. 다시 로그인해 주세요."
                            else -> "본인 확인을 시작하지 못했어요. (HTTP ${start.code()})"
                        }
                        return@launch
                    }
                    val option = GetSignInWithGoogleOption.Builder(clientId).setNonce(nonce).build()
                    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                    val result = CredentialManager.create(context)
                        .getCredential(context = MutableContextWrapper(context), request = request).credential
                    if (result !is CustomCredential ||
                        result.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        error = "Google 계정 정보를 확인할 수 없어요."
                        return@launch
                    }
                    val selected = GoogleIdTokenCredential.createFrom(result.data)
                    val checked = api.checkGoogle(target, GoogleDeletionCheck(selected.idToken, nonce))
                    error = googleCheckError(checked)
                    if (error == null) proof = selected.idToken
                } else {
                    val result = api.setInitialPassword(target, InitialPasswordRequest(token, password))
                    if (result.code() != 403) result.errorBody()?.close()
                    when (result.code()) {
                        204 -> {
                            Toast.makeText(context, "앱 비밀번호를 설정했어요. 이메일로도 로그인할 수 있어요.",
                                Toast.LENGTH_LONG).show()
                            onDismiss()
                        }
                        409 -> {
                            closeOnly = true
                            error = "이미 비밀번호가 설정돼 있어요. 기존 비밀번호는 바뀌지 않았어요."
                        }
                        400 -> error = "비밀번호 길이를 확인한 뒤 다시 인증해 주세요."
                        401 -> error = "로그인이 만료됐어요. 다시 로그인해 주세요."
                        403 -> error = googleCheckError(result)
                        else -> error = "설정 결과를 확인하지 못했어요. 계정 메뉴를 다시 열어 주세요."
                    }
                }
            } catch (_: GetCredentialCancellationException) {
                // 선택을 취소하면 비밀번호 입력 단계로 넘어가지 않는다.
            } catch (e: CancellationException) {
                throw e
            } catch (_: SessionChangedException) {
                closeOnly = true
                error = "로그인 계정이 바뀌었어요. 계정 메뉴를 다시 열어 주세요."
            } catch (_: GetCredentialException) {
                error = "Google 계정을 선택할 수 없어요. 다시 시도해 주세요."
            } catch (_: GoogleIdTokenParsingException) {
                error = "Google 인증 정보를 읽을 수 없어요."
            } catch (_: IOException) {
                error = if (token == null) "인터넷 연결을 확인하고 다시 시도해 주세요."
                    else "설정 결과를 확인하지 못했어요. 연결을 확인하고 계정 메뉴를 다시 열어 주세요."
            } catch (_: Exception) {
                error = "요청을 처리하지 못했어요. 계정 메뉴를 다시 열어 주세요."
            } finally {
                if (token != null) {
                    proof = null
                    password = ""
                    confirmation = ""
                }
                busy = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
        title = { Text("앱 비밀번호 설정") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(account.email, style = MaterialTheme.typography.titleSmall)
                if (proof == null && !closeOnly) {
                    Text("이메일로도 로그인하려면 연결된 Google 계정을 확인해 주세요. 기존 기록은 그대로 유지돼요.")
                } else if (!closeOnly) {
                    Text("이 앱에서만 쓸 새 비밀번호를 입력해 주세요. Google 비밀번호는 바뀌지 않아요.")
                    NewPasswordField("새 비밀번호 (8~64자)", password, !busy) {
                        password = it
                        error = null
                    }
                    NewPasswordField("새 비밀번호 확인", confirmation, !busy) {
                        confirmation = it
                        error = null
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text(if (closeOnly) "닫기" else "취소") }
        },
        confirmButton = {
            if (!closeOnly) {
                Button(onClick = { confirm() }, enabled = !busy) {
                    Text(when {
                        busy -> "처리 중…"
                        proof == null -> "Google 계정 확인"
                        else -> "비밀번호 설정"
                    })
                }
            }
        }
    )
}

@Composable
private fun NewPasswordField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        visualTransformation = PasswordVisualTransformation()
    )
}
