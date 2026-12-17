package com.github.cjfwls2639.fastingtracker.navigation

import androidx.compose.foundation.layout.*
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
import com.github.cjfwls2639.fastingtracker.network.RetrofitClient
import androidx.navigation.NavType
import androidx.navigation.navArgument

@Composable
fun AppScreen() {
    val context = LocalContext.current

    val tokenManager = remember {
        TokenManager(context)
    }

    val token by tokenManager.token.collectAsState(initial = null)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
                if (token == null) LoginScreen() else LoggedInScreen()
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

    var changingFast by remember { mutableStateOf(false) }
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val tabs = listOf(
        Triple("home", "홈", R.drawable.lake_home),
        Triple("mealList", "식사 기록", R.drawable.lake_fork),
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
                HomeScreen(
                    onBusy = { changingFast = it },
                    onAddMeal = { navController.navigate("mealCreate") { launchSingleTop = true } },
                    onLogout = logout
                )
            }
            composable("mealList") {
                MealListScreen(
                    onCreateClick = { navController.navigate("mealCreate") { launchSingleTop = true } },
                    onEditClick = { mealId -> navController.navigate("mealEdit/$mealId") }
                )
            }
            composable("mealCreate") {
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
            composable("fastingHistory") { FastingHistoryScreen(onLogout = logout) }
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
                        enabled = !changingFast,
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
}
