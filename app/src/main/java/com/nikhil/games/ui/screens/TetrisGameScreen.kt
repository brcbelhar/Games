package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import kotlinx.coroutines.delay

private const val TETRIS_COLS = 10
private const val TETRIS_ROWS = 20

data class Tetromino(
    val matrix: List<List<Int>>,
    val color: Color
)

private val SHAPES = listOf(
    Tetromino(listOf(listOf(1, 1, 1, 1)), NeonCyan),
    Tetromino(listOf(listOf(1, 1), listOf(1, 1)), NeonYellow),
    Tetromino(listOf(listOf(0, 1, 0), listOf(1, 1, 1)), NeonPurple),
    Tetromino(listOf(listOf(0, 0, 1), listOf(1, 1, 1)), NeonOrange),
    Tetromino(listOf(listOf(1, 0, 0), listOf(1, 1, 1)), NeonPink),
    Tetromino(listOf(listOf(0, 1, 1), listOf(1, 1, 0)), NeonGreen),
    Tetromino(listOf(listOf(1, 1, 0), listOf(0, 1, 1)), NeonRed)
)

@Composable
fun TetrisGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null
) {
    var grid by remember { mutableStateOf(Array(TETRIS_ROWS) { IntArray(TETRIS_COLS) { 0 } }) }
    var gridColors by remember { mutableStateOf(Array(TETRIS_ROWS) { Array(TETRIS_COLS) { Color.Black } }) }

    var currentShape by remember { mutableStateOf(SHAPES.random()) }
    var currentX by remember { mutableIntStateOf(TETRIS_COLS / 2 - 1) }
    var currentY by remember { mutableIntStateOf(0) }

    var linesCleared by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(GameStatus.READY) }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    fun canFit(piece: List<List<Int>>, posX: Int, posY: Int): Boolean {
        for (r in piece.indices) {
            for (c in piece[r].indices) {
                if (piece[r][c] != 0) {
                    val boardR = posY + r
                    val boardC = posX + c
                    if (boardC < 0 || boardC >= TETRIS_COLS || boardR >= TETRIS_ROWS) return false
                    if (boardR >= 0 && grid[boardR][boardC] != 0) return false
                }
            }
        }
        return true
    }

    // Calculate Ghost Y position for drop preview
    fun getGhostY(): Int {
        var ghostY = currentY
        while (canFit(currentShape.matrix, currentX, ghostY + 1)) {
            ghostY++
        }
        return ghostY
    }

    fun rotatePiece(piece: List<List<Int>>): List<List<Int>> {
        val rows = piece.size
        val cols = piece[0].size
        val rotated = List(cols) { MutableList(rows) { 0 } }
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                rotated[c][rows - 1 - r] = piece[r][c]
            }
        }
        return rotated
    }

    fun lockAndSpawn() {
        for (r in currentShape.matrix.indices) {
            for (c in currentShape.matrix[r].indices) {
                if (currentShape.matrix[r][c] != 0) {
                    val boardR = currentY + r
                    val boardC = currentX + c
                    if (boardR in 0 until TETRIS_ROWS && boardC in 0 until TETRIS_COLS) {
                        grid[boardR][boardC] = 1
                        gridColors[boardR][boardC] = currentShape.color
                    }
                }
            }
        }

        var clearedInTurn = 0
        val newGrid = Array(TETRIS_ROWS) { IntArray(TETRIS_COLS) }
        val newGridColors = Array(TETRIS_ROWS) { Array(TETRIS_COLS) { Color.Black } }
        var targetRow = TETRIS_ROWS - 1

        for (r in TETRIS_ROWS - 1 downTo 0) {
            if (grid[r].all { it != 0 }) {
                clearedInTurn++
            } else {
                for (c in 0 until TETRIS_COLS) {
                    newGrid[targetRow][c] = grid[r][c]
                    newGridColors[targetRow][c] = gridColors[r][c]
                }
                targetRow--
            }
        }

        grid = newGrid
        gridColors = newGridColors

        if (clearedInTurn > 0) {
            linesCleared += clearedInTurn
            score += clearedInTurn * 100 + (clearedInTurn - 1) * 50
            soundManager?.playSound(SoundEffect.LINE_CLEAR)
            onScoreUpdated(score)
        } else {
            soundManager?.playSound(SoundEffect.DROP)
        }

        currentShape = SHAPES.random()
        currentX = TETRIS_COLS / 2 - 1
        currentY = 0

        if (!canFit(currentShape.matrix, currentX, currentY)) {
            status = GameStatus.GAME_OVER
            soundManager?.playSound(SoundEffect.GAME_OVER)
            onScoreUpdated(score)
        }
    }

    fun moveLeft() {
        if (status == GameStatus.RUNNING && canFit(currentShape.matrix, currentX - 1, currentY)) {
            currentX--
            soundManager?.playSound(SoundEffect.MOVE)
        }
    }

    fun moveRight() {
        if (status == GameStatus.RUNNING && canFit(currentShape.matrix, currentX + 1, currentY)) {
            currentX++
            soundManager?.playSound(SoundEffect.MOVE)
        }
    }

    fun rotate() {
        if (status == GameStatus.RUNNING) {
            val rotated = rotatePiece(currentShape.matrix)
            if (canFit(rotated, currentX, currentY)) {
                currentShape = currentShape.copy(matrix = rotated)
                soundManager?.playSound(SoundEffect.ROTATE)
            }
        }
    }

    fun softDrop() {
        if (status == GameStatus.RUNNING) {
            if (canFit(currentShape.matrix, currentX, currentY + 1)) {
                currentY++
            } else {
                lockAndSpawn()
            }
        }
    }

    fun hardDrop() {
        if (status == GameStatus.RUNNING) {
            while (canFit(currentShape.matrix, currentX, currentY + 1)) {
                currentY++
            }
            lockAndSpawn()
        }
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        grid = Array(TETRIS_ROWS) { IntArray(TETRIS_COLS) { 0 } }
        gridColors = Array(TETRIS_ROWS) { Array(TETRIS_COLS) { Color.Black } }
        currentShape = SHAPES.random()
        currentX = TETRIS_COLS / 2 - 1
        currentY = 0
        linesCleared = 0
        score = 0
        status = GameStatus.RUNNING
    }

    // Tick loop (Speed increases slightly as lines are cleared)
    LaunchedEffect(status, linesCleared) {
        while (status == GameStatus.RUNNING) {
            val tickDelay = (480L - (linesCleared * 10L)).coerceAtLeast(150L)
            delay(tickDelay)
            softDrop()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(16.dp),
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
                text = "TETRUS",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan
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

        // Score header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Text(text = "SCORE: $score", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
            Text(text = "LINES: $linesCleared", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
            Text(text = "HIGH: $highScore", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Main Board Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .aspectRatio(10f / 20f)
                .background(ArcadeCardBg, shape = RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val cellW = size.width / TETRIS_COLS
                val cellH = size.height / TETRIS_ROWS

                // Grid background & locked pieces
                for (r in 0 until TETRIS_ROWS) {
                    for (c in 0 until TETRIS_COLS) {
                        drawRect(
                            color = Color.White.copy(alpha = 0.04f),
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW - 1f, cellH - 1f)
                        )
                        if (grid[r][c] != 0) {
                            drawRoundRect(
                                color = gridColors[r][c],
                                topLeft = Offset(c * cellW + 1f, r * cellH + 1f),
                                size = Size(cellW - 2f, cellH - 2f),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                }

                // Draw Ghost Preview Piece
                if (status == GameStatus.RUNNING) {
                    val ghostY = getGhostY()
                    for (r in currentShape.matrix.indices) {
                        for (c in currentShape.matrix[r].indices) {
                            if (currentShape.matrix[r][c] != 0) {
                                val drawX = (currentX + c) * cellW
                                val drawY = (ghostY + r) * cellH
                                drawRoundRect(
                                    color = currentShape.color.copy(alpha = 0.25f),
                                    topLeft = Offset(drawX + 1f, drawY + 1f),
                                    size = Size(cellW - 2f, cellH - 2f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }

                // Active piece
                if (status == GameStatus.RUNNING || status == GameStatus.PAUSED) {
                    for (r in currentShape.matrix.indices) {
                        for (c in currentShape.matrix[r].indices) {
                            if (currentShape.matrix[r][c] != 0) {
                                val drawX = (currentX + c) * cellW
                                val drawY = (currentY + r) * cellH
                                drawRoundRect(
                                    color = currentShape.color,
                                    topLeft = Offset(drawX + 1f, drawY + 1f),
                                    size = Size(cellW - 2f, cellH - 2f),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                            }
                        }
                    }
                }
            }

            // Status overlay
            if (status != GameStatus.RUNNING) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.88f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = when (status) {
                                GameStatus.READY -> "TETRUS"
                                GameStatus.PAUSED -> "PAUSED"
                                GameStatus.GAME_OVER -> "GAME OVER!"
                                else -> ""
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (status == GameStatus.GAME_OVER) NeonRed else NeonCyan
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
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black)
                        ) {
                            Icon(
                                imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Refresh,
                                contentDescription = if (status == GameStatus.PAUSED) "Resume" else "Restart"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (status) {
                                    GameStatus.READY -> "START"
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

        // Control Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { moveLeft() },
                modifier = Modifier.size(52.dp).background(ArcadeCardBg, CircleShape)
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left", tint = NeonCyan)
            }

            IconButton(
                onClick = { rotate() },
                modifier = Modifier.size(52.dp).background(ArcadeCardBg, CircleShape)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Rotate", tint = NeonYellow)
            }

            IconButton(
                onClick = { softDrop() },
                modifier = Modifier.size(52.dp).background(ArcadeCardBg, CircleShape)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down", tint = NeonCyan)
            }

            IconButton(
                onClick = { hardDrop() },
                modifier = Modifier.size(52.dp).background(ArcadeCardBg, CircleShape)
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Drop", tint = NeonPink)
            }

            IconButton(
                onClick = { moveRight() },
                modifier = Modifier.size(52.dp).background(ArcadeCardBg, CircleShape)
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right", tint = NeonCyan)
            }
        }
    }
}
