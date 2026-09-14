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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.font.FontWeight
import com.github.cjfwls2639.fastingtracker.ui.theme.FastingTrackerTheme
import com.github.cjfwls2639.fastingtracker.network.LoginRequest
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.network.MealRequest
import com.github.cjfwls2639.fastingtracker.network.MealResponse
import kotlinx.coroutines.launch
import kotlin.text.ifBlank
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.github.cjfwls2639.fastingtracker.network.FastingEndRequest
import com.github.cjfwls2639.fastingtracker.network.FastingSessionResponse
import com.github.cjfwls2639.fastingtracker.network.FastingStartRequest
import retrofit2.HttpException
import java.time.Instant
import java.time.ZoneId
import java.time.LocalDateTime
import java.time.Duration
import kotlinx.coroutines.delay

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
fun MealListScreen(
    onCreateClick: () -> Unit,
    onBack: () -> Unit
){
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Text("식사 기록")

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onCreateClick
        ) {
            Text("식사 추가")
        }

        Button(
            onClick = onBack
        ) {
            Text("홈으로")
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (message.isNotBlank()){
            Spacer(modifier = Modifier.height(16.dp))

            Text(message)
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(meals){ meal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 4.dp
                    )
                ){
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = mealTypeToKorean(meal.mealType),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = formatMealDateTime(meal.endedAt),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = meal.menu ?: "메뉴 기록 없음",
                            style = MaterialTheme.typography.bodyLarge
                        )

                        if(!meal.memo.isNullOrBlank()){

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = meal.memo,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealCreateScreen(
    onSaved: () -> Unit,
    onBack: () -> Unit
){
    val coroutineScope = rememberCoroutineScope()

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
            onClick = {
                showDatePicker = true
            }
        ) { Text(
            formatMealDateTime(selectedDateTime.toString())
            )
        }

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
                        RetrofitClient.mealApi.createMeal(
                            MealRequest(
                                mealType = mealType,
                                endedAt = selectedDateTime.toString(),
                                menu = menu.ifBlank { null },
                                memo = memo.ifBlank { null }
                            )
                        )
                        onSaved()
                    } catch (e: Exception){
                        message = "식사 추가 실패: ${e.message}"
                    }
                }
            }
        ){
            Text("식사 기록 저장")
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

@Composable
fun LoggedInScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val tokenManager = remember {
        TokenManager(context)
    }

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = "home"
    ){
        composable("home") {
            HomeScreen(
                onMealListClick = {
                    navController.navigate("mealList")
                },
                onFastingHistoryClick = {
                    navController.navigate("fastingHistory")
                },
                onLogout = {
                    coroutineScope.launch {
                        tokenManager.clearToken()
                    }
                }
            )
        }
        composable("mealList"){
            MealListScreen(
                onCreateClick = {
                    navController.navigate("mealCreate")
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("mealCreate"){
            MealCreateScreen(
                onSaved = {
                    navController.popBackStack()
                },
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("fastingHistory"){
            FastingHistoryScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}

@Composable
fun HomeScreen(
    onMealListClick: () -> Unit,
    onFastingHistoryClick: () -> Unit,
    onLogout: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()

    var currentFasting by remember {
        mutableStateOf<FastingSessionResponse?>(null)
    }

    var message by remember {
        mutableStateOf("")
    }

    var elapsedSeconds by remember {
        mutableStateOf(0L)
    }

    LaunchedEffect(Unit) {
        try {
            currentFasting =
                RetrofitClient.fastingSessionApi.getCurrentFasting()

        } catch (e: HttpException) {

            if (e.code() == 400 ||
                e.code() == 404 ||
                e.code() == 409
            ) {
                currentFasting = null
            } else {
                message = "단식 상태 조회 실패: ${e.message()}"
            }

        } catch (e: Exception) {
            message = "단식 상태 조회 실패: ${e.message}"
        }
    }

    LaunchedEffect(currentFasting) {

        val fasting = currentFasting

        if (fasting != null) {

            val startTime =
                LocalDateTime.parse(fasting.startTime)

            while (true) {

                elapsedSeconds =
                    Duration.between(
                        startTime,
                        LocalDateTime.now()
                    ).seconds

                delay(1000)
            }

        } else {
            elapsedSeconds = 0L
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {

        Text(
            text = "Fasting Tracker",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(
                defaultElevation = 4.dp
            )
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = if (currentFasting != null) {
                        "현재 단식 중"
                    } else {
                        "현재 단식 중이 아닙니다"
                    },
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = formatElapsedTime(elapsedSeconds),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )

                if (currentFasting != null) {

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "시작 ${formatMealDateTime(currentFasting!!.startTime)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                if (currentFasting == null) {

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {

                                    val now =
                                        LocalDateTime.now()
                                            .withNano(0)
                                            .toString()

                                    currentFasting =
                                        RetrofitClient
                                            .fastingSessionApi
                                            .startFasting(
                                                FastingStartRequest(
                                                    startTime = now
                                                )
                                            )

                                    message = ""

                                } catch (e: Exception) {
                                    message =
                                        "단식 시작 실패: ${e.message}"
                                }
                            }
                        }
                    ) {
                        Text("단식 시작")
                    }

                } else {

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                try {

                                    val now =
                                        LocalDateTime.now()
                                            .withNano(0)
                                            .toString()

                                    RetrofitClient
                                        .fastingSessionApi
                                        .endFasting(
                                            FastingEndRequest(
                                                endTime = now
                                            )
                                        )

                                    currentFasting = null
                                    message = "단식을 종료했습니다."

                                } catch (e: Exception) {
                                    message =
                                        "단식 종료 실패: ${e.message}"
                                }
                            }
                        }
                    ) {
                        Text("단식 종료")
                    }
                }
            }
        }

        if (message.isNotBlank()) {

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "기록",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Button(
                onClick = onMealListClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("식사 기록")
            }

            Button(
                onClick = onFastingHistoryClick,
                modifier = Modifier.weight(1f)
            ) {
                Text("단식 기록")
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("로그아웃")
        }
    }
}

fun formatElapsedTime(totalSeconds: Long): String{
    val hours = totalSeconds / 3600

    val minutes = (totalSeconds % 3600) / 60

    val seconds = totalSeconds % 60

    return String.format(
        "%02d:%02d:%02d",
        hours,
        minutes,
        seconds
    )
}

@Composable
fun FastingHistoryScreen(
    onBack: () -> Unit
) {
    var sessions by remember {
        mutableStateOf<List<FastingSessionResponse>>(emptyList())
    }

    var message by remember {
        mutableStateOf("")
    }

    LaunchedEffect(Unit) {
        try {
            sessions = RetrofitClient.fastingSessionApi.getFastingSessions()
        } catch (e: Exception){
            message = "단식 기록 조회 실패: ${e.message}"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Button(
            onClick = onBack
        ) {
            Text("홈으로")
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "단식 기록",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        if (message.isNotBlank()){
            Spacer(modifier = Modifier.height(16.dp))
            Text(message)
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sessions) { session ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(
                        defaultElevation = 4.dp
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = formatMealDateTime(session.startTime),
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "시작: ${
                                formatMealDateTime(session.startTime)
                            }"
                        )

                        Text(
                            text = if (session.endTime != null){
                                "종료: ${
                                    formatMealDateTime(session.endTime)
                                }"
                            } else {
                                "종료: 진행 중"
                            }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = if (session.durationMinutes != null){
                                "총 단식 시간: ${
                                    formatDurationMinutes(
                                        session.durationMinutes
                                    )
                                }"
                            } else {
                                "현재 진행 중인 단식"
                            }
                        )
                    }
                }
            }
        }
    }
}

fun formatDurationMinutes(minutes: Long): String{
    val hours = minutes / 60
    val remainingMinutes = minutes % 60

    return if (hours > 0){
        "${hours}시간 ${remainingMinutes}분"
    } else {
        "${remainingMinutes}분"
    }
}

fun mealTypeToKorean(mealType: String): String {
    return when (mealType) {
        "BREAKFAST" -> "아침"
        "LUNCH" -> "점심"
        "DINNER" -> "저녁"
        "SNACK" -> "간식"
        "OTHER" -> "기타"
        else -> mealType
    }
}

fun formatMealDateTime(dateTime: String): String {
    return try {
        val parsed = LocalDateTime.parse(dateTime)

        String.format(
            "%04d.%02d.%02d %02d:%02d",
            parsed.year,
            parsed.monthValue,
            parsed.dayOfMonth,
            parsed.hour,
            parsed.minute
        )
    } catch (e: Exception) {
        dateTime
    }
}