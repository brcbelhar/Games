package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.TetrisStateData
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonOrange
import com.nikhil.games.ui.theme.NeonPink
import com.nikhil.games.ui.theme.NeonPurple
import com.nikhil.games.ui.theme.NeonRed
import com.nikhil.games.ui.theme.NeonYellow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TETRIS_COLS = 25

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
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val savedState = remember { gameStateStore?.loadTetrisState() }

    var tetrisRows by remember { mutableIntStateOf(savedState?.tetrisRows ?: 40) }
    var grid by remember {
        mutableStateOf(
            savedState?.grid?.map { it.toIntArray() }?.toTypedArray()
                ?: Array(tetrisRows) { IntArray(TETRIS_COLS) { 0 } }
        )
    }
    var gridColors by remember {
        mutableStateOf(
            savedState?.gridColorsArgb?.map { row -> row.map { Color(it) }.toTypedArray() }?.toTypedArray()
                ?: Array(tetrisRows) { Array(TETRIS_COLS) { Color.Black } }
        )
    }

    var currentShape by remember {
        mutableStateOf(
            savedState?.let { Tetromino(it.currentShapeMatrix, Color(it.currentShapeColorArgb)) }
                ?: SHAPES.random()
        )
    }
    var nextShape by remember {
        mutableStateOf(
            savedState?.let { Tetromino(it.nextShapeMatrix, Color(it.nextShapeColorArgb)) }
                ?: SHAPES.random()
        )
    }
    var currentX by remember { mutableIntStateOf(savedState?.currentX ?: (TETRIS_COLS / 2 - 1)) }
    var currentY by remember { mutableIntStateOf(savedState?.currentY ?: 0) }

    var linesCleared by remember { mutableIntStateOf(savedState?.linesCleared ?: 0) }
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
        val state = TetrisStateData(
            tetrisRows = tetrisRows,
            grid = grid.map { it.toList() },
            gridColorsArgb = gridColors.map { row -> row.map { it.toArgb() } },
            currentShapeMatrix = currentShape.matrix,
            currentShapeColorArgb = currentShape.color.toArgb(),
            nextShapeMatrix = nextShape.matrix,
            nextShapeColorArgb = nextShape.color.toArgb(),
            currentX = currentX,
            currentY = currentY,
            linesCleared = linesCleared,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name
        )
        gameStateStore.saveTetrisState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(grid, gridColors, currentShape, nextShape, currentX, currentY, linesCleared, score, status) {
        saveCurrentState()
    }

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
                    if (boardC < 0 || boardC >= TETRIS_COLS || boardR >= tetrisRows) return false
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
                    if (boardR in 0 until tetrisRows && boardC in 0 until TETRIS_COLS) {
                        grid[boardR][boardC] = 1
                        gridColors[boardR][boardC] = currentShape.color
                    }
                }
            }
        }

        var clearedInTurn = 0
        val newGrid = Array(tetrisRows) { IntArray(TETRIS_COLS) }
        val newGridColors = Array(tetrisRows) { Array(TETRIS_COLS) { Color.Black } }
        var targetRow = tetrisRows - 1

        for (r in tetrisRows - 1 downTo 0) {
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
            if (clearedInTurn >= 4) {
                soundManager?.playSound(SoundEffect.TETRIS_CLEAR)
            } else {
                soundManager?.playSound(SoundEffect.LINE_CLEAR)
            }
            onScoreUpdated(score)
        } else {
            soundManager?.playSound(SoundEffect.DROP)
        }

        currentShape = nextShape
        nextShape = SHAPES.random()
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
            val kicks = listOf(0, -1, 1, -2, 2, -3, 3)
            for (kickX in kicks) {
                if (canFit(rotated, currentX + kickX, currentY)) {
                    currentX += kickX
                    currentShape = currentShape.copy(matrix = rotated)
                    soundManager?.playSound(SoundEffect.ROTATE)
                    break
                }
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
        grid = Array(tetrisRows) { IntArray(TETRIS_COLS) { 0 } }
        gridColors = Array(tetrisRows) { Array(TETRIS_COLS) { Color.Black } }
        currentShape = SHAPES.random()
        nextShape = SHAPES.random()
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
                text = "TETRIS",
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

        // Info Header Bar (SCORE, LINES, HIGH, NEXT PREVIEW - Value on top, label just below)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 0.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$score", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonCyan)
                Text(text = "SCORE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$linesCleared", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
                Text(text = "LINES", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }

            // Dedicated NEXT Piece Preview
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 24.dp)
                        .background(Color(0xFF1E1E2C), shape = RoundedCornerShape(4.dp))
                        .border(1.dp, NeonCyan.copy(alpha = 0.4f), shape = RoundedCornerShape(4.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
                        val pRows = nextShape.matrix.size
                        val pCols = nextShape.matrix[0].size
                        val cellSize = (size.height / pRows).coerceAtMost(size.width / pCols)
                        val startX = (size.width - pCols * cellSize) / 2f
                        val startY = (size.height - pRows * cellSize) / 2f

                        for (r in 0 until pRows) {
                            for (c in 0 until pCols) {
                                if (nextShape.matrix[r][c] != 0) {
                                    drawRoundRect(
                                        color = nextShape.color,
                                        topLeft = Offset(startX + c * cellSize, startY + r * cellSize),
                                        size = Size(cellSize - 1f, cellSize - 1f),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
                                }
                            }
                        }
                    }
                }
                Text(text = "NEXT", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Dynamic Board Container (Fills 100% of play space card height)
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
            val cellW = maxW / TETRIS_COLS
            val calculatedRows = (maxH / cellW).toInt().coerceAtLeast(30)
            if (calculatedRows != tetrisRows) {
                tetrisRows = calculatedRows
                grid = Array(calculatedRows) { IntArray(TETRIS_COLS) }
                gridColors = Array(calculatedRows) { Array(TETRIS_COLS) { Color.Black } }
            }
            val cellSize = cellW
            val boardW = maxW
            val boardH = cellSize * tetrisRows

            Box(
                modifier = Modifier
                    .size(boardW, boardH)
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.6f), RectangleShape)
                    .pointerInput(Unit) {
                        coroutineScope {
                            launch {
                                detectTapGestures {
                                    rotate()
                                }
                            }
                            launch {
                                var accumulatedDragX = 0f
                                var accumulatedDragY = 0f
                                detectDragGestures(
                                    onDragStart = {
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                    },
                                    onDragEnd = {
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                    },
                                    onDragCancel = {
                                        accumulatedDragX = 0f
                                        accumulatedDragY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        accumulatedDragX += dragAmount.x
                                        accumulatedDragY += dragAmount.y

                                        if (accumulatedDragX < -20f) {
                                            moveLeft()
                                            accumulatedDragX = 0f
                                        } else if (accumulatedDragX > 20f) {
                                            moveRight()
                                            accumulatedDragX = 0f
                                        }

                                        if (accumulatedDragY > 24f) {
                                            softDrop()
                                            accumulatedDragY = 0f
                                        }
                                    }
                                )
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cw = cellSize.toPx()
                    val ch = cellSize.toPx()

                    // Grid background lines & locked blocks
                    for (r in 0 until tetrisRows) {
                        for (c in 0 until TETRIS_COLS) {
                            drawRect(
                                color = Color.White.copy(alpha = 0.04f),
                                topLeft = Offset(c * cw, r * ch),
                                size = Size(cw - 0.5f, ch - 0.5f)
                            )
                            if (grid[r][c] != 0) {
                                val blockColor = gridColors[r][c]
                                val left = c * cw + 1f
                                val top = r * ch + 1f
                                val bw = cw - 2f
                                val bh = ch - 2f

                                drawRoundRect(
                                    color = blockColor,
                                    topLeft = Offset(left, top),
                                    size = Size(bw, bh),
                                    cornerRadius = CornerRadius(4f, 4f)
                                )
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.3f),
                                    topLeft = Offset(left + 1f, top + 1f),
                                    size = Size(bw * 0.45f, bh * 0.45f),
                                    cornerRadius = CornerRadius(2f, 2f)
                                )
                            }
                        }
                    }

                    // Ghost Preview Piece
                    if (status == GameStatus.RUNNING) {
                        val ghostY = getGhostY()
                        for (r in currentShape.matrix.indices) {
                            for (c in currentShape.matrix[r].indices) {
                                if (currentShape.matrix[r][c] != 0) {
                                    val drawX = (currentX + c) * cw
                                    val drawY = (ghostY + r) * ch
                                    drawRoundRect(
                                        color = currentShape.color.copy(alpha = 0.22f),
                                        topLeft = Offset(drawX + 1f, drawY + 1f),
                                        size = Size(cw - 2f, ch - 2f),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )
                                }
                            }
                        }
                    }

                    // Active Falling Piece
                    if (status == GameStatus.RUNNING || status == GameStatus.PAUSED) {
                        for (r in currentShape.matrix.indices) {
                            for (c in currentShape.matrix[r].indices) {
                                if (currentShape.matrix[r][c] != 0) {
                                    val left = (currentX + c) * cw + 1f
                                    val top = (currentY + r) * ch + 1f
                                    val bw = cw - 2f
                                    val bh = ch - 2f

                                    drawRoundRect(
                                        color = currentShape.color,
                                        topLeft = Offset(left, top),
                                        size = Size(bw, bh),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.35f),
                                        topLeft = Offset(left + 1f, top + 1f),
                                        size = Size(bw * 0.45f, bh * 0.45f),
                                        cornerRadius = CornerRadius(2f, 2f)
                                    )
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
                            Text(
                                text = when (status) {
                                    GameStatus.READY -> "TETRIS"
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
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Arcade Touch Controls Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { moveLeft() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .padding(end = 2.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(20.dp))
            }

            Button(
                onClick = { rotate() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonYellow),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .padding(horizontal = 2.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Rotate", modifier = Modifier.size(20.dp))
            }

            Button(
                onClick = { softDrop() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .padding(horizontal = 2.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(20.dp))
            }

            Button(
                onClick = { hardDrop() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonPink),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .padding(horizontal = 2.dp)
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = "Hard Drop", modifier = Modifier.size(20.dp))
            }

            Button(
                onClick = { moveRight() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .padding(start = 2.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(20.dp))
            }
        }
    }
}
