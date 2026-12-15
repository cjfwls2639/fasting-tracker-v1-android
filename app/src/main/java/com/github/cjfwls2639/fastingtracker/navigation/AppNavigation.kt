package com.github.cjfwls2639.fastingtracker.navigation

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
                        RetrofitClient.logout(tokenManager)
                    }
                }
            )
        }
        composable("mealList") {
            MealListScreen(
                onCreateClick = {
                    navController.navigate("mealCreate")
                },
                onEditClick = { mealId ->
                    navController.navigate("mealEdit/$mealId")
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

        composable(
            route = "mealEdit/{mealId}",
            arguments = listOf(
                navArgument("mealId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->

            val mealId = requireNotNull(
                backStackEntry.arguments
            ).getLong("mealId")

            MealCreateScreen(
                mealId = mealId,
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