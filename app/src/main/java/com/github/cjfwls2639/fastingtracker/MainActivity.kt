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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.github.cjfwls2639.fastingtracker.ui.theme.FastingTrackerTheme
import com.github.cjfwls2639.fastingtracker.network.LoginRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.MealRequest
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import kotlinx.coroutines.launch
import org.intellij.lang.annotations.JdkConstants
import java.time.LocalDateTime
import kotlin.text.ifBlank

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
fun MealListScreen(){
    var message by remember {
        mutableStateOf("")
    }

    var meals by remember {
        mutableStateOf<List<MealResponse>>(emptyList())
    }
    LaunchedEffect(Unit) {
        try {
            meals = RetrofitClient.mealApi.getMeals()
        } catch (e: Exception) {
            message = "식사 조회 실패: ${e.message}"
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(message)

    Spacer(modifier = Modifier.height(16.dp))

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp)
    ) {
        items(meals) { meal ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text("종류: ${meal.mealType}")
                Text("시간: ${meal.endedAt}")
                Text("메뉴: ${meal.menu ?: "없음"}")

                if (!meal.memo.isNullOrBlank()){
                    Text("메모: ${meal.memo}")
                }
            }
        }
    }
}

@Composable
fun MealCreateScreen(){
    val coroutineScope = rememberCoroutineScope()

    var message by remember {
        mutableStateOf("")
    }

    var mealType by remember{
        mutableStateOf("BREAKFAST")
    }

    var endedAt by remember{
        mutableStateOf(
            LocalDateTime.now()
                .withNano(0)
                .toString()
        )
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

    Spacer(modifier = Modifier.height(24.dp))

    Text("식사 종류")

    Box{
        Button(
            onClick = {
                mealTypeMenuexpanded = true
            }
        ) {
            Text(mealType)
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
                        Text(type)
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
    OutlinedTextField(
        value = endedAt,
        onValueChange = {
            endedAt = it
        },
        label = {
            Text("식사 종류 시간")
        }
    )

    Spacer(modifier = Modifier.height(12.dp))
    OutlinedTextField(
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
        onClick = {
            coroutineScope.launch{
                try {
                    val response =
                        RetrofitClient.mealApi.createMeal(
                            MealRequest(
                                mealType = mealType,
                                endedAt = endedAt,
                                menu = menu.ifBlank { null },
                                memo = memo.ifBlank { null }
                            )
                        )
                    message = "식사 추가 성공: id=${response.id}"
                } catch (e: Exception){
                    message = "식사 추가 실패: ${e.message}"
                }
            }
        }
    ){
        Text("식사 기록 저장")
    }

    Spacer(modifier = Modifier.height(16.dp))
}

@Composable
fun LoggedInScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val tokenManager = remember {
        TokenManager(context)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Button(
            onClick = {
                coroutineScope.launch {
                    tokenManager.clearToken()
                }
            }
        ) {
            Text("로그아웃")
        }

        Spacer(modifier = Modifier.height(24.dp))

        MealCreateScreen()

        Spacer(modifier = Modifier.height(24.dp))

        MealListScreen()
    }
}