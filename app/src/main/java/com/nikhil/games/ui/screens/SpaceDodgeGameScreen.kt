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
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.abs
import kotlin.math.exp
import kotlin.random.Random

data class Hazard(
    val lane: Int, // 0 = Left, 1 = Middle, 2 = Right
    val yNorm: Float = -0.1f,
    val isShieldPowerUp: Boolean = false,
    val color: Color = listOf(NeonRed, NeonOrange, NeonPink, NeonYellow).random()
)

@Composable
fun SpaceDodgeGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null
) {
    var playerLane by remember { mutableIntStateOf(1) } // Target lane 0, 1, or 2
    var currentShipXNorm by remember { mutableFloatStateOf(0.5f) } // Smoothly animated X position
    var hazards by remember { mutableStateOf(listOf<Hazard>()) }
    var shieldActiveTicks by remember { mutableIntStateOf(0) }

    var elapsedTimeSec by remember { mutableFloatStateOf(0f) }
    var currentSpeedMps by remember { mutableFloatStateOf(1.0f) } // Starting speed 1 m/s
    var spawnTimerMs by remember { mutableFloatStateOf(0f) }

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
        playerLane = 1
        currentShipXNorm = 0.5f
        hazards = emptyList()
        shieldActiveTicks = 0
        elapsedTimeSec = 0f
        currentSpeedMps = 1.0f
        spawnTimerMs = 0f
        score = 0
        status = GameStatus.RUNNING
    }

    fun shiftLeft() {
        if (status == GameStatus.RUNNING && playerLane > 0) {
            playerLane--
            soundManager?.playSound(SoundEffect.MOVE)
        }
    }

    fun shiftRight() {
        if (status == GameStatus.RUNNING && playerLane < 2) {
            playerLane++
            soundManager?.playSound(SoundEffect.MOVE)
        }
    }

    // VSYNC-Synchronized Physics Loop (Supports 60Hz, 90Hz, 120Hz displays with zero stutter)
    LaunchedEffect(status) {
        var lastTime = 0L
        while (status == GameStatus.RUNNING) {
            withFrameMillis { frameTime ->
                if (lastTime == 0L) {
                    lastTime = frameTime
                }
                val deltaSec = ((frameTime - lastTime) / 1000f).coerceIn(0.001f, 0.05f)
                lastTime = frameTime

                // Starting speed 1.0 m/s, increasing very slowly over time (+0.05 m/s per second)
                elapsedTimeSec += deltaSec
                currentSpeedMps = (1.0f + elapsedTimeSec * 0.05f).coerceAtMost(20.0f)

                // Smooth spaceship glide
                val targetXNorm = (playerLane * 0.333f) + 0.166f
                currentShipXNorm += (targetXNorm - currentShipXNorm) * (1f - exp(-18f * deltaSec))

                if (shieldActiveTicks > 0) {
                    shieldActiveTicks--
                }

                // Falling speed normalized per second (starts at ~0.33f/sec when speed is 1 m/s)
                val fallingSpeedPerSec = 0.25f + currentSpeedMps * 0.08f
                val spawnIntervalMs = (800f - (currentSpeedMps * 20f)).coerceAtLeast(300f)

                spawnTimerMs += deltaSec * 1000f
                if (spawnTimerMs >= spawnIntervalMs) {
                    spawnTimerMs = 0f
                    val randomLane = Random.nextInt(3)
                    val isShield = Random.nextFloat() < 0.15f
                    hazards = hazards + Hazard(lane = randomLane, isShieldPowerUp = isShield)
                }

                val updatedHazards = mutableListOf<Hazard>()
                var hitCollision = false

                for (h in hazards) {
                    val nextY = h.yNorm + fallingSpeedPerSec * deltaSec
                    val hazardXNorm = (h.lane * 0.333f) + 0.166f

                    // Collision check
                    if (nextY >= 0.78f && nextY <= 0.90f && abs(hazardXNorm - currentShipXNorm) < 0.14f) {
                        if (h.isShieldPowerUp) {
                            shieldActiveTicks = 180
                            score += 30
                            soundManager?.playSound(SoundEffect.SHIELD)
                            onScoreUpdated(score)
                        } else if (shieldActiveTicks <= 0) {
                            hitCollision = true
                        }
                    } else if (nextY < 1.1f) {
                        updatedHazards.add(h.copy(yNorm = nextY))
                    } else {
                        score += 10
                        onScoreUpdated(score)
                    }
                }

                hazards = updatedHazards

                if (hitCollision) {
                    status = GameStatus.GAME_OVER
                    soundManager?.playSound(SoundEffect.EXPLOSION)
                    onScoreUpdated(score)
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
                text = "SPACE DODGE",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NeonPurple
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

        // Info Row: Score, Speed m/s & High Score
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = "SCORE: $score", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonCyan)

            Text(
                text = "SPEED: %.1f m/s".format(currentSpeedMps),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = NeonOrange
            )

            if (shieldActiveTicks > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Shield, contentDescription = "Shield", tint = NeonGreen, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(text = "SHIELD", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
                }
            }

            Text(text = "HIGH: $highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Full Screen Game Canvas with Swipe Left/Right Gesture Detection
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    var totalDragX = 0f
                    detectDragGestures(
                        onDragStart = { totalDragX = 0f },
                        onDragEnd = {
                            if (totalDragX < -25f) {
                                shiftLeft()
                            } else if (totalDragX > 25f) {
                                shiftRight()
                            }
                        },
                        onDragCancel = { totalDragX = 0f },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragX += dragAmount.x
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (status == GameStatus.RUNNING) {
                            val tapXRatio = offset.x / size.width
                            playerLane = when {
                                tapXRatio < 0.33f -> 0
                                tapXRatio < 0.66f -> 1
                                else -> 2
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val w = size.width
                val h = size.height

                val laneWidth = w / 3f

                // Draw Lane Dividers
                for (i in 1..2) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.12f),
                        start = Offset(i * laneWidth, 0f),
                        end = Offset(i * laneWidth, h),
                        strokeWidth = 2f
                    )
                }

                // Highlight active target lane
                val activeLaneX = playerLane * laneWidth
                drawRect(
                    color = NeonPurple.copy(alpha = 0.08f),
                    topLeft = Offset(activeLaneX, 0f),
                    size = Size(laneWidth, h)
                )

                // Draw Falling Hazards & Power-ups
                for (hz in hazards) {
                    val hzX = hz.lane * laneWidth + laneWidth / 2f
                    val hzY = hz.yNorm * h
                    val hzRadius = laneWidth * 0.22f

                    if (hz.isShieldPowerUp) {
                        drawCircle(
                            color = NeonGreen,
                            radius = hzRadius,
                            center = Offset(hzX, hzY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = hzRadius * 0.5f,
                            center = Offset(hzX, hzY)
                        )
                    } else {
                        drawCircle(
                            color = hz.color,
                            radius = hzRadius,
                            center = Offset(hzX, hzY)
                        )
                        drawCircle(
                            color = Color.White,
                            radius = hzRadius * 0.4f,
                            center = Offset(hzX, hzY)
                        )
                    }
                }

                // Draw Smoothly Animated Spaceship at Bottom
                val shipCenterX = currentShipXNorm * w
                val shipCenterY = h * 0.85f
                val shipW = laneWidth * 0.6f
                val shipH = h * 0.08f

                // Shield Aura if active
                if (shieldActiveTicks > 0) {
                    drawCircle(
                        color = NeonGreen.copy(alpha = 0.4f),
                        radius = shipW * 0.8f,
                        center = Offset(shipCenterX, shipCenterY)
                    )
                }

                // Thruster flame
                drawCircle(
                    color = NeonOrange,
                    radius = shipW * 0.25f,
                    center = Offset(shipCenterX, shipCenterY + shipH * 0.6f)
                )

                // Main Spaceship Body
                drawRoundRect(
                    color = NeonCyan,
                    topLeft = Offset(shipCenterX - shipW / 2f, shipCenterY - shipH / 2f),
                    size = Size(shipW, shipH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                // Cockpit
                drawCircle(
                    color = NeonPink,
                    radius = shipW * 0.2f,
                    center = Offset(shipCenterX, shipCenterY - shipH * 0.2f)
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
                            text = when (status) {
                                GameStatus.READY -> "SPACE DODGE"
                                GameStatus.PAUSED -> "PAUSED"
                                GameStatus.GAME_OVER -> "GAME OVER!"
                                else -> ""
                            },
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (status == GameStatus.GAME_OVER) NeonRed else NeonPurple
                        )

                        if (status == GameStatus.GAME_OVER) {
                            Text(text = "Final Score: $score", fontSize = 16.sp, color = Color.White, modifier = Modifier.padding(top = 8.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "SWIPE LEFT / RIGHT OR TAP LANES TO DODGE!",
                            fontSize = 12.sp,
                            color = Color.LightGray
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
                            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple, contentColor = Color.White)
                        ) {
                            Icon(
                                imageVector = if (status == GameStatus.PAUSED) Icons.Default.PlayArrow else Icons.Default.Refresh,
                                contentDescription = if (status == GameStatus.PAUSED) "Resume" else "Restart"
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = when (status) {
                                    GameStatus.READY -> "START DODGE"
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
