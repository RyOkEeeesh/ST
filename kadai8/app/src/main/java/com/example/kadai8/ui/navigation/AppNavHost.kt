package com.example.kadai8.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.kadai8.data.GameRepositoryProvider
import com.example.kadai8.domain.cpu.CpuPlayer
import com.example.kadai8.domain.cpu.CpuPlayerFactory
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.repository.GamePreferencesRepository
import com.example.kadai8.ui.game.GameRoute
import com.example.kadai8.ui.game.GameViewModel
import com.example.kadai8.ui.home.HomeRoute
import com.example.kadai8.ui.home.HomeViewModel
import com.example.kadai8.ui.rules.RulesScreen
import com.example.kadai8.ui.settings.SettingsRoute
import com.example.kadai8.ui.settings.SettingsViewModel

object AppRoutes {
    const val HOME = "home"
    const val RULES = "rules"
    const val SETTINGS_PATTERN = "settings/{mode}"
    const val GAME_PATTERN =
        "game/{${GameViewModel.ARG_MODE}}/{${GameViewModel.ARG_N}}/{${GameViewModel.ARG_M}}" +
            "/{${GameViewModel.ARG_FIRST_TURN}}/{${GameViewModel.ARG_EXACT_MATCH}}" +
            "/{${GameViewModel.ARG_PLAYER_MARK}}/{${GameViewModel.ARG_CPU_DIFFICULTY}}"

    fun settings(mode: GameMode): String = "settings/${mode.name}"

    fun game(mode: GameMode, settings: GameSettings): String {
        val s = settings.normalized()
        return "game/${mode.name}/${s.n}/${s.m}/${s.firstTurnOption.name}" +
            "/${s.exactMatchOnly}/${s.playerMark.name}/${s.cpuDifficulty.name}"
    }
}

@Composable
fun MNarabeApp(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    repository: GamePreferencesRepository? = null,
    cpuPlayerProvider: (CpuDifficulty) -> CpuPlayer = { CpuPlayerFactory.create(it) },
    minCpuDelayMs: Long = GameViewModel.DEFAULT_MIN_CPU_DELAY_MS,
) {
    val context = LocalContext.current
    val activeRepository = remember(repository, context) {
        repository ?: GameRepositoryProvider.get(context)
    }

    NavHost(
        navController = navController,
        startDestination = AppRoutes.HOME,
        modifier = modifier,
    ) {
        composable(route = AppRoutes.HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.provideFactory(activeRepository),
            )
            HomeRoute(
                viewModel = homeViewModel,
                onNavigateToSettings = { mode ->
                    navController.navigate(AppRoutes.settings(mode))
                },
                onNavigateToRules = {
                    navController.navigate(AppRoutes.RULES)
                },
            )
        }

        composable(
            route = AppRoutes.SETTINGS_PATTERN,
            arguments = listOf(
                navArgument("mode") { type = NavType.StringType },
            ),
        ) { backStackEntry ->
            val modeArg = backStackEntry.arguments?.getString("mode")
            val mode = modeArg?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
                ?: GameMode.LOCAL
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.provideFactory(
                    gameMode = mode,
                    repository = activeRepository,
                ),
            )
            SettingsRoute(
                viewModel = settingsViewModel,
                onBack = { navController.popBackStack() },
                onStartGame = { selectedMode, currentSettings ->
                    navController.navigate(AppRoutes.game(selectedMode, currentSettings))
                },
            )
        }

        composable(
            route = AppRoutes.GAME_PATTERN,
            arguments = listOf(
                navArgument(GameViewModel.ARG_MODE) { type = NavType.StringType },
                navArgument(GameViewModel.ARG_N) { type = NavType.IntType },
                navArgument(GameViewModel.ARG_M) { type = NavType.IntType },
                navArgument(GameViewModel.ARG_FIRST_TURN) { type = NavType.StringType },
                navArgument(GameViewModel.ARG_EXACT_MATCH) { type = NavType.BoolType },
                navArgument(GameViewModel.ARG_PLAYER_MARK) { type = NavType.StringType },
                navArgument(GameViewModel.ARG_CPU_DIFFICULTY) { type = NavType.StringType },
            ),
        ) {
            val gameViewModel: GameViewModel = viewModel(
                factory = GameViewModel.provideFactory(
                    repository = activeRepository,
                    cpuPlayerProvider = cpuPlayerProvider,
                    minCpuDelayMs = minCpuDelayMs,
                ),
            )
            GameRoute(
                viewModel = gameViewModel,
                onNavigateToSettings = {
                    navController.popBackStack()
                },
                onNavigateToHome = {
                    navController.popBackStack(route = AppRoutes.HOME, inclusive = false)
                },
            )
        }

        composable(route = AppRoutes.RULES) {
            RulesScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
