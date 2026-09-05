package com.github.cjfwls2639.fastingtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.cjfwls2639.fastingtracker.ui.theme.FastingTrackerTheme
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.rememberCoroutineScope
import com.github.cjfwls2639.fastingtracker.network.LoginRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import androidx.compose.runtime.collectAsState
import com.github.cjfwls2639.fastingtracker.network.MealRequest


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        RetrofitClient.initialize(this)

        setContent {
            FastingTrackerTheme {
                AppScreen()
            }
        }
    }
}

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
            label = { Text("이메일") }
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("비밀번호") },
            visualTransformation = PasswordVisualTransformation()
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    try {
                        val response = RetrofitClient.authApi.login(
                            LoginRequest(
                                email = email,
                                password = password
                            )
                        )
                        tokenManager.saveToken(response.token)

                        message = "로그인 성공"

                    } catch (e: Exception) {
                        message = "로그인 실패: ${e.message}"
                    }
                }
            }
        ) {
            Text("로그인")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(message)
    }
}

@Composable
fun AppScreen() {
    val context = LocalContext.current

    val tokenManager = remember {
        TokenManager(context)
    }

    val token by tokenManager.token.collectAsState(initial = null)

    if (token == null) {
        LoginScreen()
    } else {
        LoggedInScreen()
    }
}

@Composable
fun LoggedInScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val tokenManager = remember {
        TokenManager(context)
    }

    var message by remember {
        mutableStateOf("")
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("로그인됨")

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    try {
                        val meals = RetrofitClient.mealApi.getMeals()

                        message = "식사 기록 ${meals.size}개 조회 성공"
                    } catch (e: Exception) {
                        message = "식사 조회 실패: ${e.message}"
                    }
                }
            }
        ) {
            Text("식사 기록 불러오기")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    try {
                        val response = RetrofitClient.mealApi.createMeal(
                            MealRequest(
                                mealType = "DINNER",
                                endedAt = "2026-09-05T18:30:00",
                                menu = "김치찌개",
                                memo = "Android 테스트"
                            )
                        )

                        message = "식사 추가 성공: id=${response.id}"

                    } catch (e: Exception) {
                        message = "식사 추가 실패: ${e.message}"
                    }
                }
            }
        ) {
            Text("테스트 식사 추가")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                coroutineScope.launch {
                    tokenManager.clearToken()
                }
            }
        ){
            Text("로그아웃")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(message)
    }
}