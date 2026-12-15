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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.audio.SoundEffect
import com.nikhil.games.audio.SoundManager
import com.nikhil.games.ui.theme.ArcadeDarkBg
import com.nikhil.games.ui.theme.NeonRed
import com.nikhil.games.ui.theme.NeonYellow
import kotlin.random.Random

enum class BirdHeight { LOW, MEDIUM, HIGH }

data class CactusObstacle(
    var xNormalized: Float,
    val widthNormalized: Float,
    val heightNormalized: Float,
    val isBird: Boolean = false,
    val birdHeight: BirdHeight = BirdHeight.MEDIUM,
    val clusterSize: Int = 1
)

// Authentic Chrome Colors
private val ChromeDayBg = Color(0xFFF7F7F7)
private val ChromeNightBg = Color(0xFF202124)
private val ChromeDayPixel = Color(0xFF535353)
private val ChromeNightPixel = Color(0xFFE8EAED)

@Composable
fun DinoGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null
) {
    var dinoYOffsetNorm by remember { mutableFloatStateOf(0f) } // Height above ground (>= 0)
    var dinoYVelocity by remember { mutableFloatStateOf(0f) }
    var isGrounded by remember { mutableStateOf(true) }
    var isDucking by remember { mutableStateOf(false) }

    var obstacles by remember { mutableStateOf(listOf<CactusObstacle>()) }
    var groundScrollNorm by remember { mutableFloatStateOf(0f) }
    var animTick by remember { mutableLongStateOf(0L) }

    var score by remember { mutableIntStateOf(0) }
    var status by remember { mutableStateOf(GameStatus.READY) }

    val isNightMode = (score / 700) % 2 == 1
    val canvasBgColor = if (isNightMode) ChromeNightBg else ChromeDayBg
    val pixelColor = if (isNightMode) ChromeNightPixel else ChromeDayPixel

    val scorePaint = remember {
        android.graphics.Paint().apply {
            textSize = 38f
            isAntiAlias = true
            typeface = android.graphics.Typeface.MONOSPACE
            textAlign = android.graphics.Paint.Align.RIGHT
        }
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
        dinoYOffsetNorm = 0f
        dinoYVelocity = 0f
        isGrounded = true
        isDucking = false
        obstacles = listOf(
            CactusObstacle(1.2f, 0.05f, 0.12f, isBird = false, clusterSize = 1),
            CactusObstacle(1.7f, 0.08f, 0.14f, isBird = false, clusterSize = 2)
        )
        groundScrollNorm = 0f
        score = 0
        animTick = 0L
        status = GameStatus.RUNNING
    }

    fun jump() {
        if (status == GameStatus.READY || status == GameStatus.GAME_OVER) {
            restartGame()
            dinoYVelocity = 0.032f
            isGrounded = false
            isDucking = false
            soundManager?.playSound(SoundEffect.JUMP)
        } else if (status == GameStatus.RUNNING && isGrounded) {
            dinoYVelocity = 0.032f
            isGrounded = false
            isDucking = false
            soundManager?.playSound(SoundEffect.JUMP)
        }
    }

    // VSYNC-Synchronized Physics & Animation Loop (60Hz, 90Hz, 120Hz displays with zero stutter)
    LaunchedEffect(status) {
        var lastTime = 0L
        while (status == GameStatus.RUNNING) {
            withFrameMillis { frameTime ->
                if (lastTime == 0L) {
                    lastTime = frameTime
                }
                val deltaSec = ((frameTime - lastTime) / 1000f).coerceIn(0.001f, 0.05f)
                lastTime = frameTime
                val dtMultiplier = deltaSec * 60f

                animTick++

                // Gravity & Jump Physics
                if (!isGrounded) {
                    dinoYOffsetNorm += dinoYVelocity * dtMultiplier
                    dinoYVelocity -= 0.0018f * dtMultiplier // Gravity pulls down

                    if (dinoYOffsetNorm <= 0f) {
                        dinoYOffsetNorm = 0f
                        dinoYVelocity = 0f
                        isGrounded = true
                    }
                }

                val currentSpeed = (0.012f + (score / 1000f) * 0.004f) * dtMultiplier
                groundScrollNorm = (groundScrollNorm + currentSpeed) % 0.1f

                val dinoXNorm = 0.12f
                val dinoWidthNorm = if (isDucking && isGrounded) 0.12f else 0.07f
                val dinoHeightNorm = if (isDucking && isGrounded) 0.09f else 0.16f
                val groundYNorm = 0.78f
                val dinoBottomNorm = groundYNorm - dinoYOffsetNorm
                val dinoTopNorm = dinoBottomNorm - dinoHeightNorm

                val updatedObstacles = mutableListOf<CactusObstacle>()
                var hitCollision = false

                for (obs in obstacles) {
                    val nextX = obs.xNormalized - currentSpeed
                    if (nextX + obs.widthNormalized > -0.1f) {
                        obs.xNormalized = nextX
                        updatedObstacles.add(obs)

                        val obsLeft = obs.xNormalized
                        val obsRight = obs.xNormalized + obs.widthNormalized

                        val obsBottom = if (obs.isBird) {
                            when (obs.birdHeight) {
                                BirdHeight.HIGH -> 0.50f
                                BirdHeight.MEDIUM -> 0.66f
                                BirdHeight.LOW -> 0.74f
                            }
                        } else {
                            groundYNorm
                        }
                        val obsTop = obsBottom - obs.heightNormalized

                        val overlapX = (dinoXNorm < obsRight) && (dinoXNorm + dinoWidthNorm > obsLeft)
                        val overlapY = (dinoBottomNorm > obsTop) && (dinoTopNorm < obsBottom)

                        if (overlapX && overlapY) {
                            hitCollision = true
                        }
                    }
                }

                val lastObstacleX = updatedObstacles.lastOrNull()?.xNormalized ?: 0f
                if (lastObstacleX < 0.65f) {
                    val nextSpawnX = 1.0f + Random.nextFloat() * 0.45f
                    val isBird = score > 150 && Random.nextFloat() < 0.35f

                    if (isBird) {
                        val birdH = when (Random.nextInt(3)) {
                            0 -> BirdHeight.HIGH
                            1 -> BirdHeight.MEDIUM
                            else -> BirdHeight.LOW
                        }
                        updatedObstacles.add(
                            CactusObstacle(
                                xNormalized = nextSpawnX,
                                widthNormalized = 0.08f,
                                heightNormalized = 0.08f,
                                isBird = true,
                                birdHeight = birdH
                            )
                        )
                    } else {
                        val cSize = Random.nextInt(1, 4)
                        val wNorm = 0.04f * cSize
                        val hNorm = 0.11f + Random.nextFloat() * 0.05f
                        updatedObstacles.add(
                            CactusObstacle(
                                xNormalized = nextSpawnX,
                                widthNormalized = wNorm,
                                heightNormalized = hNorm,
                                isBird = false,
                                clusterSize = cSize
                            )
                        )
                    }
                }

                obstacles = updatedObstacles

                if (hitCollision) {
                    status = GameStatus.GAME_OVER
                    soundManager?.playSound(SoundEffect.EXPLOSION)
                    onScoreUpdated(score)
                } else {
                    score += 1
                    if (score > 0 && score % 100 == 0) {
                        soundManager?.playSound(SoundEffect.MILESTONE)
                    }
                    if (score % 25 == 0) {
                        onScoreUpdated(score)
                    }
                }
            }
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
                text = "CHROME DINO RUN",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonYellow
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

        Spacer(modifier = Modifier.height(8.dp))

        // Main Chrome Canvas
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(canvasBgColor, shape = RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    var totalDragY = 0f
                    detectDragGestures(
                        onDragStart = {
                            totalDragY = 0f
                            isDucking = false
                        },
                        onDragEnd = {
                            if (totalDragY < -20f) {
                                jump()
                            } else if (totalDragY > 20f) {
                                isDucking = true
                            }
                        },
                        onDragCancel = {
                            totalDragY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragY += dragAmount.y
                            if (totalDragY > 25f && isGrounded && status == GameStatus.RUNNING) {
                                isDucking = true
                            }
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures {
                        jump()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                val w = size.width
                val h = size.height
                val groundY = h * 0.78f

                // Draw Chrome 5-Digit Padded Score Display
                val formattedScoreText = "HI %05d  %05d".format(highScore, score)
                scorePaint.color = if (isNightMode) 0xFFE8EAED.toInt() else 0xFF535353.toInt()
                drawContext.canvas.nativeCanvas.drawText(formattedScoreText, w - 16f, 48f, scorePaint)

                // Draw Night Mode Crescent Moon & Stars
                if (isNightMode) {
                    // Crescent Moon
                    drawCircle(
                        color = ChromeNightPixel,
                        radius = 18f,
                        center = Offset(w * 0.75f, h * 0.18f)
                    )
                    drawCircle(
                        color = ChromeNightBg,
                        radius = 15f,
                        center = Offset(w * 0.73f, h * 0.16f)
                    )
                    // Stars
                    drawCircle(color = ChromeNightPixel.copy(alpha = 0.7f), radius = 2.5f, center = Offset(w * 0.2f, h * 0.12f))
                    drawCircle(color = ChromeNightPixel.copy(alpha = 0.7f), radius = 2f, center = Offset(w * 0.45f, h * 0.22f))
                    drawCircle(color = ChromeNightPixel.copy(alpha = 0.7f), radius = 3f, center = Offset(w * 0.6f, h * 0.1f))
                }

                // Draw Ground Horizon Line
                drawLine(
                    color = pixelColor,
                    start = Offset(0f, groundY),
                    end = Offset(w, groundY),
                    strokeWidth = 3.5f
                )

                // Ground pebbles and bumps
                for (i in 0..16) {
                    val pX = ((i * 0.08f - groundScrollNorm) % 1.0f + 1.0f) % 1.0f * w
                    drawRect(
                        color = pixelColor,
                        topLeft = Offset(pX, groundY + 6f + (i % 3) * 4f),
                        size = Size(6f + (i % 2) * 4f, 2.5f)
                    )
                }

                // Draw Chrome T-Rex Dino
                val dinoX = w * 0.12f
                val dinoY = groundY - (dinoYOffsetNorm * h)

                if (isDucking && isGrounded) {
                    // Ducking Pose (Horizontal low profile)
                    val duckW = w * 0.12f
                    val duckH = h * 0.09f
                    val duckTop = dinoY - duckH

                    // Body
                    drawRoundRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX, duckTop + duckH * 0.3f),
                        size = Size(duckW * 0.85f, duckH * 0.7f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Head
                    drawRoundRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX + duckW * 0.5f, duckTop),
                        size = Size(duckW * 0.5f, duckH * 0.6f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Eye
                    val eyeColor = if (isNightMode) ChromeNightBg else ChromeDayBg
                    drawRect(
                        color = eyeColor,
                        topLeft = Offset(dinoX + duckW * 0.82f, duckTop + duckH * 0.15f),
                        size = Size(duckW * 0.08f, duckH * 0.15f)
                    )
                    // Moving legs
                    val legStep = (animTick / 5) % 2
                    if (legStep == 0L) {
                        drawRect(color = pixelColor, topLeft = Offset(dinoX + duckW * 0.2f, dinoY - 8f), size = Size(6f, 10f))
                    } else {
                        drawRect(color = pixelColor, topLeft = Offset(dinoX + duckW * 0.6f, dinoY - 8f), size = Size(6f, 10f))
                    }
                } else {
                    // Standing / Running Pose
                    val standW = w * 0.07f
                    val standH = h * 0.16f
                    val standTop = dinoY - standH

                    // Body & Back
                    drawRoundRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX, standTop + standH * 0.35f),
                        size = Size(standW * 0.85f, standH * 0.45f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Head & Snout
                    drawRoundRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX + standW * 0.25f, standTop),
                        size = Size(standW * 0.8f, standH * 0.4f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                    // Eye
                    val eyeColor = if (isNightMode) ChromeNightBg else ChromeDayBg
                    drawRect(
                        color = eyeColor,
                        topLeft = Offset(dinoX + standW * 0.75f, standTop + standH * 0.1f),
                        size = Size(standW * 0.12f, standH * 0.08f)
                    )
                    // Small Front Arm
                    drawRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX + standW * 0.8f, standTop + standH * 0.48f),
                        size = Size(standW * 0.25f, standH * 0.08f)
                    )
                    // Tail
                    drawRoundRect(
                        color = pixelColor,
                        topLeft = Offset(dinoX - standW * 0.25f, standTop + standH * 0.4f),
                        size = Size(standW * 0.35f, standH * 0.2f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )

                    // Legs with running animation
                    if (isGrounded) {
                        val legStep = (animTick / 6) % 2
                        if (legStep == 0L) {
                            // Left leg down
                            drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.2f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.22f))
                            // Right leg bent
                            drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.55f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.12f))
                        } else {
                            // Left leg bent
                            drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.2f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.12f))
                            // Right leg down
                            drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.55f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.22f))
                        }
                    } else {
                        // Jump pose legs
                        drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.25f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.18f))
                        drawRect(color = pixelColor, topLeft = Offset(dinoX + standW * 0.5f, dinoY - standH * 0.2f), size = Size(6f, standH * 0.18f))
                    }
                }

                // Draw Obstacles (Cacti & Flapping Pterodactyls)
                for (obs in obstacles) {
                    val obsX = obs.xNormalized * w
                    val obsW = obs.widthNormalized * w
                    val obsH = obs.heightNormalized * h

                    if (obs.isBird) {
                        // Pterodactyl Bird
                        val birdYNorm = when (obs.birdHeight) {
                            BirdHeight.HIGH -> 0.50f
                            BirdHeight.MEDIUM -> 0.66f
                            BirdHeight.LOW -> 0.74f
                        }
                        val birdBottom = birdYNorm * h
                        val birdTop = birdBottom - obsH

                        // Body
                        drawRoundRect(
                            color = pixelColor,
                            topLeft = Offset(obsX, birdTop + obsH * 0.3f),
                            size = Size(obsW * 0.7f, obsH * 0.4f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                        // Head & Beak
                        drawRoundRect(
                            color = pixelColor,
                            topLeft = Offset(obsX - obsW * 0.25f, birdTop + obsH * 0.2f),
                            size = Size(obsW * 0.35f, obsH * 0.3f),
                            cornerRadius = CornerRadius(2f, 2f)
                        )

                        // Flapping Wing
                        val wingUp = (animTick / 8) % 2 == 0L
                        if (wingUp) {
                            drawRoundRect(
                                color = pixelColor,
                                topLeft = Offset(obsX + obsW * 0.2f, birdTop - obsH * 0.5f),
                                size = Size(obsW * 0.3f, obsH * 0.8f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        } else {
                            drawRoundRect(
                                color = pixelColor,
                                topLeft = Offset(obsX + obsW * 0.2f, birdTop + obsH * 0.5f),
                                size = Size(obsW * 0.3f, obsH * 0.8f),
                                cornerRadius = CornerRadius(2f, 2f)
                            )
                        }
                    } else {
                        // Cactus Cluster (1, 2, or 3 cacti)
                        val singleW = obsW / obs.clusterSize
                        for (k in 0 until obs.clusterSize) {
                            val cX = obsX + k * singleW
                            val cTop = groundY - obsH

                            // Main Stem
                            drawRoundRect(
                                color = pixelColor,
                                topLeft = Offset(cX + singleW * 0.35f, cTop),
                                size = Size(singleW * 0.3f, obsH),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                            // Left Arm
                            drawRect(
                                color = pixelColor,
                                topLeft = Offset(cX + singleW * 0.1f, cTop + obsH * 0.3f),
                                size = Size(singleW * 0.3f, 6f)
                            )
                            drawRect(
                                color = pixelColor,
                                topLeft = Offset(cX + singleW * 0.1f, cTop + obsH * 0.15f),
                                size = Size(6f, obsH * 0.2f)
                            )
                            // Right Arm
                            drawRect(
                                color = pixelColor,
                                topLeft = Offset(cX + singleW * 0.6f, cTop + obsH * 0.45f),
                                size = Size(singleW * 0.3f, 6f)
                            )
                            drawRect(
                                color = pixelColor,
                                topLeft = Offset(cX + singleW * 0.8f, cTop + obsH * 0.3f),
                                size = Size(6f, obsH * 0.2f)
                            )
                        }
                    }
                }
            }

            // Status / Pause / Game Over Overlay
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
                                GameStatus.READY -> "CHROME DINO RUN"
                                GameStatus.PAUSED -> "PAUSED"
                                GameStatus.GAME_OVER -> "G A M E  O V E R"
                                else -> ""
                            },
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (status == GameStatus.GAME_OVER) NeonRed else NeonYellow
                        )

                        if (status == GameStatus.GAME_OVER) {
                            Text(
                                text = "Score: %05d".format(score),
                                fontSize = 16.sp,
                                fontFamily = FontFamily.Monospace,
                                color = Color.White,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "TAP / SWIPE UP TO JUMP • SWIPE DOWN TO DUCK",
                            fontSize = 11.sp,
                            color = Color.LightGray
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Button(
                            onClick = {
                                if (status == GameStatus.PAUSED) {
                                    status = GameStatus.RUNNING
                                    soundManager?.playSound(SoundEffect.CLICK)
                                } else {
                                    jump()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonYellow, contentColor = Color.Black)
                        ) {
                            Icon(
                                imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Refresh,
                                contentDescription = if (status == GameStatus.PAUSED) "Resume" else "Restart"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (status) {
                                    GameStatus.READY -> "PRESS TO RUN"
                                    GameStatus.PAUSED -> "RESUME"
                                    else -> "RESTART"
                                },
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}
