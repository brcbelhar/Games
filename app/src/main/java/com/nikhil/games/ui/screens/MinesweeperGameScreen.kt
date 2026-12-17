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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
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

private const val MINE_ROWS = 16
private const val MINE_COLS = 8
private const val TOTAL_MINES = 20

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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinesweeperGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null
) {
    var isFirstClick by remember { mutableStateOf(true) }
    var grid by remember { mutableStateOf(generateMineGrid()) }
    var interactionMode by remember { mutableStateOf(MineInteractionMode.DIG) }
    var score by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(GameStatus.READY) }
    var activeHint by remember { mutableStateOf<MineHint?>(null) }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        isFirstClick = true
        grid = generateMineGrid()
        score = 0
        activeHint = null
        status = GameStatus.RUNNING
    }

    fun revealCell(r: Int, c: Int) {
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
            currentGrid = generateMineGrid(firstClickRow = r, firstClickCol = c, existingFlags = existingFlags)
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
            if (row !in 0 until MINE_ROWS || col !in 0 until MINE_COLS) return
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
            score += 500 // Victory Bonus
            soundManager?.playSound(SoundEffect.VICTORY)
            onScoreUpdated(score)
            status = GameStatus.GAME_OVER
        }

        grid = newGrid
        onScoreUpdated(score)
    }

    fun chordCell(r: Int, c: Int) {
        if (status != GameStatus.RUNNING) return
        activeHint = null
        val cell = grid[r][c]
        if (!cell.isRevealed || cell.adjacentMines == 0) return

        var flaggedNeighbors = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until MINE_ROWS && nc in 0 until MINE_COLS) {
                    if (grid[nr][nc].isFlagged) flaggedNeighbors++
                }
            }
        }

        if (flaggedNeighbors == cell.adjacentMines) {
            var hitMine = false
            val newGrid = grid.map { row -> row.map { it.copy() }.toMutableList() }.toMutableList()

            fun floodFill(row: Int, col: Int) {
                if (row !in 0 until MINE_ROWS || col !in 0 until MINE_COLS) return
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
                    if (nr in 0 until MINE_ROWS && nc in 0 until MINE_COLS) {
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
                score += 500
                soundManager?.playSound(SoundEffect.VICTORY)
                onScoreUpdated(score)
                status = GameStatus.GAME_OVER
            }

            grid = newGrid
            soundManager?.playSound(SoundEffect.DIG)
            onScoreUpdated(score)
        }
    }

    fun toggleFlag(r: Int, c: Int) {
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
        val cell = grid[r][c]
        if (activeHint != null && activeHint?.row == r && activeHint?.col == c) {
            val hint = activeHint!!
            if (hint.type == HintType.FLAG_MINE) {
                toggleFlag(r, c)
            } else {
                revealCell(r, c)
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
        if (status == GameStatus.READY) {
            status = GameStatus.RUNNING
        }
        if (status != GameStatus.RUNNING) return

        val currentHint = activeHint
        if (currentHint != null) {
            if (currentHint.type == HintType.FLAG_MINE) {
                toggleFlag(currentHint.row, currentHint.col)
            } else {
                revealCell(currentHint.row, currentHint.col)
            }
        } else {
            val newHint = findSmartHint(grid)
            activeHint = newHint
            soundManager?.playSound(SoundEffect.CLICK)
        }
    }

    val flaggedCount = grid.flatten().count { it.isFlagged }
    val remainingMines = (TOTAL_MINES - flaggedCount).coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBackToHome) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Text(
                text = "MINESWEEPER (16x8)",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NeonPink
            )

            IconButton(onClick = {
                status = when (status) {
                    GameStatus.RUNNING -> GameStatus.PAUSED
                    GameStatus.PAUSED -> GameStatus.RUNNING
                    else -> status
                }
            }) {
                Icon(
                    imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Pause,
                    contentDescription = "Pause",
                    tint = NeonYellow
                )
            }
        }

        // Info Row: Score, Mines Left & High Score
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(text = "SCORE: $score", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
            Text(text = "MINES: $remainingMines", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonRed)
            Text(text = "HIGH: $highScore", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
        }

        Spacer(modifier = Modifier.height(6.dp))

        // 16x8 Grid Board Canvas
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
            val cellW = maxW / MINE_COLS
            val cellH = maxH / MINE_ROWS
            val cellSize = minOf(cellW, cellH)
            val boardW = cellSize * MINE_COLS
            val boardH = cellSize * MINE_ROWS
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
                    for (r in 0 until MINE_ROWS) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(cellSize),
                            horizontalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            for (c in 0 until MINE_COLS) {
                                val cell = grid[r][c]
                                val isHinted = activeHint != null && activeHint?.row == r && activeHint?.col == c

                                val cellBg = when {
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

                                var isReadyToChord = false
                                if (cell.isRevealed && cell.adjacentMines > 0) {
                                    var flaggedNeighbors = 0
                                    for (dr in -1..1) {
                                        for (dc in -1..1) {
                                            val nr = r + dr
                                            val nc = c + dc
                                            if (nr in 0 until MINE_ROWS && nc in 0 until MINE_COLS && grid[nr][nc].isFlagged) {
                                                flaggedNeighbors++
                                            }
                                        }
                                    }
                                    isReadyToChord = (flaggedNeighbors == cell.adjacentMines)
                                }

                                val modifierBase = Modifier
                                    .size(cellSize)
                                    .background(cellBg)
                                    .border(0.5.dp, Color(0xFF202034), RectangleShape)

                                val modifierStyled = if (isHinted) {
                                    val borderColor = when (activeHint?.type) {
                                        HintType.FLAG_MINE -> NeonRed
                                        HintType.SAFE_DIG -> NeonGreen
                                        else -> NeonYellow
                                    }
                                    modifierBase.border(2.dp, borderColor, RectangleShape)
                                } else if (isReadyToChord) {
                                    modifierBase.border(1.dp, NeonGreen.copy(alpha = 0.7f), RectangleShape)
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
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = "${cell.adjacentMines}",
                                                    fontSize = fontSizeCell,
                                                    fontWeight = FontWeight.Bold,
                                                    color = numColor
                                                )
                                                if (isReadyToChord) {
                                                    Text(
                                                        text = "✓",
                                                        fontSize = (fontSizeCell.value * 0.7f).sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = NeonGreen,
                                                        modifier = Modifier.padding(start = 1.dp)
                                                    )
                                                }
                                            }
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
                        val isWin = grid.flatten().count { !it.isMine && !it.isRevealed } == 0 && grid.flatten().any { it.isRevealed }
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
                        modifier = Modifier.height(28.dp)
                    ) {
                        Text("APPLY ⚡", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Interaction Mode Toggle (DIG, HINT, FLAG)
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
                modifier = Modifier.weight(1f).height(44.dp).padding(end = 4.dp)
            ) {
                Icon(Icons.Default.Build, contentDescription = "Dig", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("DIG", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Button(
                onClick = { triggerSmartHint() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (activeHint != null) NeonYellow else ArcadeCardBg,
                    contentColor = if (activeHint != null) Color.Black else NeonYellow
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp).padding(horizontal = 2.dp)
            ) {
                Icon(Icons.Default.Lightbulb, contentDescription = "Hint", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("HINT", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }

            Button(
                onClick = { interactionMode = MineInteractionMode.FLAG },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (interactionMode == MineInteractionMode.FLAG) NeonRed else ArcadeCardBg,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(44.dp).padding(start = 4.dp)
            ) {
                Icon(Icons.Default.Flag, contentDescription = "Flag", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("FLAG", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
            val remainingMines = (TOTAL_MINES - totalFlagged).coerceAtLeast(1)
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
    firstClickRow: Int? = null,
    firstClickCol: Int? = null,
    existingFlags: Set<Point> = emptySet()
): List<List<MineCell>> {
    val cells = MutableList(MINE_ROWS) { r ->
        MutableList(MINE_COLS) { c ->
            MineCell(row = r, col = c, isFlagged = Point(r, c) in existingFlags)
        }
    }

    var minesPlaced = 0
    while (minesPlaced < TOTAL_MINES) {
        val r = Random.nextInt(MINE_ROWS)
        val c = Random.nextInt(MINE_COLS)

        val isForbidden = if (firstClickRow != null && firstClickCol != null) {
            kotlin.math.abs(r - firstClickRow) <= 1 && kotlin.math.abs(c - firstClickCol) <= 1
        } else false

        if (!cells[r][c].isMine && !isForbidden) {
            cells[r][c].isMine = true
            minesPlaced++
        }
    }

    for (r in 0 until MINE_ROWS) {
        for (c in 0 until MINE_COLS) {
            if (!cells[r][c].isMine) {
                var count = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until MINE_ROWS && nc in 0 until MINE_COLS && cells[nr][nc].isMine) {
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
