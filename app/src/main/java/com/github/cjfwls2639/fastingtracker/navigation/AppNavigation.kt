package com.github.cjfwls2639.fastingtracker.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import com.github.cjfwls2639.fastingtracker.ui.FastingFlow
import com.github.cjfwls2639.fastingtracker.ui.FastingSheet
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.currentBackStackEntryAsState
import com.github.cjfwls2639.fastingtracker.R
import com.github.cjfwls2639.fastingtracker.ui.LakeIcon
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.github.cjfwls2639.fastingtracker.data.TokenManager
import com.github.cjfwls2639.fastingtracker.ui.HomeScreen
import com.github.cjfwls2639.fastingtracker.ui.LoginScreen
import com.github.cjfwls2639.fastingtracker.ui.fasting.FastingHistoryScreen
import com.github.cjfwls2639.fastingtracker.ui.meal.MealCreateScreen
import com.github.cjfwls2639.fastingtracker.ui.meal.MealListScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect
import com.github.cjfwls2639.fastingtracker.service.FastingTimerService
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import androidx.navigation.NavType
import androidx.navigation.navArgument

@Composable
fun AppScreen() {
    val context = LocalContext.current

    val tokenManager = remember {
        TokenManager(context)
    }

    // 처음 저장소를 읽는 동안에는 로그인 상태를 알 수 없다. 그때 타이머를 지우지 않는다.
    val signedIn by produceState<Boolean?>(initialValue = null, key1 = tokenManager) {
        tokenManager.token.collect { token ->
            if (token == null) FastingTimerService.reset(context, "로그인해 주세요")
            value = token != null
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                when (signedIn) {
                    null -> CircularProgressIndicator()
                    true -> LoggedInScreen()
                    false -> LoginScreen()
                }
            }
        }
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

    val flow = remember(navController, coroutineScope) {
        FastingFlow(
            context = context.applicationContext,
            scope = coroutineScope,
            goHome = {
                if (navController.currentDestination?.route != "home") {
                    navController.popBackStack("home", false)
                }
            },
            addAfterEnd = { navController.navigate("mealAfterFast") { launchSingleTop = true } }
        )
    }
    val editMeal: (Long) -> Unit = { id ->
        navController.navigate("mealEdit/$id") { launchSingleTop = true }
    }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple("mealList", "식사 기록", R.drawable.lake_fork),
        Triple("home", "홈", R.drawable.lake_home),
        Triple("fastingHistory", "단식 기록", R.drawable.lake_watch)
    )
    val logout: () -> Unit = {
        coroutineScope.launch { RetrofitClient.logout(tokenManager) }
    }
    Column(Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            composable("home") {
                key(flow.revision) {
                    HomeScreen(
                        flow = flow,
                        onAddMeal = { navController.navigate("mealCreate") { launchSingleTop = true } },
                        onEditMeal = editMeal,
                        onLogout = logout
                    )
                }
            }
            composable("mealList") {
                MealListScreen(
                    onCreateClick = { navController.navigate("mealCreate") { launchSingleTop = true } },
                    onEditClick = editMeal
                )
            }
            composable("mealCreate") {
                MealCreateScreen(
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() },
                    onCreated = { saved ->
                        navController.popBackStack()
                        flow.mealCreated(saved)
                    }
                )
            }
            // The user just ended a fast. Do not immediately offer to restart it.
            composable("mealAfterFast") {
                MealCreateScreen(
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                route = "mealEdit/{mealId}",
                arguments = listOf(navArgument("mealId") { type = NavType.LongType })
            ) { backStackEntry ->
                MealCreateScreen(
                    mealId = requireNotNull(backStackEntry.arguments).getLong("mealId"),
                    onSaved = { navController.popBackStack() },
                    onBack = { navController.popBackStack() }
                )
            }
            composable("fastingHistory") {
                key(flow.revision) { FastingHistoryScreen(flow = flow, onLogout = logout) }
            }
        }
        if (tabs.any { it.first == route }) {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                tabs.forEach { (target, label, iconId) ->
                    NavigationBarItem(
                        selected = route == target,
                        enabled = !flow.busy,
                        onClick = {
                            if (route != target) {
                                navController.navigate(target) {
                                    popUpTo("home") { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        },
                        icon = { LakeIcon(iconId) },
                        label = { Text(label) }
                    )
                }
            }
        }
    }
    BackHandler(enabled = flow.busy) { }
    if (flow.busy) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(
                dismissOnBackPress = false, dismissOnClickOutside = false
            )
        ) {
            Surface(shape = MaterialTheme.shapes.medium) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(14.dp))
                    Text("단식 상태 확인 중…")
                }
            }
        }
    }
    FastingSheet(flow)
}
