package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.PointData
import com.nikhil.games.data.SnakeStateData
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonOrange
import com.nikhil.games.ui.theme.NeonPink
import com.nikhil.games.ui.theme.NeonRed
import com.nikhil.games.ui.theme.NeonYellow
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val GRID_COLS = 25

enum class Direction { UP, DOWN, LEFT, RIGHT }
enum class GameStatus { READY, RUNNING, PAUSED, GAME_OVER }

data class Point(val x: Int, val y: Int)
data class FoodItem(val location: Point, val isBonusFood: Boolean = false)

@Composable
fun SnakeGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val savedState = remember { gameStateStore?.loadSnakeState() }

    var gridRows by remember { mutableIntStateOf(savedState?.gridRows ?: 28) }
    var snake by remember {
        mutableStateOf(
            savedState?.snake?.map { Point(it.x, it.y) }
                ?: listOf(Point(10, 14), Point(10, 15), Point(10, 16))
        )
    }
    var direction by remember {
        mutableStateOf(
            savedState?.direction?.let { try { Direction.valueOf(it) } catch (_: Exception) { null } } ?: Direction.UP
        )
    }
    var nextDirection by remember {
        mutableStateOf(
            savedState?.nextDirection?.let { try { Direction.valueOf(it) } catch (_: Exception) { null } } ?: Direction.UP
        )
    }
    var foodItem by remember {
        mutableStateOf(
            savedState?.let { FoodItem(Point(it.foodLocation.x, it.foodLocation.y), it.isBonusFood) }
                ?: generateFoodItem(snake, GRID_COLS, gridRows)
        )
    }

    var gameSpeedMs by remember { mutableLongStateOf(savedState?.gameSpeedMs ?: 140L) }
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
        val state = SnakeStateData(
            gridRows = gridRows,
            snake = snake.map { PointData(it.x, it.y) },
            direction = direction.name,
            nextDirection = nextDirection.name,
            foodLocation = PointData(foodItem.location.x, foodItem.location.y),
            isBonusFood = foodItem.isBonusFood,
            gameSpeedMs = gameSpeedMs,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name
        )
        gameStateStore.saveSnakeState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(snake, direction, nextDirection, foodItem, gameSpeedMs, score, status) {
        saveCurrentState()
    }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        val startY = gridRows / 2
        snake = listOf(Point(10, startY), Point(10, startY + 1), Point(10, startY + 2))
        direction = Direction.UP
        nextDirection = Direction.UP
        foodItem = generateFoodItem(snake, GRID_COLS, gridRows)
        score = 0
        status = GameStatus.RUNNING
    }

    // Game loop
    LaunchedEffect(status, gameSpeedMs) {
        while (status == GameStatus.RUNNING) {
            delay(gameSpeedMs)
            direction = nextDirection
            val head = snake.first()
            val rawX = when (direction) {
                Direction.LEFT -> head.x - 1
                Direction.RIGHT -> head.x + 1
                else -> head.x
            }
            val rawY = when (direction) {
                Direction.UP -> head.y - 1
                Direction.DOWN -> head.y + 1
                else -> head.y
            }
            val wrappedX = (rawX % GRID_COLS + GRID_COLS) % GRID_COLS
            val wrappedY = (rawY % gridRows + gridRows) % gridRows
            val newHead = Point(wrappedX, wrappedY)

            // Collision check
            val bodyToCheck = if (newHead == foodItem.location) snake else snake.dropLast(1)
            if (newHead in bodyToCheck) {
                status = GameStatus.GAME_OVER
                soundManager?.playSound(SoundEffect.GAME_OVER)
                onScoreUpdated(score)
            } else {
                val newSnake = mutableListOf(newHead)
                if (newHead == foodItem.location) {
                    newSnake.addAll(snake)
                    if (foodItem.isBonusFood) {
                        soundManager?.playSound(SoundEffect.BONUS)
                    } else {
                        soundManager?.playSound(SoundEffect.EAT)
                    }
                    val pointsEarned = if (foodItem.isBonusFood) 25 else 10
                    score += pointsEarned
                    foodItem = generateFoodItem(newSnake, GRID_COLS, gridRows)
                    onScoreUpdated(score)
                } else {
                    newSnake.addAll(snake.dropLast(1))
                }
                snake = newSnake
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp)
            .pointerInput(Unit) {
                var totalDragX = 0f
                var totalDragY = 0f
                val swipeThreshold = 24f

                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y

                        val absX = kotlin.math.abs(totalDragX)
                        val absY = kotlin.math.abs(totalDragY)

                        if (absX >= swipeThreshold || absY >= swipeThreshold) {
                            if (absX > absY) {
                                if (totalDragX > 0 && direction != Direction.LEFT && nextDirection != Direction.LEFT) {
                                    nextDirection = Direction.RIGHT
                                } else if (totalDragX < 0 && direction != Direction.RIGHT && nextDirection != Direction.RIGHT) {
                                    nextDirection = Direction.LEFT
                                }
                            } else {
                                if (totalDragY > 0 && direction != Direction.UP && nextDirection != Direction.UP) {
                                    nextDirection = Direction.DOWN
                                } else if (totalDragY < 0 && direction != Direction.DOWN && nextDirection != Direction.DOWN) {
                                    nextDirection = Direction.UP
                                }
                            }
                            totalDragX = 0f
                            totalDragY = 0f
                        }
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "EAT IT, SNAKE!",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonGreen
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
                        soundManager?.playSound(SoundEffect.CLICK)
                        gameSpeedMs = if (gameSpeedMs == 140L) 90L else 140L
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = "Speed Toggle",
                        tint = if (gameSpeedMs == 90L) NeonOrange else Color.Gray
                    )
                }

                IconButton(
                    onClick = {
                        soundManager?.playSound(SoundEffect.CLICK)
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

        // Info Row: SCORE, SPEED, HIGH (Value on top, label just below)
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
                Text(text = if (gameSpeedMs == 90L) "TURBO" else "NORMAL", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonOrange)
                Text(text = "SPEED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Colorful Canvas Grid
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .onSizeChanged { layoutSize ->
                    if (layoutSize.width > 0 && layoutSize.height > 0) {
                        val cellSizePx = layoutSize.width.toFloat() / GRID_COLS
                        val calculatedRows = (layoutSize.height.toFloat() / cellSizePx).toInt().coerceAtLeast(GRID_COLS)
                        if (calculatedRows != gridRows) {
                            gridRows = calculatedRows
                            if (foodItem.location.y >= calculatedRows) {
                                foodItem = generateFoodItem(snake, GRID_COLS, calculatedRows)
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val cellSize = size.width / GRID_COLS

                // Grid background neon mesh
                for (i in 0..GRID_COLS) {
                    drawLine(
                        color = NeonCyan.copy(alpha = 0.08f),
                        start = Offset(i * cellSize, 0f),
                        end = Offset(i * cellSize, gridRows * cellSize)
                    )
                }
                for (j in 0..gridRows) {
                    drawLine(
                        color = NeonCyan.copy(alpha = 0.08f),
                        start = Offset(0f, j * cellSize),
                        end = Offset(size.width, j * cellSize)
                    )
                }

                // Food rendering
                val foodColor = if (foodItem.isBonusFood) NeonYellow else NeonRed
                drawCircle(
                    color = foodColor,
                    radius = cellSize / 2.1f,
                    center = Offset(foodItem.location.x * cellSize + cellSize / 2, foodItem.location.y * cellSize + cellSize / 2)
                )
                drawCircle(
                    color = Color.White,
                    radius = cellSize / 4.5f,
                    center = Offset(foodItem.location.x * cellSize + cellSize / 2 - 2f, foodItem.location.y * cellSize + cellSize / 2 - 2f)
                )

                // Draw Snake
                snake.forEachIndexed { index, point ->
                    val isHead = index == 0
                    val bodyColor = if (isHead) NeonGreen else NeonGreen.copy(alpha = (0.85f - index * 0.02f).coerceAtLeast(0.4f))

                    drawRoundRect(
                        color = bodyColor,
                        topLeft = Offset(point.x * cellSize + 1.5f, point.y * cellSize + 1.5f),
                        size = Size(cellSize - 3f, cellSize - 3f),
                        cornerRadius = CornerRadius(if (isHead) 8f else 4f, if (isHead) 8f else 4f)
                    )

                    // Draw Eyes on Snake Head
                    if (isHead) {
                        val eyeRadius = cellSize / 7f
                        val headCenterX = point.x * cellSize + cellSize / 2
                        val headCenterY = point.y * cellSize + cellSize / 2

                        val e1X = when (direction) {
                            Direction.UP -> headCenterX - 4f
                            Direction.DOWN -> headCenterX - 4f
                            Direction.LEFT -> headCenterX - 4f
                            Direction.RIGHT -> headCenterX + 4f
                        }
                        val e1Y = when (direction) {
                            Direction.UP -> headCenterY - 4f
                            Direction.DOWN -> headCenterY + 4f
                            Direction.LEFT -> headCenterY - 4f
                            Direction.RIGHT -> headCenterY - 4f
                        }
                        val e2X = when (direction) {
                            Direction.UP -> headCenterX + 4f
                            Direction.DOWN -> headCenterX + 4f
                            Direction.LEFT -> headCenterX - 4f
                            Direction.RIGHT -> headCenterX + 4f
                        }
                        val e2Y = when (direction) {
                            Direction.UP -> headCenterY - 4f
                            Direction.DOWN -> headCenterY + 4f
                            Direction.LEFT -> headCenterY + 4f
                            Direction.RIGHT -> headCenterY + 4f
                        }

                        drawCircle(color = Color.Black, radius = eyeRadius, center = Offset(e1X, e1Y))
                        drawCircle(color = Color.Black, radius = eyeRadius, center = Offset(e2X, e2Y))
                    }
                }
            }

            // Overlay for Ready / Pause / Game Over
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
                                GameStatus.READY -> "READY?"
                                GameStatus.PAUSED -> "PAUSED"
                                GameStatus.GAME_OVER -> "GAME OVER!"
                                else -> ""
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (status == GameStatus.GAME_OVER) NeonRed else NeonGreen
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
                            colors = ButtonDefaults.buttonColors(containerColor = NeonGreen, contentColor = Color.Black)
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

        // Control Hint Banner
        Card(
            colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SWIPE UP, DOWN, LEFT, RIGHT TO MOVE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonCyan
                )
            }
        }
    }
}

private fun generateFoodItem(snake: List<Point>, cols: Int = GRID_COLS, rows: Int = 28): FoodItem {
    var point: Point
    do {
        point = Point(Random.nextInt(cols), Random.nextInt(rows))
    } while (point in snake)
    val isBonus = Random.nextFloat() < 0.25f
    return FoodItem(location = point, isBonusFood = isBonus)
}
