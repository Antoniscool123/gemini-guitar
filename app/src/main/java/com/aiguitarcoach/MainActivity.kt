package com.aiguitarcoach

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aiguitarcoach.data.AppSettings
import com.aiguitarcoach.di.AppContainer
import com.aiguitarcoach.ui.coach.CoachScreen
import com.aiguitarcoach.ui.coach.CoachViewModel
import com.aiguitarcoach.ui.navigation.AppRoutes
import com.aiguitarcoach.ui.navigation.FloatingNavBar
import com.aiguitarcoach.ui.navigation.MainNavDestination
import com.aiguitarcoach.ui.practice.PracticeScreen
import com.aiguitarcoach.ui.practice.PracticeViewModel
import com.aiguitarcoach.ui.progress.ProgressScreen
import com.aiguitarcoach.ui.progress.ProgressViewModel
import com.aiguitarcoach.ui.settings.SettingsScreen
import com.aiguitarcoach.ui.settings.SettingsViewModel
import com.aiguitarcoach.ui.theme.GuitarCoachTheme
import com.aiguitarcoach.ui.tuner.TunerScreen
import com.aiguitarcoach.ui.tuner.TunerViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        val container = (application as GuitarCoachApp).container

        setContent {
            val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
            GuitarCoachTheme(themeMode = settings.themeMode, dynamicColor = false) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    GuitarCoachNavRoot(container = container, settings = settings)
                }
            }
        }
    }
}

@Composable
private fun GuitarCoachNavRoot(
    container: AppContainer,
    settings: AppSettings
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.COACH

    val coachVm: CoachViewModel = viewModel(factory = remember(container) { CoachViewModel.factory(container) })
    val practiceVm: PracticeViewModel = viewModel(factory = remember(container) { PracticeViewModel.factory(container) })
    val tunerVm: TunerViewModel = viewModel(factory = remember(container) { TunerViewModel.factory(container) })
    val progressVm: ProgressViewModel = viewModel(factory = remember(container) { ProgressViewModel.factory(container) })
    val settingsVm: SettingsViewModel = viewModel(factory = remember(container) { SettingsViewModel.factory(container) })

    val coachUi by coachVm.uiState.collectAsState()
    val practiceUi by practiceVm.uiState.collectAsState()

    val showFloatingBar = currentRoute != AppRoutes.SETTINGS &&
        !(currentRoute == AppRoutes.PRACTICE && practiceUi.isActiveSession)

    val activeDestination = when (currentRoute) {
        AppRoutes.COACH -> MainNavDestination.COACH
        AppRoutes.PRACTICE -> MainNavDestination.PRACTICE
        AppRoutes.TUNER -> MainNavDestination.TUNER
        AppRoutes.PROGRESS -> MainNavDestination.PROGRESS
        else -> MainNavDestination.COACH
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = AppRoutes.COACH,
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(140)) }
        ) {
            composable(AppRoutes.COACH) {
                CoachScreen(
                    viewModel = coachVm,
                    settings = settings,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onStartRecommended = { exerciseId ->
                        container.openPracticeWithExercise(exerciseId, loopWeakest = false)
                        navController.navigate(AppRoutes.PRACTICE) {
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(AppRoutes.PRACTICE) {
                PracticeScreen(
                    viewModel = practiceVm,
                    settings = settings,
                    onOpenTuner = {
                        navController.navigate(AppRoutes.TUNER) {
                            launchSingleTop = true
                        }
                    },
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onAskCoachWithSession = { record ->
                        container.sendSessionToCoach(record)
                        navController.navigate(AppRoutes.COACH) {
                            popUpTo(AppRoutes.COACH) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AppRoutes.TUNER) {
                TunerScreen(
                    viewModel = tunerVm,
                    settings = settings,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) }
                )
            }
            composable(AppRoutes.PROGRESS) {
                ProgressScreen(
                    viewModel = progressVm,
                    onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                    onOpenExercise = { exerciseId, loopWeak ->
                        container.openPracticeWithExercise(exerciseId, loopWeakest = loopWeak)
                        navController.navigate(AppRoutes.PRACTICE) {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                route = AppRoutes.SETTINGS,
                enterTransition = {
                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Left, tween(240)) + fadeIn(tween(180))
                },
                exitTransition = {
                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Right, tween(220)) + fadeOut(tween(160))
                }
            ) {
                SettingsScreen(
                    viewModel = settingsVm,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        FloatingNavBar(
            currentDestination = activeDestination,
            visible = showFloatingBar,
            hideWhenKeyboardOpen = true,
            isAiStreaming = coachUi.isStreaming,
            onSelect = { dest ->
                navController.navigate(dest.route) {
                    popUpTo(AppRoutes.COACH) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}
