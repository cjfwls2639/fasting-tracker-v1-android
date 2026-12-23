package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.IconButton
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.LoginRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.network.SignupRequest
import com.github.cjfwls2639.fastingtracker.network.newPasswordError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import retrofit2.HttpException
import java.io.IOException
import android.content.MutableContextWrapper
import androidx.compose.material3.OutlinedButton
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.network.GoogleLoginRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import androidx.compose.ui.res.stringResource

@Composable
fun LoginScreen() {

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var showSignup by remember { mutableStateOf(false) }
    var isLoggingIn by remember { mutableStateOf(false) }
    var isGoogleLoggingIn by remember { mutableStateOf(false) }
    var pendingGoogleLink by remember { mutableStateOf<GoogleIdTokenCredential?>(null) }
    val isAuthBusy = isLoggingIn || isGoogleLoggingIn || pendingGoogleLink != null

    if (showSignup) {
        SignupScreen(
            initialEmail = email,
            onBack = { showSignup = false },
            onSignupSuccess = { registeredEmail ->
                email = registeredEmail
                password = ""
                message = "회원가입이 완료되었습니다. 로그인해주세요."
                showSignup = false
            }
        )
        return
    }

    val coroutineScope = rememberCoroutineScope()

    val context = LocalContext.current
    val googleWebClientId = stringResource(R.string.google_web_client_id)

    val tokenManager = remember {
        TokenManager(context)
    }

    pendingGoogleLink?.let { google ->
        GoogleLinkDialog(
            google = google,
            tokenManager = tokenManager,
            onDismiss = { pendingGoogleLink = null }
        )
    }

    AuthForm(signup = false) {
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            value = email,
            onValueChange = { email = it },
            label = { Text("이메일") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            enabled = !isAuthBusy,
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            value = password,
            onValueChange = { password = it },
            label = { Text("비밀번호") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            enabled = !isAuthBusy,
            singleLine = true
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            enabled = !isAuthBusy,
            onClick = {

                if (email.isBlank() || password.isBlank()) {
                    message = "이메일과 비밀번호를 입력해주세요."
                } else {

                    coroutineScope.launch {
                        if (isLoggingIn || isGoogleLoggingIn || pendingGoogleLink != null) return@launch

                        isLoggingIn = true
                        message = ""

                        try {

                            val response =
                                RetrofitClient.authApi.login(
                                    LoginRequest(
                                        email = email.trim(),
                                        password = password
                                    )
                                )

                            tokenManager.saveToken(response.token, response.refreshToken)

                            AnalyticsLogger.logLoginSuccess()

                            message = "로그인 성공"

                        } catch (e: HttpException) {

                            message =
                                when (e.code()) {
                                    400, 401 ->
                                        "이메일 또는 비밀번호가 올바르지 않습니다."

                                    in 500..599 ->
                                        "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."

                                    else ->
                                        "로그인하지 못했습니다."
                                }

                        } catch (e: IOException) {

                            message =
                                "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."

                        } catch (e: Exception) {

                            message =
                                "로그인 중 문제가 발생했습니다."

                        } finally {

                            isLoggingIn = false
                        }
                    }
                }
            }
        ) {

            if (isLoggingIn) {

                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text("로그인 중...")

            } else {

                Text("로그인")
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            val rule = Modifier.weight(1f).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant)
            Spacer(rule)
            Text("또는", Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
            Spacer(rule)
        }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            enabled = !isAuthBusy,
            onClick = {
                coroutineScope.launch {
                    if (isLoggingIn || isGoogleLoggingIn || pendingGoogleLink != null) return@launch

                    isGoogleLoggingIn = true
                    message = ""

                    try {
                        val googleOption = GetSignInWithGoogleOption.Builder(googleWebClientId).build()

                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(googleOption)
                            .build()

                        val credential = CredentialManager.create(context)
                            .getCredential(
                                context = MutableContextWrapper(context),
                                request = request
                            )
                            .credential

                        if (credential !is CustomCredential ||
                            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        ) {
                            message = "Google 로그인 정보를 가져오지 못했습니다."
                            return@launch
                        }

                        val google = GoogleIdTokenCredential.createFrom(credential.data)
                        val response = try {
                            RetrofitClient.authApi.loginWithGoogle(
                                GoogleLoginRequest(google.idToken)
                            )
                        } catch (e: HttpException) {
                            if (e.code() != 409) throw e
                            e.response()?.errorBody()?.close()
                            password = ""
                            pendingGoogleLink = google
                            return@launch
                        }

                        tokenManager.saveToken(response.token, response.refreshToken)
                        AnalyticsLogger.logLoginSuccess()
                        message = "로그인 성공"
                    } catch (_: GetCredentialCancellationException) {
                        // 사용자가 계정 선택을 닫으면 로그인 화면으로 돌아간다.
                    } catch (_: GetCredentialException) {
                        message = "Google 계정을 선택할 수 없습니다."
                    } catch (_: GoogleIdTokenParsingException) {
                        message = "Google 로그인 정보를 읽을 수 없습니다."
                    } catch (e: HttpException) {
                        message = when (e.code()) {
                            400, 401 -> "서버에서 Google 로그인 정보를 확인하지 못했습니다."
                            else -> "Google 로그인에 실패했습니다. 잠시 후 다시 시도해주세요."
                        }
                    } catch (_: IOException) {
                        message = "연결 상태를 확인하고 다시 시도해주세요."
                    } finally {
                        isGoogleLoggingIn = false
                    }
                }
            }
        ) {
            Text(if (isGoogleLoggingIn) "Google 로그인 중..." else "Google 계정으로 로그인")
        }

        Spacer(Modifier.height(12.dp))
        TextButton(
            enabled = !isAuthBusy,
            onClick = {
                message = ""
                showSignup = true
            }
        ) {
            Text("회원가입")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (message.isNotEmpty()) Text(message)
    }
}

@Composable
private fun SignupScreen(
    initialEmail: String,
    onBack: () -> Unit,
    onSignupSuccess: (String) -> Unit
) {
    var email by remember { mutableStateOf(initialEmail) }
    var nickname by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isSigningUp by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()

    BackHandler {
        if (!isSigningUp) {
            onBack()
        }
    }

    AuthForm(signup = true, onBack = onBack, enabled = !isSigningUp) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
            value = email,
            onValueChange = { email = it },
            label = { Text("이메일") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            enabled = !isSigningUp
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
            value = nickname,
            onValueChange = { nickname = it },
            label = { Text("닉네임 (최대 20자)") },
            singleLine = true,
            enabled = !isSigningUp
        )

        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
            value = password,
            onValueChange = { password = it },
            label = { Text("비밀번호 (8~64자)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = PasswordVisualTransformation(),
            enabled = !isSigningUp
        )

        Spacer(Modifier.height(24.dp))
        Button(
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            shape = MaterialTheme.shapes.medium,
            enabled = !isSigningUp,
            onClick = {
                if (isSigningUp) return@Button

                val signupEmail = email.trim()
                val signupNickname = nickname.trim()
                if (signupEmail.isBlank() || signupNickname.isBlank() || password.isBlank()) {
                    message = "이메일, 닉네임, 비밀번호를 모두 입력해주세요."
                    return@Button
                }

                if (signupNickname.length > 20) {
                    message = "닉네임은 20자 이내로 입력해 주세요."
                    return@Button
                }
                val inputError = newPasswordError(password)
                if (inputError != null) {
                    message = inputError
                    return@Button
                }

                val request = SignupRequest(
                    email = signupEmail,
                    password = password,
                    nickname = signupNickname
                )

                isSigningUp = true
                message = ""
                coroutineScope.launch {
                    try {
                        val response = RetrofitClient.authApi.signup(request)
                        if (response.isSuccessful) {
                            onSignupSuccess(signupEmail)
                        } else {
                            response.errorBody()?.close()
                            message = when (response.code()) {
                                400, 422 -> "입력한 회원가입 정보를 확인해주세요."
                                409 -> {
                                    password = ""
                                    "이미 가입했다면 기존 방식으로 로그인해 주세요. " +
                                        "Google로 가입했다면 Google 로그인 후 홈 우측 상단 계정 메뉴에서 앱 비밀번호를 설정할 수 있어요."
                                }
                                in 500..599 -> "서버에 문제가 발생했습니다. 잠시 후 다시 시도해주세요."
                                else -> "회원가입에 실패했습니다. 잠시 후 다시 시도해주세요."
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: IOException) {
                        message = "서버에 연결할 수 없습니다. 인터넷 연결을 확인해주세요."
                    } catch (e: Exception) {
                        message = "회원가입 중 문제가 발생했습니다."
                    } finally {
                        isSigningUp = false
                    }
                }
            }
        ) {
            if (isSigningUp) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(if (isSigningUp) "가입 중..." else "가입하기")
        }

        Spacer(Modifier.height(12.dp))
        TextButton(
            enabled = !isSigningUp,
            onClick = onBack
        ) {
            Text("로그인으로 돌아가기")
        }

        if (message.isNotEmpty()) {
            Text(message)
        }
    }
}


@Composable
private fun AuthForm(
    signup: Boolean,
    enabled: Boolean = true,
    onBack: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())) {
        LakeHeader {
            Box(
                Modifier.fillMaxWidth().heightIn(min = if (signup) 62.dp else 84.dp),
                contentAlignment = Alignment.Center
            ) {
                if (signup) {
                    IconButton(onClick = onBack, enabled = enabled,
                        modifier = Modifier.align(Alignment.CenterStart)) {
                        LakeIcon(R.drawable.lake_back, "로그인으로 돌아가기")
                    }
                }
                Box(Modifier.padding(horizontal = if (signup) 48.dp else 20.dp)) {
                    LakeBrand(large = !signup)
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (signup) "회원가입" else "로그인",
                modifier = Modifier.align(Alignment.Start), style = MaterialTheme.typography.headlineSmall,
                fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(if (signup) 8.dp else 20.dp))
            content()
        }
    }
}
