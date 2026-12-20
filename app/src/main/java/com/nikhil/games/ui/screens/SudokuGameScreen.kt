package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.SudokuCellStateData
import com.nikhil.games.data.SudokuStateData
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonOrange
import com.nikhil.games.ui.theme.NeonPink
import com.nikhil.games.ui.theme.NeonPurple
import com.nikhil.games.ui.theme.NeonRed
import com.nikhil.games.ui.theme.NeonYellow
import kotlin.random.Random

data class SudokuCell(
    val row: Int,
    val col: Int,
    var value: Int = 0,
    var solutionValue: Int = 0,
    var isGiven: Boolean = false,
    var isConflict: Boolean = false
)

data class SudokuLevelConfig(
    val levelNumber: Int,
    val subBoxSize: Int,
    val size: Int,
    val puzzleInStage: Int,
    val totalPuzzlesInStage: Int
)

fun getSudokuLevelConfig(level: Int): SudokuLevelConfig {
    var currentLevel = 1
    var subBoxSize = 2
    while (true) {
        val totalInStage = subBoxSize
        if (level < currentLevel + totalInStage) {
            val puzzleInStage = level - currentLevel + 1
            return SudokuLevelConfig(
                levelNumber = level,
                subBoxSize = subBoxSize,
                size = subBoxSize * subBoxSize,
                puzzleInStage = puzzleInStage,
                totalPuzzlesInStage = totalInStage
            )
        }
        currentLevel += totalInStage
        subBoxSize++
    }
}

@Composable
fun SudokuGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val savedState = remember { gameStateStore?.loadSudokuState() }

    var level by remember { mutableIntStateOf(savedState?.level ?: 1) }
    var levelConfig by remember(level) { mutableStateOf(getSudokuLevelConfig(level)) }

    var grid by remember {
        mutableStateOf(
            savedState?.grid?.map { row ->
                row.map { cell ->
                    SudokuCell(
                        row = cell.row,
                        col = cell.col,
                        value = cell.value,
                        solutionValue = cell.solutionValue,
                        isGiven = cell.isGiven,
                        isConflict = cell.isConflict
                    )
                }
            } ?: generateSudokuGrid(levelConfig)
        )
    }
    var selectedCell by remember {
        mutableStateOf<Point?>(
            if (savedState?.selectedRow != null && savedState.selectedCol != null) {
                Point(savedState.selectedRow, savedState.selectedCol)
            } else null
        )
    }

    var hintsLeft by remember { mutableIntStateOf(savedState?.hintsLeft ?: 4) }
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

    fun saveCurrentState() {
        if (gameStateStore == null) return
        val state = SudokuStateData(
            level = level,
            grid = grid.map { row ->
                row.map { cell ->
                    SudokuCellStateData(
                        row = cell.row,
                        col = cell.col,
                        value = cell.value,
                        solutionValue = cell.solutionValue,
                        isGiven = cell.isGiven,
                        isConflict = cell.isConflict
                    )
                }
            },
            selectedRow = selectedCell?.x,
            selectedCol = selectedCell?.y,
            hintsLeft = hintsLeft,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name
        )
        gameStateStore.saveSudokuState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(level, grid, selectedCell, hintsLeft, score, status) {
        saveCurrentState()
    }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    fun validateGridConflicts(currentGrid: List<List<SudokuCell>>, config: SudokuLevelConfig): List<List<SudokuCell>> {
        val size = config.size
        val subBox = config.subBoxSize
        val newGrid = currentGrid.map { row -> row.map { it.copy(isConflict = false) }.toMutableList() }

        for (r in 0 until size) {
            for (c in 0 until size) {
                val valRC = newGrid[r][c].value
                if (valRC != 0) {
                    var conflictFound = false
                    // Check Row
                    for (c2 in 0 until size) {
                        if (c2 != c && newGrid[r][c2].value == valRC) conflictFound = true
                    }
                    // Check Col
                    for (r2 in 0 until size) {
                        if (r2 != r && newGrid[r2][c].value == valRC) conflictFound = true
                    }
                    // Check Sub-Box
                    val startR = (r / subBox) * subBox
                    val startC = (c / subBox) * subBox
                    for (r2 in startR until startR + subBox) {
                        for (c2 in startC until startC + subBox) {
                            if ((r2 != r || c2 != c) && newGrid[r2][c2].value == valRC) conflictFound = true
                        }
                    }
                    if (conflictFound) {
                        newGrid[r][c].isConflict = true
                    }
                }
            }
        }
        return newGrid
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        level = 1
        levelConfig = getSudokuLevelConfig(1)
        grid = generateSudokuGrid(levelConfig)
        selectedCell = null
        hintsLeft = 4
        score = 0
        status = GameStatus.RUNNING
    }

    fun checkVictory(currentGrid: List<List<SudokuCell>>, config: SudokuLevelConfig) {
        val isFull = currentGrid.flatten().all { it.value != 0 }
        val hasConflicts = currentGrid.flatten().any { it.isConflict }
        if (isFull && !hasConflicts) {
            soundManager?.playSound(SoundEffect.VICTORY)
            score += config.size * 50 * level
            onScoreUpdated(score)

            level += 1
            levelConfig = getSudokuLevelConfig(level)
            grid = generateSudokuGrid(levelConfig)
            selectedCell = null
            hintsLeft = 4
        }
    }

    fun enterNumber(num: Int) {
        if (status != GameStatus.RUNNING && status != GameStatus.READY) return
        if (status == GameStatus.READY) status = GameStatus.RUNNING

        val sel = selectedCell ?: return
        val cell = grid[sel.x][sel.y]
        if (cell.isGiven) return

        val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()
        newGrid[sel.x][sel.y].value = num
        val validated = validateGridConflicts(newGrid, levelConfig)
        grid = validated
        soundManager?.playSound(SoundEffect.CLICK)
        checkVictory(validated, levelConfig)
    }

    fun eraseNumber() {
        if (status != GameStatus.RUNNING && status != GameStatus.READY) return
        val sel = selectedCell ?: return
        val cell = grid[sel.x][sel.y]
        if (cell.isGiven) return

        val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()
        newGrid[sel.x][sel.y].value = 0
        grid = validateGridConflicts(newGrid, levelConfig)
        soundManager?.playSound(SoundEffect.CLICK)
    }

    fun useHint() {
        if (hintsLeft <= 0) return
        if (status == GameStatus.READY) status = GameStatus.RUNNING
        if (status != GameStatus.RUNNING) return

        val sel = selectedCell
        val targetCell = if (sel != null && !grid[sel.x][sel.y].isGiven && grid[sel.x][sel.y].value != grid[sel.x][sel.y].solutionValue) {
            grid[sel.x][sel.y]
        } else {
            grid.flatten().firstOrNull { !it.isGiven && it.value != it.solutionValue }
        }

        if (targetCell != null) {
            hintsLeft--
            val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()
            newGrid[targetCell.row][targetCell.col].value = targetCell.solutionValue
            val validated = validateGridConflicts(newGrid, levelConfig)
            grid = validated
            soundManager?.playSound(SoundEffect.BONUS)
            checkVictory(validated, levelConfig)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Toolbar Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SUDOKU",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan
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
                        tint = NeonCyan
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

        // Info Row: SCORE, LEVEL, HINTS, HIGH (Value on top, label just below)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$score", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                Text(text = "SCORE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$level (${levelConfig.size}x${levelConfig.size})", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonOrange)
                Text(text = "LEVEL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$hintsLeft", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
                Text(text = "HINTS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Dynamic Board Grid Container
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxW = this.maxWidth
            val maxH = this.maxHeight
            val size = levelConfig.size
            val subBox = levelConfig.subBoxSize
            val cellW = maxW / size
            val cellH = maxH / size
            val cellSize = minOf(cellW, cellH)
            val boardW = cellSize * size
            val boardH = cellSize * size
            val fontSizeCell = (cellSize.value * 0.45f).coerceIn(8f, 16f).sp

            Box(
                modifier = Modifier
                    .size(boardW, boardH)
                    .border(2.dp, NeonCyan.copy(alpha = 0.85f), RectangleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    for (r in 0 until size) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cellSize),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            for (c in 0 until size) {
                                val cell = grid[r][c]
                                val isSelected = selectedCell?.x == r && selectedCell?.y == c
                                val isSameRowColBox = selectedCell != null && (selectedCell?.x == r || selectedCell?.y == c || (r / subBox == selectedCell!!.x / subBox && c / subBox == selectedCell!!.y / subBox))

                                val cellBg = when {
                                    cell.isConflict -> Color(0xFF661122)
                                    isSelected -> NeonYellow.copy(alpha = 0.35f)
                                    isSameRowColBox -> Color(0xFF2C2C48)
                                    cell.isGiven -> Color(0xFF24243A)
                                    else -> Color(0xFF32324D)
                                }

                                val textColor = when {
                                    cell.isConflict -> NeonRed
                                    cell.isGiven -> Color.White
                                    else -> NeonGreen
                                }

                                val cellModifier = if (isSelected) {
                                    Modifier
                                        .size(cellSize)
                                        .background(cellBg)
                                        .border(2.dp, NeonYellow, RectangleShape)
                                        .clickable {
                                            selectedCell = Point(r, c)
                                            soundManager?.playSound(SoundEffect.CLICK)
                                        }
                                } else {
                                    Modifier
                                        .size(cellSize)
                                        .background(cellBg)
                                        .clickable {
                                            selectedCell = Point(r, c)
                                            soundManager?.playSound(SoundEffect.CLICK)
                                        }
                                }

                                Box(
                                    modifier = cellModifier,
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (cell.value > 0) {
                                        Text(
                                            text = if (size > 9) "%X".format(cell.value) else "${cell.value}",
                                            fontSize = fontSizeCell,
                                            fontWeight = if (cell.isGiven) FontWeight.Bold else FontWeight.Medium,
                                            color = textColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Sub-box & Cell Canvas Grid Overlay
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cw = cellSize.toPx()
                    val ch = cellSize.toPx()
                    val totalW = cw * size
                    val totalH = ch * size

                    for (i in 1 until size) {
                        val isSubBoxBoundary = i % subBox == 0
                        val strokeW = if (isSubBoxBoundary) 3f else 1f
                        val lineColor = if (isSubBoxBoundary) NeonCyan.copy(alpha = 0.85f) else Color(0xFF202038)

                        // Vertical grid line
                        drawLine(
                            color = lineColor,
                            start = Offset(i * cw, 0f),
                            end = Offset(i * cw, totalH),
                            strokeWidth = strokeW
                        )

                        // Horizontal grid line
                        drawLine(
                            color = lineColor,
                            start = Offset(0f, i * ch),
                            end = Offset(totalW, i * ch),
                            strokeWidth = strokeW
                        )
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
                        Text(
                            text = when (status) {
                                GameStatus.READY -> "SUDOKU"
                                GameStatus.PAUSED -> "PAUSED"
                                else -> "GAME OVER!"
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )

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
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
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

        Spacer(modifier = Modifier.height(4.dp))

        // Number Pad & Action Bar
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items((1..levelConfig.size).toList()) { num ->
                    Button(
                        onClick = { enterNumber(num) },
                        colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .size(width = 34.dp, height = 36.dp)
                            .padding(horizontal = 2.dp)
                    ) {
                        Text(
                            text = if (levelConfig.size > 9) "%X".format(num) else "$num",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { eraseNumber() },
                    colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonRed),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp).padding(end = 2.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Erase", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("ERASE", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }

                Button(
                    onClick = { useHint() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcadeCardBg,
                        contentColor = NeonGreen,
                        disabledContainerColor = ArcadeCardBg.copy(alpha = 0.5f),
                        disabledContentColor = Color.Gray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(40.dp).padding(start = 2.dp),
                    enabled = hintsLeft > 0
                ) {
                    Icon(Icons.Default.Lightbulb, contentDescription = "Hint", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("HINT ($hintsLeft)", fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun generateSudokuGrid(config: SudokuLevelConfig): List<List<SudokuCell>> {
    val size = config.size
    val subBox = config.subBoxSize
    val solved = Array(size) { IntArray(size) }

    fun isSafe(r: Int, c: Int, num: Int): Boolean {
        for (i in 0 until size) {
            if (solved[r][i] == num || solved[i][c] == num) return false
        }
        val startR = (r / subBox) * subBox
        val startC = (c / subBox) * subBox
        for (dr in 0 until subBox) {
            for (dc in 0 until subBox) {
                if (solved[startR + dr][startC + dc] == num) return false
            }
        }
        return true
    }

    fun solve(r: Int, c: Int): Boolean {
        if (r == size) return true
        val nextR = if (c == size - 1) r + 1 else r
        val nextC = if (c == size - 1) 0 else c + 1

        val numbers = (1..size).shuffled(Random)
        for (num in numbers) {
            if (isSafe(r, c, num)) {
                solved[r][c] = num
                if (solve(nextR, nextC)) return true
                solved[r][c] = 0
            }
        }
        return false
    }

    solve(0, 0)

    val removeFraction = when (config.subBoxSize) {
        2 -> 0.45f
        3 -> 0.50f
        else -> 0.55f
    }

    val cells = List(size) { r ->
        List(size) { c ->
            val sol = solved[r][c]
            val keep = Random.nextFloat() > removeFraction
            SudokuCell(
                row = r,
                col = c,
                value = if (keep) sol else 0,
                solutionValue = sol,
                isGiven = keep
            )
        }
    }
    return cells
}
