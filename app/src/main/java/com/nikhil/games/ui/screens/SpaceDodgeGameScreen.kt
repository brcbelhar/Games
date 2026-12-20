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
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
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
import androidx.compose.runtime.DisposableEffect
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
import com.nikhil.games.data.GameStateStore
import com.nikhil.games.data.HazardStateData
import com.nikhil.games.data.SpaceDodgeStateData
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

enum class HazardType { ASTEROID, SPIKY_MINE, PLASMA_STAR, CRYSTAL }

data class Hazard(
    val lane: Int, // 0 = Left, 1 = Middle, 2 = Right
    val yNorm: Float = -0.1f,
    val isShieldPowerUp: Boolean = false,
    val type: HazardType = HazardType.entries.random(),
    val color: Color = listOf(NeonRed, NeonOrange, NeonPink, NeonYellow).random()
)

data class Star(
    var xNorm: Float,
    var yNorm: Float,
    val speed: Float,
    val radius: Float
)

@Composable
fun SpaceDodgeGameScreen(
    highScore: Int,
    onScoreUpdated: (Int) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null,
    gameStateStore: GameStateStore? = null
) {
    val savedState = remember { gameStateStore?.loadSpaceDodgeState() }

    var playerLane by remember { mutableIntStateOf(savedState?.playerLane ?: 1) }
    var currentShipXNorm by remember { mutableFloatStateOf(savedState?.currentShipXNorm ?: 0.5f) }
    var hazards by remember {
        mutableStateOf<List<Hazard>>(
            savedState?.hazards?.map { h ->
                Hazard(
                    lane = h.lane,
                    yNorm = h.yNorm,
                    isShieldPowerUp = h.isShieldPowerUp,
                    type = try { HazardType.valueOf(h.type) } catch (_: Exception) { HazardType.ASTEROID },
                    color = Color(h.colorArgb)
                )
            } ?: emptyList()
        )
    }
    var shieldTimeLeftSec by remember { mutableFloatStateOf(savedState?.shieldTimeLeftSec ?: 0f) }

    var elapsedTimeSec by remember { mutableFloatStateOf(savedState?.elapsedTimeSec ?: 0f) }
    var currentSpeedMps by remember { mutableFloatStateOf(savedState?.currentSpeedMps ?: 1.0f) }
    var spawnTimerMs by remember { mutableFloatStateOf(0f) }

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
        val state = SpaceDodgeStateData(
            playerLane = playerLane,
            currentShipXNorm = currentShipXNorm,
            hazards = hazards.map { h ->
                HazardStateData(
                    lane = h.lane,
                    yNorm = h.yNorm,
                    isShieldPowerUp = h.isShieldPowerUp,
                    type = h.type.name,
                    colorArgb = h.color.toArgb()
                )
            },
            shieldTimeLeftSec = shieldTimeLeftSec,
            elapsedTimeSec = elapsedTimeSec,
            currentSpeedMps = currentSpeedMps,
            score = score,
            status = if (status == GameStatus.RUNNING) "PAUSED" else status.name
        )
        gameStateStore.saveSpaceDodgeState(state)
    }

    DisposableEffect(Unit) {
        onDispose {
            saveCurrentState()
        }
    }

    LaunchedEffect(playerLane, currentShipXNorm, hazards, shieldTimeLeftSec, elapsedTimeSec, currentSpeedMps, score, status) {
        saveCurrentState()
    }

    // Parallax background starfield
    var stars by remember {
        mutableStateOf(
            List(30) {
                Star(
                    xNorm = Random.nextFloat(),
                    yNorm = Random.nextFloat(),
                    speed = 0.2f + Random.nextFloat() * 0.4f,
                    radius = 1.0f + Random.nextFloat() * 2.0f
                )
            }
        )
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
        playerLane = 1
        currentShipXNorm = 0.5f
        hazards = emptyList()
        shieldTimeLeftSec = 0f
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

    // VSYNC-Synchronized Physics Loop
    LaunchedEffect(status) {
        var lastTime = 0L
        while (status == GameStatus.RUNNING) {
            withFrameMillis { frameTime ->
                if (lastTime == 0L) {
                    lastTime = frameTime
                }
                val deltaSec = ((frameTime - lastTime) / 1000f).coerceIn(0.001f, 0.05f)
                lastTime = frameTime

                // Speed progression over time (+0.05 m/s per second, capped at 18 m/s)
                elapsedTimeSec += deltaSec
                currentSpeedMps = (1.0f + elapsedTimeSec * 0.05f).coerceAtMost(18.0f)

                // Smooth spaceship glide animation
                val targetXNorm = (playerLane * 0.333f) + 0.166f
                currentShipXNorm += (targetXNorm - currentShipXNorm) * (1f - exp(-20f * deltaSec))

                // Frame-rate independent shield duration
                if (shieldTimeLeftSec > 0f) {
                    shieldTimeLeftSec = (shieldTimeLeftSec - deltaSec).coerceAtLeast(0f)
                }

                // Update starfield animation
                stars.forEach { star ->
                    star.yNorm = (star.yNorm + star.speed * (0.3f + currentSpeedMps * 0.1f) * deltaSec) % 1.0f
                }

                // Hazard falling speed & spawn interval
                val fallingSpeedPerSec = 0.28f + currentSpeedMps * 0.07f
                val spawnIntervalMs = (850f - (currentSpeedMps * 25f)).coerceAtLeast(320f)

                spawnTimerMs += deltaSec * 1000f
                if (spawnTimerMs >= spawnIntervalMs) {
                    spawnTimerMs = 0f
                    // Fair spawning check: guarantee at least one lane remains clear across top screen
                    val upperHazardsLanes = hazards.filter { it.yNorm < 0.45f && !it.isShieldPowerUp }.map { it.lane }.toSet()
                    val availableLanes = if (upperHazardsLanes.size >= 2) {
                        (0..2).filter { it in upperHazardsLanes }
                    } else {
                        (0..2).toList()
                    }
                    val selectedLane = if (availableLanes.isNotEmpty()) availableLanes.random() else Random.nextInt(3)
                    val isShield = Random.nextFloat() < 0.12f
                    hazards = hazards + Hazard(lane = selectedLane, isShieldPowerUp = isShield)
                }

                val updatedHazards = mutableListOf<Hazard>()
                var hitCollision = false

                for (h in hazards) {
                    val nextY = h.yNorm + fallingSpeedPerSec * deltaSec
                    val hazardXNorm = (h.lane * 0.333f) + 0.166f

                    // Accurate Bounding Box Collision Check
                    val verticalOverlap = nextY >= 0.78f && nextY <= 0.90f
                    val horizontalOverlap = if (h.lane == playerLane) {
                        abs(hazardXNorm - currentShipXNorm) < 0.12f
                    } else {
                        abs(hazardXNorm - currentShipXNorm) < 0.08f
                    }

                    if (verticalOverlap && horizontalOverlap) {
                        if (h.isShieldPowerUp) {
                            shieldTimeLeftSec = 5.0f // 5 Seconds of invincibility
                            score += 30
                            soundManager?.playSound(SoundEffect.SHIELD)
                            onScoreUpdated(score)
                        } else if (shieldTimeLeftSec <= 0f) {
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
                text = "SPACE DODGE",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = NeonPurple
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
                        tint = NeonPurple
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

        // Info Row: SCORE, SPEED, SHIELD, HIGH (Value on top, label just below)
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
                Text(
                    text = "%.1f m/s".format(currentSpeedMps),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonOrange
                )
                Text(text = "SPEED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (shieldTimeLeftSec > 0f) "%.1fs".format(shieldTimeLeftSec) else "OFF",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (shieldTimeLeftSec > 0f) NeonGreen else Color.Gray
                )
                Text(text = "SHIELD", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "$highScore", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                Text(text = "HIGH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Full Screen Game Canvas with Immediate Drag & Tap Gestures
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ArcadeCardBg, shape = RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    var accumulatedDragX = 0f
                    detectDragGestures(
                        onDragStart = { accumulatedDragX = 0f },
                        onDragEnd = { accumulatedDragX = 0f },
                        onDragCancel = { accumulatedDragX = 0f },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            accumulatedDragX += dragAmount.x
                            if (accumulatedDragX < -18f) {
                                shiftLeft()
                                accumulatedDragX = 0f
                            } else if (accumulatedDragX > 18f) {
                                shiftRight()
                                accumulatedDragX = 0f
                            }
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
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                val w = size.width
                val h = size.height
                val laneWidth = w / 3f

                // Draw Animated Space Starfield
                for (s in stars) {
                    drawCircle(
                        color = Color.White.copy(alpha = (0.3f + s.radius * 0.2f).coerceAtMost(0.9f)),
                        radius = s.radius,
                        center = Offset(s.xNorm * w, s.yNorm * h)
                    )
                }

                // Draw Lane Dividers
                for (i in 1..2) {
                    drawLine(
                        color = NeonPurple.copy(alpha = 0.25f),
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

                // Draw Unique Non-Ball Hazards & Shield Badge
                for (hz in hazards) {
                    val hzX = hz.lane * laneWidth + laneWidth / 2f
                    val hzY = hz.yNorm * h
                    val hzRadius = laneWidth * 0.22f

                    if (hz.isShieldPowerUp) {
                        // Shield Crest / Badge Shape
                        val shieldBadge = Path().apply {
                            moveTo(hzX, hzY - hzRadius * 1.1f)
                            lineTo(hzX + hzRadius * 0.9f, hzY - hzRadius * 0.6f)
                            lineTo(hzX + hzRadius * 0.7f, hzY + hzRadius * 0.6f)
                            lineTo(hzX, hzY + hzRadius * 1.1f)
                            lineTo(hzX - hzRadius * 0.7f, hzY + hzRadius * 0.6f)
                            lineTo(hzX - hzRadius * 0.9f, hzY - hzRadius * 0.6f)
                            close()
                        }
                        drawPath(shieldBadge, color = NeonGreen)
                        drawPath(shieldBadge, color = Color.White, style = Stroke(width = 3f))
                    } else {
                        when (hz.type) {
                            HazardType.ASTEROID -> {
                                // Jagged 7-point Rocky Polygon Asteroid
                                val rockPath = Path().apply {
                                    val points = 7
                                    for (i in 0 until points) {
                                        val angle = i * 2 * Math.PI / points
                                        val rVar = hzRadius * (0.75f + (i % 3) * 0.12f)
                                        val px = hzX + (rVar * Math.cos(angle)).toFloat()
                                        val py = hzY + (rVar * Math.sin(angle)).toFloat()
                                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                    close()
                                }
                                drawPath(rockPath, color = hz.color)
                                drawCircle(
                                    color = Color.Black.copy(alpha = 0.35f),
                                    radius = hzRadius * 0.28f,
                                    center = Offset(hzX - hzRadius * 0.2f, hzY - hzRadius * 0.2f)
                                )
                            }

                            HazardType.SPIKY_MINE -> {
                                // 8-Spiked Naval/Space Mine
                                val minePath = Path().apply {
                                    val spikes = 8
                                    for (i in 0 until spikes * 2) {
                                        val angle = i * Math.PI / spikes
                                        val r = if (i % 2 == 0) hzRadius * 1.22f else hzRadius * 0.58f
                                        val px = hzX + (r * Math.cos(angle)).toFloat()
                                        val py = hzY + (r * Math.sin(angle)).toFloat()
                                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                                    }
                                    close()
                                }
                                drawPath(minePath, color = NeonRed)
                                drawCircle(color = Color.Black, radius = hzRadius * 0.45f, center = Offset(hzX, hzY))
                                drawCircle(color = NeonYellow, radius = hzRadius * 0.22f, center = Offset(hzX, hzY))
                            }

                            HazardType.PLASMA_STAR -> {
                                // 4-Point Energy Plasma Star
                                val starPath = Path().apply {
                                    moveTo(hzX, hzY - hzRadius * 1.25f)
                                    lineTo(hzX + hzRadius * 0.35f, hzY - hzRadius * 0.35f)
                                    lineTo(hzX + hzRadius * 1.25f, hzY)
                                    lineTo(hzX + hzRadius * 0.35f, hzY + hzRadius * 0.35f)
                                    lineTo(hzX, hzY + hzRadius * 1.25f)
                                    lineTo(hzX - hzRadius * 0.35f, hzY + hzRadius * 0.35f)
                                    lineTo(hzX - hzRadius * 1.25f, hzY)
                                    lineTo(hzX - hzRadius * 0.35f, hzY - hzRadius * 0.35f)
                                    close()
                                }
                                drawPath(starPath, color = NeonPink)
                                drawCircle(color = Color.White, radius = hzRadius * 0.32f, center = Offset(hzX, hzY))
                            }

                            HazardType.CRYSTAL -> {
                                // Vertical Diamond Crystal Prism
                                val crystalPath = Path().apply {
                                    moveTo(hzX, hzY - hzRadius * 1.25f)
                                    lineTo(hzX + hzRadius * 0.72f, hzY)
                                    lineTo(hzX, hzY + hzRadius * 1.25f)
                                    lineTo(hzX - hzRadius * 0.72f, hzY)
                                    close()
                                }
                                drawPath(crystalPath, color = NeonCyan)
                                drawPath(crystalPath, color = Color.White, style = Stroke(width = 2f))
                            }
                        }
                    }
                }

                // Draw Smoothly Animated Spaceship at Bottom
                val shipCenterX = currentShipXNorm * w
                val shipCenterY = h * 0.85f
                val shipW = laneWidth * 0.58f
                val shipH = h * 0.075f

                // Thruster particle flame animation
                val flameRadius = shipW * (0.2f + Random.nextFloat() * 0.1f)
                drawCircle(
                    color = NeonOrange,
                    radius = flameRadius,
                    center = Offset(shipCenterX, shipCenterY + shipH * 0.65f)
                )
                drawCircle(
                    color = NeonYellow,
                    radius = flameRadius * 0.5f,
                    center = Offset(shipCenterX, shipCenterY + shipH * 0.65f)
                )

                // Shield Aura if active
                if (shieldTimeLeftSec > 0f) {
                    drawCircle(
                        color = NeonGreen.copy(alpha = 0.45f),
                        radius = shipW * 0.85f,
                        center = Offset(shipCenterX, shipCenterY)
                    )
                    drawCircle(
                        color = NeonGreen.copy(alpha = 0.2f),
                        radius = shipW * 1.05f,
                        center = Offset(shipCenterX, shipCenterY)
                    )
                }

                // Main Spaceship Body (Arrow Wings)
                val shipPath = Path().apply {
                    moveTo(shipCenterX, shipCenterY - shipH * 0.6f)
                    lineTo(shipCenterX + shipW / 2f, shipCenterY + shipH / 2f)
                    lineTo(shipCenterX, shipCenterY + shipH * 0.25f)
                    lineTo(shipCenterX - shipW / 2f, shipCenterY + shipH / 2f)
                    close()
                }
                drawPath(path = shipPath, color = NeonCyan)

                // Cockpit Glow
                drawCircle(
                    color = NeonPink,
                    radius = shipW * 0.18f,
                    center = Offset(shipCenterX, shipCenterY - shipH * 0.1f)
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
                            if (score > highScore && score > 0) {
                                Text(text = "★ NEW HIGH SCORE! ★", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = NeonYellow, modifier = Modifier.padding(top = 4.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            text = "SWIPE LEFT / RIGHT OR USE BUTTONS TO DODGE!",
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

        Spacer(modifier = Modifier.height(6.dp))

        // On-Screen Control Buttons (LEFT & RIGHT) for Maximum Playability
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { shiftLeft() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .padding(end = 6.dp)
            ) {
                Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("LEFT", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            Button(
                onClick = { shiftRight() },
                colors = ButtonDefaults.buttonColors(containerColor = ArcadeCardBg, contentColor = NeonCyan),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .padding(start = 6.dp)
            ) {
                Text("RIGHT", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(24.dp))
            }
        }
    }
}
