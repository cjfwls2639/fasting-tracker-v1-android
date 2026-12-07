package com.github.cjfwls2639.fastingtracker.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.analytics.AnalyticsLogger
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.LoginRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import kotlinx.coroutines.launch
import androidx.compose.material3.CircularProgressIndicator
import retrofit2.HttpException
import java.io.IOException

@Composable
fun LoginScreen() {

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()

    val context = LocalContext.current

    val tokenManager = remember {
        TokenManager(context)
    }

    var isLoggingIn by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Text("Fasting Tracker")

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("이메일") },
            enabled = !isLoggingIn
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("비밀번호") },
            visualTransformation = PasswordVisualTransformation(),
            enabled = !isLoggingIn
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            enabled = !isLoggingIn,
            onClick = {

                if (email.isBlank() || password.isBlank()) {
                    message = "이메일과 비밀번호를 입력해주세요."
                } else {

                    coroutineScope.launch {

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

                            tokenManager.saveToken(response.token)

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

        Spacer(modifier = Modifier.height(16.dp))

        Text(message)
    }
}