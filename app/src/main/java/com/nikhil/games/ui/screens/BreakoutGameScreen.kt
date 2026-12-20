package com.nikhil.games.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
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
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.data.BreakoutStateData
import com.nikhil.games.data.BrickStateData
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.PowerUpStateData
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

private const val BRICK_ROWS = 5
private const val BRICK_COLS = 7

enum class PowerUpType { WIDE_PADDLE, EXTRA_LIFE, BONUS_POINTS }

data class Brick(
    val row: Int,
    val col: Int,
    var hitsLeft: Int = 1,
    var maxHits: Int = 1,
    var isDestroyed: Boolean = false,
    val color: Color
)

data class PowerUp(
    val xNorm: Float,
    var yNorm: Float,
    val type: PowerUpType
)

fun generateBricksForLevel(level: Int, rowColors: List<Color>): List<List<Brick>> {
    return List(BRICK_ROWS) { r ->
        List(BRICK_COLS) { c ->
            val maxHits = when {
                level >= 3 && r == 0 -> 3
                level >= 2 && r <= 1 -> 2
                else -> 1
            }
            val baseColor = rowColors[r % rowColors.size]
            Brick(row = r, col = c, hitsLeft = maxHits, maxHits = maxHits, isDestroyed = false, color = baseColor)
        }
    }
}

@Composable
fun BreakoutGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val rowColors = listOf(NeonRed, NeonOrange, NeonYellow, NeonGreen, NeonCyan)

    val savedState = remember { gameStateStore?.loadBreakoutState() }

    var level by remember { mutableIntStateOf(savedState?.level ?: 1) }
    var bricks by remember {
        mutableStateOf(
            savedState?.bricks?.map { row ->
                row.map { b ->
                    Brick(
                        row = b.row,
                        col = b.col,
                        hitsLeft = b.hitsLeft,
                        maxHits = b.maxHits,
                        isDestroyed = b.isDestroyed,
                        color = Color(b.colorArgb)
                    )
                }
            } ?: generateBricksForLevel(level, rowColors)
        )
    }

    var paddleWidthNorm by remember { mutableFloatStateOf(savedState?.paddleWidthNorm ?: 0.25f) }
    var paddleXNormalized by remember { mutableFloatStateOf(savedState?.paddleXNormalized ?: 0.5f) }
    var ballXNormalized by remember { mutableFloatStateOf(savedState?.ballXNormalized ?: 0.5f) }
    var ballYNormalized by remember { mutableFloatStateOf(savedState?.ballYNormalized ?: 0.86f) }

    val baseSpeedY = 0.0095f * (1f + (level - 1) * 0.04f).coerceAtMost(1.8f)
    val baseSpeedX = 0.007f * (1f + (level - 1) * 0.04f).coerceAtMost(1.8f)

    var ballVx by remember { mutableFloatStateOf(savedState?.ballVx ?: baseSpeedX) }
    var ballVy by remember { mutableFloatStateOf(savedState?.ballVy ?: -baseSpeedY) }

    var powerUps by remember {
        mutableStateOf<List<PowerUp>>(
            savedState?.powerUps?.map { p ->
                PowerUp(
                    xNorm = p.xNorm,
                    yNorm = p.yNorm,
                    type = try { PowerUpType.valueOf(p.type) } catch (_: Exception) { PowerUpType.WIDE_PADDLE }
                )
            } ?: emptyList()
        )
    }

    var lives by remember { mutableIntStateOf(savedState?.lives ?: 3) }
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
        val state = BreakoutStateData(
            level = level,
            bricks = bricks.map { row ->
                row.map { b ->
                    BrickStateData(
                        row = b.row,
                        col = b.col,
                        hitsLeft = b.hitsLeft,
                        maxHits = b.maxHits,
                        isDestroyed = b.isDestroyed,
                        colorArgb = b.color.toArgb()
                    )
                }
            },
            paddleWidthNorm = paddleWidthNorm,
            paddleXNormalized = paddleXNormalized,
            ballXNormalized = ballXNormalized,
            ballYNormalized = ballYNormalized,
            ballVx = ballVx,
            ballVy = ballVy,
            powerUps = powerUps.map { PowerUpStateData(it.xNorm, it.yNorm, it.type.name) },
            lives = lives,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name
        )
        gameStateStore.saveBreakoutState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(level, bricks, paddleWidthNorm, paddleXNormalized, ballXNormalized, ballYNormalized, ballVx, ballVy, powerUps, lives, score, status) {
        saveCurrentState()
    }

    BackHandler(enabled = true) {
        if (status == GameStatus.RUNNING) {
            status = GameStatus.PAUSED
        } else {
            onBackToHome()
        }
    }

    fun resetBallAndPaddle() {
        paddleWidthNorm = 0.25f
        paddleXNormalized = 0.5f
        ballXNormalized = 0.5f
        ballYNormalized = 0.86f
        val currentSpeedY = 0.0095f * (1f + (level - 1) * 0.04f).coerceAtMost(1.8f)
        val currentSpeedX = 0.007f * (1f + (level - 1) * 0.04f).coerceAtMost(1.8f)
        ballVx = if (kotlin.random.Random.nextBoolean()) currentSpeedX else -currentSpeedX
        ballVy = -currentSpeedY
    }

    fun restartGame() {
        soundManager?.playSound(SoundEffect.CLICK)
        level = 1
        bricks = generateBricksForLevel(1, rowColors)
        powerUps = emptyList()
        lives = 3
        score = 0
        resetBallAndPaddle()
        status = GameStatus.RUNNING
    }

    fun advanceToNextLevel() {
        soundManager?.playSound(SoundEffect.VICTORY)
        level += 1
        score += level * 200
        onScoreUpdated(score)
        bricks = generateBricksForLevel(level, rowColors)
        powerUps = emptyList()
        resetBallAndPaddle()
    }

    // Game loop physics ~60 FPS
    LaunchedEffect(status, level) {
        while (status == GameStatus.RUNNING) {
            delay(16L)

            var nextX = ballXNormalized + ballVx
            var nextY = ballYNormalized + ballVy

            // Wall collisions (Left & Right)
            if (nextX <= 0.03f) {
                nextX = 0.03f
                ballVx = -ballVx
                soundManager?.playSound(SoundEffect.BOUNCE)
            } else if (nextX >= 0.97f) {
                nextX = 0.97f
                ballVx = -ballVx
                soundManager?.playSound(SoundEffect.BOUNCE)
            }

            // Top collision
            if (nextY <= 0.03f) {
                nextY = 0.03f
                ballVy = -ballVy
                soundManager?.playSound(SoundEffect.BOUNCE)
            }

            // Paddle collision
            val paddleYNorm = 0.92f
            if (nextY >= paddleYNorm - 0.02f && nextY <= paddleYNorm + 0.02f && ballVy > 0) {
                if (nextX >= paddleXNormalized - paddleWidthNorm / 2 && nextX <= paddleXNormalized + paddleWidthNorm / 2) {
                    ballVy = -kotlin.math.abs(ballVy)
                    val hitOffset = (nextX - paddleXNormalized) / (paddleWidthNorm / 2)
                    val speedScalar = kotlin.math.sqrt(ballVx * ballVx + ballVy * ballVy)
                    var newVx = hitOffset * (speedScalar * 0.7f)
                    if (kotlin.math.abs(newVx) < 0.0015f) {
                        newVx = if (kotlin.random.Random.nextBoolean()) 0.002f else -0.002f
                    }
                    ballVx = newVx
                    soundManager?.playSound(SoundEffect.BOUNCE)
                }
            }

            // Update PowerUps
            val updatedPowerUps = mutableListOf<PowerUp>()
            for (p in powerUps) {
                val nextPy = p.yNorm + 0.008f
                if (nextPy >= 0.90f && nextPy <= 0.94f && kotlin.math.abs(p.xNorm - paddleXNormalized) <= paddleWidthNorm / 2) {
                    soundManager?.playSound(SoundEffect.BONUS)
                    when (p.type) {
                        PowerUpType.WIDE_PADDLE -> paddleWidthNorm = 0.35f
                        PowerUpType.EXTRA_LIFE -> if (lives < 5) lives++
                        PowerUpType.BONUS_POINTS -> {
                            score += 100
                            onScoreUpdated(score)
                        }
                    }
                } else if (nextPy < 1.0f) {
                    p.yNorm = nextPy
                    updatedPowerUps.add(p)
                }
            }
            powerUps = updatedPowerUps

            // Brick collisions
            val topBrickY = 0.015f
            val brickHeight = 0.04f
            val brickWidth = 1.0f / BRICK_COLS

            if (nextY >= topBrickY && nextY <= topBrickY + BRICK_ROWS * brickHeight) {
                val r = ((nextY - topBrickY) / brickHeight).toInt().coerceIn(0, BRICK_ROWS - 1)
                val c = (nextX / brickWidth).toInt().coerceIn(0, BRICK_COLS - 1)

                val target = bricks[r][c]
                if (!target.isDestroyed) {
                    val updated = bricks.map { row -> row.toMutableList() }.toMutableList()
                    val newHits = target.hitsLeft - 1
                    val isDestroyed = newHits <= 0

                    updated[r][c] = target.copy(hitsLeft = newHits, isDestroyed = isDestroyed)
                    bricks = updated

                    val prevC = (ballXNormalized / brickWidth).toInt().coerceIn(0, BRICK_COLS - 1)
                    val prevR = ((ballYNormalized - topBrickY) / brickHeight).toInt().coerceIn(0, BRICK_ROWS - 1)
                    if (prevC != c && prevR == r) {
                        ballVx = -ballVx
                    } else {
                        ballVy = -ballVy
                    }

                    soundManager?.playSound(SoundEffect.BRICK_HIT)
                    score += if (isDestroyed) target.maxHits * 20 else 10
                    onScoreUpdated(score)

                    // Power-up spawn chance
                    if (isDestroyed && kotlin.random.Random.nextFloat() < 0.25f) {
                        val type = when (kotlin.random.Random.nextInt(3)) {
                            0 -> PowerUpType.WIDE_PADDLE
                            1 -> PowerUpType.EXTRA_LIFE
                            else -> PowerUpType.BONUS_POINTS
                        }
                        powerUps = powerUps + PowerUp(nextX, nextY, type)
                    }

                    // Check if wave/level is cleared
                    if (updated.all { row -> row.all { it.isDestroyed } }) {
                        advanceToNextLevel()
                        nextX = 0.5f
                        nextY = 0.86f
                    }
                }
            }

            // Bottom loss
            if (nextY >= 0.97f) {
                lives--
                soundManager?.playSound(SoundEffect.GAME_OVER)
                if (lives <= 0) {
                    status = GameStatus.GAME_OVER
                    onScoreUpdated(score)
                } else {
                    resetBallAndPaddle()
                    nextX = 0.5f
                    nextY = 0.86f
                }
            } else {
                ballXNormalized = nextX
                ballYNormalized = nextY
            }
        }
    }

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
                text = "BREAK THE BRICK",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonOrange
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
                        tint = NeonOrange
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

        // Info Row: SCORE, LEVEL, LIVES, HIGH (Value on top, label just below)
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
                Text(text = "$level", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonOrange)
                Text(text = "LEVEL", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    repeat(lives) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = "Heart",
                            tint = NeonRed,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(text = "LIVES", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Play Field Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (status == GameStatus.RUNNING) {
                            val newX = paddleXNormalized + dragAmount.x / size.width
                            paddleXNormalized = newX.coerceIn(paddleWidthNorm / 2, 1.0f - paddleWidthNorm / 2)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (status == GameStatus.RUNNING) {
                            val tapXRatio = offset.x / size.width
                            paddleXNormalized = tapXRatio.coerceIn(paddleWidthNorm / 2, 1.0f - paddleWidthNorm / 2)
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val w = size.width
                val h = size.height

                // Draw Bricks
                val topY = h * 0.015f
                val brickH = h * 0.04f
                val brickW = w / BRICK_COLS

                for (r in 0 until BRICK_ROWS) {
                    for (c in 0 until BRICK_COLS) {
                        val b = bricks[r][c]
                        if (!b.isDestroyed) {
                            val alpha = when (b.hitsLeft) {
                                3 -> 1.0f
                                2 -> 0.8f
                                else -> 0.65f
                            }
                            val displayColor = b.color.copy(alpha = alpha)

                            drawRoundRect(
                                color = displayColor,
                                topLeft = Offset(c * brickW + 2f, topY + r * brickH + 2f),
                                size = Size(brickW - 4f, brickH - 4f),
                                cornerRadius = CornerRadius(6f, 6f)
                            )

                            // Inner border for multi-hit bricks
                            if (b.maxHits > 1) {
                                val borderColor = if (b.hitsLeft > 1) Color.White.copy(alpha = 0.8f) else Color.Gray.copy(alpha = 0.5f)
                                drawRoundRect(
                                    color = borderColor,
                                    topLeft = Offset(c * brickW + 4f, topY + r * brickH + 4f),
                                    size = Size(brickW - 8f, brickH - 8f),
                                    cornerRadius = CornerRadius(4f, 4f),
                                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                                )
                            }
                        }
                    }
                }

                // Draw Falling Power-ups (Unique Shapes)
                for (p in powerUps) {
                    val px = p.xNorm * w
                    val py = p.yNorm * h
                    val pr = w * 0.028f

                    when (p.type) {
                        PowerUpType.WIDE_PADDLE -> {
                            // Horizontal Capsule Pill Shape
                            val pillW = pr * 2.4f
                            val pillH = pr * 1.2f
                            drawRoundRect(
                                color = NeonPurple,
                                topLeft = Offset(px - pillW / 2f, py - pillH / 2f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
                            )
                            drawRoundRect(
                                color = Color.White,
                                topLeft = Offset(px - pillW / 2f, py - pillH / 2f),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(pillH / 2f, pillH / 2f),
                                style = Stroke(width = 2f)
                            )
                        }

                        PowerUpType.EXTRA_LIFE -> {
                            // Floating Glowing Heart Shape
                            val heartPath = Path().apply {
                                moveTo(px, py + pr * 0.8f)
                                cubicTo(
                                    px - pr * 1.2f, py,
                                    px - pr * 1.2f, py - pr * 1.1f,
                                    px, py - pr * 0.4f
                                )
                                cubicTo(
                                    px + pr * 1.2f, py - pr * 1.1f,
                                    px + pr * 1.2f, py,
                                    px, py + pr * 0.8f
                                )
                                close()
                            }
                            drawPath(heartPath, color = NeonRed)
                            drawPath(heartPath, color = Color.White, style = Stroke(width = 1.5f))
                        }

                        PowerUpType.BONUS_POINTS -> {
                            // 4-Point Diamond Star Coin Shape
                            val starPath = Path().apply {
                                moveTo(px, py - pr * 1.2f)
                                lineTo(px + pr * 0.4f, py - pr * 0.4f)
                                lineTo(px + pr * 1.2f, py)
                                lineTo(px + pr * 0.4f, py + pr * 0.4f)
                                lineTo(px, py + pr * 1.2f)
                                lineTo(px - pr * 0.4f, py + pr * 0.4f)
                                lineTo(px - pr * 1.2f, py)
                                lineTo(px - pr * 0.4f, py - pr * 0.4f)
                                close()
                            }
                            drawPath(starPath, color = NeonYellow)
                            drawCircle(color = Color.White, radius = pr * 0.35f, center = Offset(px, py))
                        }
                    }
                }

                // Draw Paddle
                val paddleW = w * paddleWidthNorm
                val paddleH = h * 0.025f
                val paddleLeft = paddleXNormalized * w - paddleW / 2
                val paddleTop = h * 0.92f

                drawRoundRect(
                    color = NeonCyan,
                    topLeft = Offset(paddleLeft, paddleTop),
                    size = Size(paddleW, paddleH),
                    cornerRadius = CornerRadius(8f, 8f)
                )

                // Draw Ball with Inner Glow
                val ballRadius = w * 0.025f
                drawCircle(
                    color = NeonYellow,
                    radius = ballRadius,
                    center = Offset(ballXNormalized * w, ballYNormalized * h)
                )
                drawCircle(
                    color = Color.White,
                    radius = ballRadius * 0.4f,
                    center = Offset(ballXNormalized * w - 2f, ballYNormalized * h - 2f)
                )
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
                            text = when {
                                status == GameStatus.READY -> "BREAKOUT!"
                                status == GameStatus.PAUSED -> "PAUSED"
                                status == GameStatus.GAME_OVER -> "GAME OVER!"
                                else -> ""
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (status == GameStatus.GAME_OVER) NeonRed else NeonOrange
                        )

                        if (status == GameStatus.GAME_OVER) {
                            Text(text = "Final Score: $score", fontSize = 16.sp, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                            Text(text = "Highest Level: $level", fontSize = 14.sp, color = NeonOrange, modifier = Modifier.padding(top = 4.dp))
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
                            colors = ButtonDefaults.buttonColors(containerColor = NeonOrange, contentColor = Color.Black)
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
    }
}
