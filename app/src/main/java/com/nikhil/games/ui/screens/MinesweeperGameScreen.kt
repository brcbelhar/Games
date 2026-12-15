package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Flag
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
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonOrange
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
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
        status = GameStatus.RUNNING
    }

    fun revealCell(r: Int, c: Int) {
        if (status != GameStatus.RUNNING) {
            if (status == GameStatus.READY) {
                status = GameStatus.RUNNING
            } else return
        }

        var currentGrid = grid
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
                onScoreUpdated(score)
                status = GameStatus.GAME_OVER
            }

            grid = newGrid
            onScoreUpdated(score)
        }
    }

    fun toggleFlag(r: Int, c: Int) {
        if (status != GameStatus.RUNNING && status != GameStatus.READY) return
        if (status == GameStatus.READY) status = GameStatus.RUNNING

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
        if (cell.isRevealed) {
            chordCell(r, c)
        } else if (interactionMode == MineInteractionMode.DIG) {
            revealCell(r, c)
        } else {
            toggleFlag(r, c)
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
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                for (r in 0 until MINE_ROWS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (c in 0 until MINE_COLS) {
                            val cell = grid[r][c]
                            val cellBg = when {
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

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .padding(1.dp)
                                    .background(cellBg, shape = RoundedCornerShape(6.dp))
                                    .combinedClickable(
                                        onClick = { handleCellClick(r, c) },
                                        onLongClick = { toggleFlag(r, c) }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    cell.isRevealed && cell.isExplodedMine -> {
                                        Text(text = "💥", fontSize = 14.sp)
                                    }

                                    cell.isRevealed && cell.isMine -> {
                                        Text(text = "💣", fontSize = 14.sp)
                                    }

                                    cell.isRevealed && cell.adjacentMines > 0 -> {
                                        Text(
                                            text = "${cell.adjacentMines}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = numColor
                                        )
                                    }

                                    !cell.isRevealed && cell.isFlagged && status == GameStatus.GAME_OVER && !cell.isMine -> {
                                        Text(text = "❌", fontSize = 14.sp)
                                    }

                                    cell.isFlagged -> {
                                        Text(text = "🚩", fontSize = 14.sp)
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

        Spacer(modifier = Modifier.height(12.dp))

        // Interaction Mode Toggle (DIG vs FLAG)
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
                modifier = Modifier.weight(1f).height(48.dp).padding(end = 6.dp)
            ) {
                Icon(Icons.Default.Build, contentDescription = "Dig", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("DIG (🔨)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }

            Button(
                onClick = { interactionMode = MineInteractionMode.FLAG },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (interactionMode == MineInteractionMode.FLAG) NeonRed else ArcadeCardBg,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).padding(start = 6.dp)
            ) {
                Icon(Icons.Default.Flag, contentDescription = "Flag", modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("FLAG (🚩)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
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
