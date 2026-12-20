package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.MineCellStateData
import com.nikhil.games.data.MineHintStateData
import com.nikhil.games.data.MinesweeperStateData
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonOrange
import com.nikhil.games.ui.theme.NeonPink
import com.nikhil.games.ui.theme.NeonPurple
import com.nikhil.games.ui.theme.NeonRed
import com.nikhil.games.ui.theme.NeonYellow
import kotlinx.coroutines.delay
import kotlin.random.Random

data class MineCell(
    val row: Int,
    val col: Int,
    var isMine: Boolean = false,
    var adjacentMines: Int = 0,
    var isRevealed: Boolean = false,
    var isFlagged: Boolean = false,
    var isExplodedMine: Boolean = false
)

enum class MineInteractionMode { DIG, FLAG }

enum class HintType { SAFE_DIG, FLAG_MINE, GUESS_SAFE }

data class MineHint(
    val row: Int,
    val col: Int,
    val type: HintType,
    val explanation: String
)

data class LevelConfig(val rows: Int, val cols: Int, val mines: Int)

fun getLevelConfig(level: Int): LevelConfig {
    return when (level) {
        1 -> LevelConfig(rows = 8, cols = 4, mines = 5)
        2 -> LevelConfig(rows = 16, cols = 8, mines = 20)
        else -> LevelConfig(rows = 24, cols = 12, mines = 45)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinesweeperGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val savedState = remember { gameStateStore?.loadMinesweeperState() }

    var level by remember { mutableIntStateOf(savedState?.level ?: 1) }
    var levelConfig by remember(level) { mutableStateOf(getLevelConfig(level)) }

    var isFirstClick by remember { mutableStateOf(savedState?.isFirstClick ?: true) }
    var grid by remember {
        mutableStateOf(
            savedState?.grid?.map { row ->
                row.map { cell ->
                    MineCell(
                        row = cell.row,
                        col = cell.col,
                        isMine = cell.isMine,
                        adjacentMines = cell.adjacentMines,
                        isRevealed = cell.isRevealed,
                        isFlagged = cell.isFlagged,
                        isExplodedMine = cell.isExplodedMine
                    )
                }
            } ?: generateMineGrid(levelConfig.rows, levelConfig.cols, levelConfig.mines)
        )
    }
    var interactionMode by remember {
        mutableStateOf(
            savedState?.interactionMode?.let { try { MineInteractionMode.valueOf(it) } catch (_: Exception) { null } }
                ?: MineInteractionMode.DIG
        )
    }

    var hintsLeft by remember { mutableIntStateOf(savedState?.hintsLeft ?: 4) }
    var scansLeft by remember { mutableIntStateOf(savedState?.scansLeft ?: 4) }
    var isScanningCompletedBlocks by remember { mutableStateOf(false) }

    var score by remember { mutableIntStateOf(savedState?.score ?: 0) }
    var status by remember {
        mutableStateOf(
            savedState?.status?.let {
                try {
                    val parsed = GameStatus.valueOf(it)
                    if (parsed == GameStatus.RUNNING) GameStatus.PAUSED else parsed
                } catch (_: Exception) { null }
            } ?: GameStatus.READY
        )
    }
    var activeHint by remember {
        mutableStateOf<MineHint?>(
            savedState?.activeHint?.let { h ->
                MineHint(
                    row = h.row,
                    col = h.col,
                    type = try { HintType.valueOf(h.type) } catch (_: Exception) { HintType.SAFE_DIG },
                    explanation = h.explanation
                )
            }
        )
    }

    fun saveCurrentState() {
        if (gameStateStore == null) return
        val state = MinesweeperStateData(
            level = level,
            isFirstClick = isFirstClick,
            grid = grid.map { row ->
                row.map { cell ->
                    MineCellStateData(
                        row = cell.row,
                        col = cell.col,
                        isMine = cell.isMine,
                        adjacentMines = cell.adjacentMines,
                        isRevealed = cell.isRevealed,
                        isFlagged = cell.isFlagged,
                        isExplodedMine = cell.isExplodedMine
                    )
                }
            },
            interactionMode = interactionMode.name,
            hintsLeft = hintsLeft,
            scansLeft = scansLeft,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name,
            activeHint = activeHint?.let {
                MineHintStateData(row = it.row, col = it.col, type = it.type.name, explanation = it.explanation)
            }
        )
        gameStateStore.saveMinesweeperState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(level, isFirstClick, grid, interactionMode, hintsLeft, scansLeft, score, status, activeHint) {
        saveCurrentState()
    }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    LaunchedEffect(isScanningCompletedBlocks) {
        if (isScanningCompletedBlocks) {
            delay(1800L)
            isScanningCompletedBlocks = false
        }
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        level = 1
        levelConfig = getLevelConfig(1)
        isFirstClick = true
        grid = generateMineGrid(levelConfig.rows, levelConfig.cols, levelConfig.mines)
        hintsLeft = 4
        scansLeft = 4
        isScanningCompletedBlocks = false
        score = 0
        activeHint = null
        status = GameStatus.RUNNING
    }

    fun revealCell(r: Int, c: Int) {
        if (isScanningCompletedBlocks) return

        if (status != GameStatus.RUNNING) {
            if (status == GameStatus.READY) {
                status = GameStatus.RUNNING
            } else return
        }

        activeHint = null

        var currentGrid = grid
        if (currentGrid[r][c].isFlagged) {
            return
        }

        if (isFirstClick) {
            isFirstClick = false
            val existingFlags = currentGrid.flatten().filter { it.isFlagged }.map { Point(it.row, it.col) }.toSet()
            currentGrid = generateMineGrid(levelConfig.rows, levelConfig.cols, levelConfig.mines, firstClickRow = r, firstClickCol = c, existingFlags = existingFlags)
        }

        val cell = currentGrid[r][c]
        if (cell.isRevealed || cell.isFlagged) {
            grid = currentGrid
            return
        }

        val newGrid = currentGrid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()

        if (cell.isMine) {
            // Hit a mine!
            newGrid[r][c].isExplodedMine = true
            for (row in newGrid) {
                for (item in row) {
                    if (item.isMine) item.isRevealed = true
                }
            }
            grid = newGrid
            status = GameStatus.GAME_OVER
            soundManager?.playSound(SoundEffect.EXPLOSION)
            onScoreUpdated(score)
            return
        }

        // Flood fill reveal empty cells
        fun floodFill(row: Int, col: Int) {
            if (row !in 0 until levelConfig.rows || col !in 0 until levelConfig.cols) return
            val target = newGrid[row][col]
            if (target.isRevealed || target.isFlagged || target.isMine) return

            target.isRevealed = true
            score += 10

            if (target.adjacentMines == 0) {
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr != 0 || dc != 0) {
                            floodFill(row + dr, col + dc)
                        }
                    }
                }
            }
        }

        floodFill(r, c)
        soundManager?.playSound(SoundEffect.DIG)

        // Check victory condition
        val unrevealedNonMines = newGrid.flatten().count { !it.isMine && !it.isRevealed }
        if (unrevealedNonMines == 0) {
            // Auto flag remaining mines
            for (row in newGrid) {
                for (item in row) {
                    if (item.isMine) item.isFlagged = true
                }
            }
            score += 500 * level
            soundManager?.playSound(SoundEffect.VICTORY)
            onScoreUpdated(score)

            if (level < 3) {
                level += 1
                levelConfig = getLevelConfig(level)
                isFirstClick = true
                grid = generateMineGrid(levelConfig.rows, levelConfig.cols, levelConfig.mines)
                hintsLeft = 4
                scansLeft = 4
                isScanningCompletedBlocks = false
                activeHint = null
            } else {
                grid = newGrid
                status = GameStatus.GAME_OVER
            }
            return
        }

        grid = newGrid
        onScoreUpdated(score)
    }

    fun chordCell(r: Int, c: Int) {
        if (isScanningCompletedBlocks) return
        if (status != GameStatus.RUNNING) return
        activeHint = null
        val cell = grid[r][c]
        if (!cell.isRevealed || cell.adjacentMines == 0) return

        var flaggedNeighbors = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until levelConfig.rows && nc in 0 until levelConfig.cols) {
                    if (grid[nr][nc].isFlagged) flaggedNeighbors++
                }
            }
        }

        if (flaggedNeighbors == cell.adjacentMines) {
            var hitMine = false
            val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()

            fun floodFill(row: Int, col: Int) {
                if (row !in 0 until levelConfig.rows || col !in 0 until levelConfig.cols) return
                val target = newGrid[row][col]
                if (target.isRevealed || target.isFlagged) return

                if (target.isMine) {
                    hitMine = true
                    target.isExplodedMine = true
                    return
                }

                target.isRevealed = true
                score += 10

                if (target.adjacentMines == 0) {
                    for (dr in -1..1) {
                        for (dc in -1..1) {
                            if (dr != 0 || dc != 0) {
                                floodFill(row + dr, col + dc)
                            }
                        }
                    }
                }
            }

            for (dr in -1..1) {
                for (dc in -1..1) {
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0 until levelConfig.rows && nc in 0 until levelConfig.cols) {
                        if (!newGrid[nr][nc].isRevealed && !newGrid[nr][nc].isFlagged) {
                            floodFill(nr, nc)
                        }
                    }
                }
            }

            if (hitMine) {
                for (row in newGrid) {
                    for (item in row) {
                        if (item.isMine) item.isRevealed = true
                    }
                }
                grid = newGrid
                status = GameStatus.GAME_OVER
                soundManager?.playSound(SoundEffect.EXPLOSION)
                onScoreUpdated(score)
                return
            }

            val unrevealedNonMines = newGrid.flatten().count { !it.isMine && !it.isRevealed }
            if (unrevealedNonMines == 0) {
                for (row in newGrid) {
                    for (item in row) {
                        if (item.isMine) item.isFlagged = true
                    }
                }
                score += 500 * level
                soundManager?.playSound(SoundEffect.VICTORY)
                onScoreUpdated(score)

                if (level < 3) {
                    level += 1
                    levelConfig = getLevelConfig(level)
                    isFirstClick = true
                    grid = generateMineGrid(levelConfig.rows, levelConfig.cols, levelConfig.mines)
                    hintsLeft = 4
                    scansLeft = 4
                    isScanningCompletedBlocks = false
                    activeHint = null
                } else {
                    grid = newGrid
                    status = GameStatus.GAME_OVER
                }
                return
            }

            grid = newGrid
            soundManager?.playSound(SoundEffect.DIG)
            onScoreUpdated(score)
        }
    }

    fun toggleFlag(r: Int, c: Int) {
        if (isScanningCompletedBlocks) return
        if (status != GameStatus.RUNNING && status != GameStatus.READY) return
        if (status == GameStatus.READY) status = GameStatus.RUNNING
        activeHint = null

        val cell = grid[r][c]
        if (cell.isRevealed) {
            chordCell(r, c)
            return
        }

        val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()
        newGrid[r][c].isFlagged = !newGrid[r][c].isFlagged
        soundManager?.playSound(SoundEffect.FLAG)
        grid = newGrid
    }

    fun handleCellClick(r: Int, c: Int) {
        if (isScanningCompletedBlocks) return
        val cell = grid[r][c]
        if (activeHint != null && activeHint?.row == r && activeHint?.col == c) {
            val hint = activeHint!!
            if (hintsLeft > 0) {
                hintsLeft--
                if (hint.type == HintType.FLAG_MINE) {
                    toggleFlag(r, c)
                } else {
                    revealCell(r, c)
                }
            }
            return
        }

        if (cell.isRevealed) {
            chordCell(r, c)
        } else if (interactionMode == MineInteractionMode.DIG) {
            revealCell(r, c)
        } else {
            toggleFlag(r, c)
        }
    }

    fun triggerSmartHint() {
        if (isScanningCompletedBlocks || hintsLeft <= 0) return
        if (status == GameStatus.READY) {
            status = GameStatus.RUNNING
        }
        if (status != GameStatus.RUNNING) return

        val currentHint = activeHint
        if (currentHint != null) {
            hintsLeft--
            if (currentHint.type == HintType.FLAG_MINE) {
                toggleFlag(currentHint.row, currentHint.col)
            } else {
                revealCell(currentHint.row, currentHint.col)
            }
        } else {
            val newHint = findSmartHint(grid)
            if (newHint != null) {
                hintsLeft--
                activeHint = newHint
                soundManager?.playSound(SoundEffect.CLICK)
            }
        }
    }

    fun triggerCompletedBlocksScan() {
        if (isScanningCompletedBlocks || scansLeft <= 0) return
        if (status == GameStatus.READY) status = GameStatus.RUNNING
        if (status != GameStatus.RUNNING) return

        scansLeft--
        isScanningCompletedBlocks = true
        soundManager?.playSound(SoundEffect.CLICK)
    }

    val flaggedCount = grid.flatten().count { it.isFlagged }
    val remainingMines = (levelConfig.mines - flaggedCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MINESWEEPER",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NeonPink
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        restartGame()
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Restart",
                        tint = NeonPink
                    )
                }

                IconButton(
                    onClick = {
                        status = when (status) {
                            GameStatus.RUNNING -> GameStatus.PAUSED
                            GameStatus.PAUSED -> GameStatus.RUNNING
                            else -> status
                        }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = "Pause",
                        tint = NeonYellow
                    )
                }
            }
        }

        // Info Row: SCORE, MINES, HIGH (Value on top, label just below)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$score", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                Text(text = "SCORE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$remainingMines", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonRed)
                Text(text = "MINES", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Dynamic Level Grid Board Canvas
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxW = maxWidth
            val maxH = maxHeight
            val cellW = maxW / levelConfig.cols
            val cellH = maxH / levelConfig.rows
            val cellSize = minOf(cellW, cellH)
            val boardW = cellSize * levelConfig.cols
            val boardH = cellSize * levelConfig.rows
            val fontSizeCell = (cellSize.value * 0.45f).coerceIn(10f, 16f).sp

            Box(
                modifier = Modifier
                    .size(boardW, boardH)
                    .border(1.5.dp, NeonPink.copy(alpha = 0.6f), RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    for (r in 0 until levelConfig.rows) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cellSize),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            for (c in 0 until levelConfig.cols) {
                                val cell = grid[r][c]
                                val isHinted = activeHint != null && activeHint?.row == r && activeHint?.col == c

                                var isReadyToChord = false
                                if (cell.isRevealed && cell.adjacentMines > 0) {
                                    var flaggedNeighbors = 0
                                    for (dr in -1..1) {
                                        for (dc in -1..1) {
                                            val nr = r + dr
                                            val nc = c + dc
                                            if (nr in 0 until levelConfig.rows && nc in 0 until levelConfig.cols && grid[nr][nc].isFlagged) {
                                                flaggedNeighbors++
                                            }
                                        }
                                    }
                                    isReadyToChord = (flaggedNeighbors == cell.adjacentMines)
                                }

                                val isCompletedBlockHighlight = isScanningCompletedBlocks && isReadyToChord

                                val cellBg = when {
                                    isCompletedBlockHighlight -> NeonGreen.copy(alpha = 0.45f)
                                    isHinted && activeHint?.type == HintType.FLAG_MINE -> Color(0xFF661122)
                                    isHinted && activeHint?.type == HintType.SAFE_DIG -> Color(0xFF116633)
                                    isHinted && activeHint?.type == HintType.GUESS_SAFE -> Color(0xFF665511)
                                    cell.isRevealed && cell.isExplodedMine -> NeonRed
                                    cell.isRevealed && cell.isMine -> Color(0xFF522232)
                                    cell.isRevealed -> Color(0xFF2C2C44)
                                    else -> Color(0xFF383858)
                                }

                                val numColor = when (cell.adjacentMines) {
                                    1 -> NeonCyan
                                    2 -> NeonGreen
                                    3 -> NeonYellow
                                    4 -> NeonOrange
                                    5 -> NeonPink
                                    else -> NeonPurple
                                }

                                val modifierBase = Modifier
                                    .size(cellSize)
                                    .background(cellBg)
                                    .border(0.5.dp, Color(0xFF202034), RectangleShape)

                                val modifierStyled = if (isCompletedBlockHighlight) {
                                    modifierBase.border(2.dp, NeonGreen, RectangleShape)
                                } else if (isHinted) {
                                    val borderColor = when (activeHint?.type) {
                                        HintType.FLAG_MINE -> NeonRed
                                        HintType.SAFE_DIG -> NeonGreen
                                        else -> NeonYellow
                                    }
                                    modifierBase.border(2.dp, borderColor, RectangleShape)
                                } else {
                                    modifierBase
                                }

                                Box(
                                    modifier = modifierStyled.combinedClickable(
                                        onClick = { handleCellClick(r, c) },
                                        onLongClick = { toggleFlag(r, c) }
                                    ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isHinted -> {
                                            val hintSymbol = when (activeHint?.type) {
                                                HintType.FLAG_MINE -> "🚩"
                                                HintType.SAFE_DIG -> "✨"
                                                else -> "💡"
                                            }
                                            Text(text = hintSymbol, fontSize = fontSizeCell)
                                        }

                                        cell.isRevealed && cell.isExplodedMine -> {
                                            Text(text = "💥", fontSize = fontSizeCell)
                                        }

                                        cell.isRevealed && cell.isMine -> {
                                            Text(text = "💣", fontSize = fontSizeCell)
                                        }

                                        cell.isRevealed && cell.adjacentMines > 0 -> {
                                            Text(
                                                text = "${cell.adjacentMines}",
                                                fontSize = fontSizeCell,
                                                fontWeight = FontWeight.Bold,
                                                color = numColor
                                            )
                                        }

                                        !cell.isRevealed && cell.isFlagged && status == GameStatus.GAME_OVER && !cell.isMine -> {
                                            Text(text = "❌", fontSize = fontSizeCell)
                                        }

                                        cell.isFlagged -> {
                                            Text(text = "🚩", fontSize = fontSizeCell)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Overlay dialog
            if (status != GameStatus.RUNNING) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.88f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isWin = grid.flatten().count { !it.isMine && !it.isRevealed } == 0 && grid.flatten().any { it.isRevealed } && level == 3
                        Text(
                            text = when {
                                status == GameStatus.READY -> "MINESWEEPER"
                                status == GameStatus.PAUSED -> "PAUSED"
                                isWin -> "YOU WIN! 🎉"
                                status == GameStatus.GAME_OVER -> "GAME OVER!"
                                else -> ""
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isWin) NeonGreen else if (status == GameStatus.GAME_OVER) NeonRed else NeonPink
                        )

                        if (status == GameStatus.GAME_OVER) {
                            Text(text = "Final Score: $score", fontSize = 16.sp, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                            if (score > highScore && score > 0) {
                                Text(text = "★ NEW HIGH SCORE! ★", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeonYellow, modifier = Modifier.padding(top = 4.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (status == GameStatus.PAUSED) {
                                    status = GameStatus.RUNNING
                                    soundManager?.playSound(SoundEffect.CLICK)
                                } else {
                                    restartGame()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPink, contentColor = Color.White)
                        ) {
                            Icon(
                                imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Refresh,
                                contentDescription = if (status == GameStatus.PAUSED) "Resume" else "Restart"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (status) {
                                    GameStatus.READY -> "START GAME"
                                    GameStatus.PAUSED -> "RESUME"
                                    else -> "PLAY AGAIN"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Smart Hint Explanation Banner (if hint is active)
        if (activeHint != null && status == GameStatus.RUNNING) {
            val hint = activeHint!!
            val bannerBg = when (hint.type) {
                HintType.FLAG_MINE -> Color(0xFF44111E)
                HintType.SAFE_DIG -> Color(0xFF114422)
                HintType.GUESS_SAFE -> Color(0xFF443811)
            }
            val bannerBorder = when (hint.type) {
                HintType.FLAG_MINE -> NeonRed
                HintType.SAFE_DIG -> NeonGreen
                HintType.GUESS_SAFE -> NeonYellow
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = bannerBg),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .border(1.dp, bannerBorder, shape = RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = hint.explanation,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                    )

                    Button(
                        onClick = { triggerSmartHint() },
                        colors = ButtonDefaults.buttonColors(containerColor = bannerBorder, contentColor = Color.Black),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.height(28.dp),
                        enabled = hintsLeft > 0 && !isScanningCompletedBlocks
                    ) {
                        Text("APPLY ⚡", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Interaction Mode Toggle Bar (DIG, HINT, SCAN, FLAG)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { interactionMode = MineInteractionMode.DIG },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (interactionMode == MineInteractionMode.DIG) NeonCyan else ArcadeCardBg,
                    contentColor = if (interactionMode == MineInteractionMode.DIG) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp).padding(end = 2.dp),
                enabled = !isScanningCompletedBlocks
            ) {
                Icon(Icons.Default.Build, contentDescription = "Dig", modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("DIG", fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = { triggerSmartHint() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeHint != null) NeonYellow else ArcadeCardBg,
                    contentColor = if (activeHint != null) Color.Black else NeonYellow,
                    disabledContainerColor = ArcadeCardBg.copy(alpha = 0.5f),
                    disabledContentColor = Color.Gray
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp).padding(horizontal = 2.dp),
                enabled = hintsLeft > 0 && !isScanningCompletedBlocks
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = "Hint", modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("HINT ($hintsLeft)", fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = { triggerCompletedBlocksScan() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isScanningCompletedBlocks) NeonGreen else ArcadeCardBg,
                    contentColor = if (isScanningCompletedBlocks) Color.Black else NeonGreen,
                    disabledContainerColor = ArcadeCardBg.copy(alpha = 0.5f),
                    disabledContentColor = Color.Gray
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp).padding(horizontal = 2.dp),
                enabled = scansLeft > 0 && !isScanningCompletedBlocks
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Scan", modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("SCAN ($scansLeft)", fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }

            Button(
                onClick = { interactionMode = MineInteractionMode.FLAG },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (interactionMode == MineInteractionMode.FLAG) NeonRed else ArcadeCardBg,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(42.dp).padding(start = 2.dp),
                enabled = !isScanningCompletedBlocks
            ) {
                Icon(Icons.Default.Flag, contentDescription = "Flag", modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text("FLAG", fontWeight = FontWeight.Bold, fontSize = 10.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

fun findSmartHint(grid: List<List<MineCell>>): MineHint? {
    val rows = grid.size
    if (rows == 0) return null
    val cols = grid[0].size

    fun getNeighbors(r: Int, c: Int): List<MineCell> {
        val result = mutableListOf<MineCell>()
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) {
                    result.add(grid[nr][nc])
                }
            }
        }
        return result
    }

    // 1. Single-cell deductions
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val cell = grid[r][c]
            if (!cell.isRevealed || cell.adjacentMines == 0) continue

            val neighbors = getNeighbors(r, c)
            val unrevealed = neighbors.filter { !it.isRevealed && !it.isFlagged }
            val flagged = neighbors.filter { it.isFlagged }
            val remainingMines = cell.adjacentMines - flagged.size

            if (remainingMines == 0 && unrevealed.isNotEmpty()) {
                val target = unrevealed.first()
                return MineHint(
                    row = target.row,
                    col = target.col,
                    type = HintType.SAFE_DIG,
                    explanation = "Cell (${r + 1}, ${c + 1}) has all ${cell.adjacentMines} mine(s) flagged! Cell (${target.row + 1}, ${target.col + 1}) is 100% SAFE."
                )
            }

            if (remainingMines > 0 && unrevealed.size == remainingMines) {
                val target = unrevealed.first()
                return MineHint(
                    row = target.row,
                    col = target.col,
                    type = HintType.FLAG_MINE,
                    explanation = "Cell (${r + 1}, ${c + 1}) needs ${remainingMines} mine(s) and has ${unrevealed.size} neighbor(s)! Cell (${target.row + 1}, ${target.col + 1}) is a MINE."
                )
            }
        }
    }

    // 2. Subset reduction (1-1 / 1-2 multi-cell patterns)
    data class RevealedInfo(
        val cell: MineCell,
        val unrevealed: Set<Point>,
        val remaining: Int
    )

    val infoList = mutableListOf<RevealedInfo>()
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val cell = grid[r][c]
            if (!cell.isRevealed || cell.adjacentMines == 0) continue
            val neighbors = getNeighbors(r, c)
            val unrevealed = neighbors.filter { !it.isRevealed && !it.isFlagged }.map { Point(it.row, it.col) }.toSet()
            val flaggedCount = neighbors.count { it.isFlagged }
            val remaining = cell.adjacentMines - flaggedCount
            if (unrevealed.isNotEmpty()) {
                infoList.add(RevealedInfo(cell, unrevealed, remaining))
            }
        }
    }

    for (i in infoList.indices) {
        for (j in infoList.indices) {
            if (i == j) continue
            val a = infoList[i]
            val b = infoList[j]

            if (a.unrevealed.size < b.unrevealed.size && b.unrevealed.containsAll(a.unrevealed)) {
                val diff = b.unrevealed - a.unrevealed
                val diffMines = b.remaining - a.remaining

                if (diffMines == diff.size && diff.isNotEmpty()) {
                    val target = diff.first()
                    return MineHint(
                        row = target.x,
                        col = target.y,
                        type = HintType.FLAG_MINE,
                        explanation = "Pattern analysis between (${a.cell.row + 1}, ${a.cell.col + 1}) & (${b.cell.row + 1}, ${b.cell.col + 1}) proves (${target.x + 1}, ${target.y + 1}) is a MINE."
                    )
                } else if (diffMines == 0 && diff.isNotEmpty()) {
                    val target = diff.first()
                    return MineHint(
                        row = target.x,
                        col = target.y,
                        type = HintType.SAFE_DIG,
                        explanation = "Pattern analysis between (${a.cell.row + 1}, ${a.cell.col + 1}) & (${b.cell.row + 1}, ${b.cell.col + 1}) proves (${target.x + 1}, ${target.y + 1}) is SAFE."
                    )
                }
            }
        }
    }

    // 3. Fallback: Lowest Risk Guess
    val unrevealedCandidates = mutableListOf<MineCell>()
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val cell = grid[r][c]
            if (!cell.isRevealed && !cell.isFlagged) {
                unrevealedCandidates.add(cell)
            }
        }
    }

    if (unrevealedCandidates.isEmpty()) return null

    var bestCandidate: MineCell? = null
    var minRisk = Double.MAX_VALUE

    for (candidate in unrevealedCandidates) {
        val neighbors = getNeighbors(candidate.row, candidate.col)
        val revealedNeighbors = neighbors.filter { it.isRevealed }

        if (revealedNeighbors.isEmpty()) {
            val totalFlagged = grid.flatten().count { it.isFlagged }
            val totalUnrevealed = unrevealedCandidates.size
            val remainingMines = (grid.flatten().count { it.isMine } - totalFlagged).coerceAtLeast(1)
            val risk = remainingMines.toDouble() / totalUnrevealed.coerceAtLeast(1)
            if (risk < minRisk) {
                minRisk = risk
                bestCandidate = candidate
            }
        } else {
            var maxNeighborRisk = 0.0
            for (rn in revealedNeighbors) {
                val rnNeighbors = getNeighbors(rn.row, rn.col)
                val rnUnrevealed = rnNeighbors.count { !it.isRevealed && !it.isFlagged }
                val rnFlagged = rnNeighbors.count { it.isFlagged }
                val rnRem = (rn.adjacentMines - rnFlagged).coerceAtLeast(0)
                if (rnUnrevealed > 0) {
                    val risk = rnRem.toDouble() / rnUnrevealed
                    if (risk > maxNeighborRisk) {
                        maxNeighborRisk = risk
                    }
                }
            }
            if (maxNeighborRisk < minRisk) {
                minRisk = maxNeighborRisk
                bestCandidate = candidate
            }
        }
    }

    if (bestCandidate != null) {
        val riskPercent = (minRisk * 100).toInt().coerceIn(1, 99)
        return MineHint(
            row = bestCandidate.row,
            col = bestCandidate.col,
            type = HintType.GUESS_SAFE,
            explanation = "No 100% safe move found. (${bestCandidate.row + 1}, ${bestCandidate.col + 1}) has lowest risk (~$riskPercent% mine risk)."
        )
    }

    return null
}

private fun generateMineGrid(
    rows: Int = 4,
    cols: Int = 8,
    totalMines: Int = 5,
    firstClickRow: Int? = null,
    firstClickCol: Int? = null,
    existingFlags: Set<Point> = emptySet()
): List<List<MineCell>> {
    val cells = MutableList(rows) { r ->
        MutableList(cols) { c ->
            MineCell(row = r, col = c, isFlagged = Point(r, c) in existingFlags)
        }
    }

    var minesPlaced = 0
    while (minesPlaced < totalMines) {
        val r = Random.nextInt(rows)
        val c = Random.nextInt(cols)

        val isForbidden = if (firstClickRow != null && firstClickCol != null) {
            kotlin.math.abs(r - firstClickRow) <= 1 && kotlin.math.abs(c - firstClickCol) <= 1
        } else false

        if (!cells[r][c].isMine && !isForbidden) {
            cells[r][c].isMine = true
            minesPlaced++
        }
    }

    for (r in 0 until rows) {
        for (c in 0 until cols) {
            if (!cells[r][c].isMine) {
                var count = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until rows && nc in 0 until cols && cells[nr][nc].isMine) {
                            count++
                        }
                    }
                }
                cells[r][c].adjacentMines = count
            }
        }
    }

    return cells
}
