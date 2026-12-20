package com.nikhil.games

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.UserPreferences
import com.nikhil.games.ui.screens.AboutScreen
import com.nikhil.games.ui.screens.BreakoutGameScreen
import com.nikhil.games.ui.screens.ForceUpdateScreen
import com.nikhil.games.ui.screens.HomeScreen
import com.nikhil.games.ui.screens.MinesweeperGameScreen
import com.nikhil.games.ui.screens.NameEntryScreen
import com.nikhil.games.ui.screens.SnakeGameScreen
import com.nikhil.games.ui.screens.SpaceDodgeGameScreen
import com.nikhil.games.ui.screens.SudokuGameScreen
import com.nikhil.games.ui.screens.TetrisGameScreen
import com.nikhil.games.ui.screens.UpdateDialog
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.GamesTheme
import com.nikhil.games.ui.viewmodel.MainViewModel
import com.nikhil.games.ui.viewmodel.UpdateState

enum class AppScreen {
    NAME_ENTRY,
    HOME,
    ABOUT,
    SNAKE,
    TETRUS,
    BREAKOUT,
    SPACE_DODGE,
    MINESWEEPER,
    SUDOKU
}

class MainActivity : ComponentActivity() {
    private lateinit var userPreferences: UserPreferences
    private val soundManager = SoundManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userPreferences = UserPreferences(this)
        soundManager.isSoundEnabled = userPreferences.isSoundEnabled

        // Hide notification bar completely for full immersive arcade experience
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.statusBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        setContent {
            GamesTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = ArcadeDarkBg
                ) {
                    ArcadeAppContainer(
                        userPreferences = userPreferences,
                        soundManager = soundManager,
                        onExitApp = { finish() }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        soundManager.release()
    }
}

@Composable
fun ArcadeAppContainer(
    userPreferences: UserPreferences,
    soundManager: SoundManager,
    onExitApp: () -> Unit
) {
    val context = LocalContext.current
    val mainViewModel: MainViewModel = viewModel()
    val updateState by mainViewModel.updateState.collectAsState()
    val gameStateStore = remember(context) { GameStateStore(context) }

    val currentVersionCode = remember(context) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (_: Exception) {
            1
        }
    }

    val currentVersionName = remember(context) {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.0"
        } catch (_: Exception) {
            "1.0"
        }
    }

    var isSoundEnabled by remember { mutableStateOf(userPreferences.isSoundEnabled) }
    var userName by remember { mutableStateOf(userPreferences.userName) }

    val initialScreen = remember {
        if (userName.isBlank()) {
            AppScreen.NAME_ENTRY
        } else {
            try {
                AppScreen.valueOf(userPreferences.lastAppScreenName)
            } catch (_: Exception) {
                AppScreen.HOME
            }
        }
    }
    var currentScreen by remember { mutableStateOf(initialScreen) }

    LaunchedEffect(currentScreen) {
        if (currentScreen != AppScreen.NAME_ENTRY) {
            userPreferences.lastAppScreenName = currentScreen.name
        }
    }

    var snakeHighScore by remember { mutableIntStateOf(userPreferences.snakeHighScore) }
    var tetrusHighScore by remember { mutableIntStateOf(userPreferences.tetrusHighScore) }
    var breakoutHighScore by remember { mutableIntStateOf(userPreferences.breakoutHighScore) }
    var spaceDodgeHighScore by remember { mutableIntStateOf(userPreferences.spaceDodgeHighScore) }
    var minesweeperHighScore by remember { mutableIntStateOf(userPreferences.minesweeperHighScore) }
    var sudokuHighScore by remember { mutableIntStateOf(userPreferences.sudokuHighScore) }

    // Automatic check for updates on startup
    LaunchedEffect(Unit) {
        mainViewModel.checkForUpdate(currentVersionCode = currentVersionCode, isManualCheck = false)
    }

    // Resume lifecycle observer to update state when returning to app
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                mainViewModel.checkResumeState(context, currentVersionCode)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // System Back Button Handling
    BackHandler(enabled = true) {
        when (currentScreen) {
            AppScreen.SNAKE, AppScreen.TETRUS, AppScreen.BREAKOUT, AppScreen.SPACE_DODGE, AppScreen.MINESWEEPER, AppScreen.SUDOKU, AppScreen.ABOUT -> {
                currentScreen = AppScreen.HOME
            }
            AppScreen.NAME_ENTRY -> {
                if (userPreferences.isNameSaved) {
                    currentScreen = AppScreen.HOME
                } else {
                    onExitApp()
                }
            }
            AppScreen.HOME -> {
                onExitApp()
            }
        }
    }

    // Handle Update Dialogs & Force Update Screen
    when (val currentUpdateState = updateState) {
        is UpdateState.ForceUpdateRequired -> {
            ForceUpdateScreen(
                updateInfo = currentUpdateState.updateInfo,
                downloadProgress = null,
                onUpdateClick = { mainViewModel.startDownload(context, currentUpdateState.updateInfo) }
            )
            return
        }
        is UpdateState.UpdateAvailable -> {
            UpdateDialog(
                updateInfo = currentUpdateState.updateInfo,
                downloadProgress = null,
                onUpdateClick = { mainViewModel.startDownload(context, currentUpdateState.updateInfo) },
                onDismissClick = { mainViewModel.dismissUpdateDialog() }
            )
        }
        is UpdateState.Downloading -> {
            val info = currentUpdateState.updateInfo
            if (info != null && info.forceUpdate) {
                ForceUpdateScreen(
                    updateInfo = info,
                    downloadProgress = currentUpdateState.progress,
                    onUpdateClick = {}
                )
                return
            } else if (info != null) {
                UpdateDialog(
                    updateInfo = info,
                    downloadProgress = currentUpdateState.progress,
                    onUpdateClick = {},
                    onDismissClick = {}
                )
            }
        }
        is UpdateState.ReadyToInstall -> {
            val info = currentUpdateState.updateInfo
            if (info.forceUpdate) {
                ForceUpdateScreen(
                    updateInfo = info,
                    downloadProgress = null,
                    isReadyToInstall = true,
                    onUpdateClick = { mainViewModel.installDownloadedApk(context, info, currentUpdateState.apkFile) }
                )
                return
            } else {
                UpdateDialog(
                    updateInfo = info,
                    downloadProgress = null,
                    isReadyToInstall = true,
                    onUpdateClick = { mainViewModel.installDownloadedApk(context, info, currentUpdateState.apkFile) },
                    onDismissClick = { mainViewModel.dismissUpdateDialog() }
                )
            }
        }
        is UpdateState.Error -> {
            val info = currentUpdateState.updateInfo
            if (info != null) {
                com.nikhil.games.ui.screens.UpdateErrorDialog(
                    errorMessage = currentUpdateState.message,
                    onRetryClick = { mainViewModel.startDownload(context, info) },
                    onDismissClick = { mainViewModel.dismissUpdateDialog() }
                )
            }
        }
        else -> {}
    }

    when (currentScreen) {
        AppScreen.NAME_ENTRY -> {
            NameEntryScreen(
                initialName = userName,
                onNameSubmitted = { newName ->
                    userPreferences.userName = newName
                    userName = newName
                    currentScreen = AppScreen.HOME
                },
                soundManager = soundManager
            )
        }

        AppScreen.HOME -> {
            HomeScreen(
                userName = userName,
                snakeHighScore = snakeHighScore,
                tetrusHighScore = tetrusHighScore,
                breakoutHighScore = breakoutHighScore,
                spaceDodgeHighScore = spaceDodgeHighScore,
                minesweeperHighScore = minesweeperHighScore,
                sudokuHighScore = sudokuHighScore,
                isSoundEnabled = isSoundEnabled,
                onToggleSound = {
                    val newState = !isSoundEnabled
                    isSoundEnabled = newState
                    userPreferences.isSoundEnabled = newState
                    soundManager.isSoundEnabled = newState
                },
                onChangeNameClicked = {
                    currentScreen = AppScreen.NAME_ENTRY
                },
                onOpenAbout = {
                    currentScreen = AppScreen.ABOUT
                },
                onStartSnake = { currentScreen = AppScreen.SNAKE },
                onStartTetrus = { currentScreen = AppScreen.TETRUS },
                onStartBreakout = { currentScreen = AppScreen.BREAKOUT },
                onStartSpaceDodge = { currentScreen = AppScreen.SPACE_DODGE },
                onStartMinesweeper = { currentScreen = AppScreen.MINESWEEPER },
                onStartSudoku = { currentScreen = AppScreen.SUDOKU },
                soundManager = soundManager
            )
        }

        AppScreen.ABOUT -> {
            AboutScreen(
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                updateState = updateState,
                onCheckForUpdates = { mainViewModel.checkForUpdate(currentVersionCode = currentVersionCode, isManualCheck = true) },
                onStartDownload = { downloadUrl -> mainViewModel.startDownload(context, downloadUrl) },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager
            )
        }

        AppScreen.SNAKE -> {
            SnakeGameScreen(
                highScore = snakeHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > snakeHighScore) {
                        userPreferences.snakeHighScore = newScore
                        snakeHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }

        AppScreen.TETRUS -> {
            TetrisGameScreen(
                highScore = tetrusHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > tetrusHighScore) {
                        userPreferences.tetrusHighScore = newScore
                        tetrusHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }

        AppScreen.BREAKOUT -> {
            BreakoutGameScreen(
                highScore = breakoutHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > breakoutHighScore) {
                        userPreferences.breakoutHighScore = newScore
                        breakoutHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }

        AppScreen.SPACE_DODGE -> {
            SpaceDodgeGameScreen(
                highScore = spaceDodgeHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > spaceDodgeHighScore) {
                        userPreferences.spaceDodgeHighScore = newScore
                        spaceDodgeHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }

        AppScreen.MINESWEEPER -> {
            MinesweeperGameScreen(
                highScore = minesweeperHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > minesweeperHighScore) {
                        userPreferences.minesweeperHighScore = newScore
                        minesweeperHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }

        AppScreen.SUDOKU -> {
            SudokuGameScreen(
                highScore = sudokuHighScore,
                onScoreUpdated = { newScore ->
                    if (newScore > sudokuHighScore) {
                        userPreferences.sudokuHighScore = newScore
                        sudokuHighScore = newScore
                    }
                },
                onBackToHome = { currentScreen = AppScreen.HOME },
                soundManager = soundManager,
                gameStateStore = gameStateStore
            )
        }
    }
}
