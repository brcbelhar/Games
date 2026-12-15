package com.nikhil.games.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.nikhil.games.ui.theme.NeonYellow

@Composable
fun HomeScreen(
    userName: String,
    snakeHighScore: Int,
    tetrusHighScore: Int,
    breakoutHighScore: Int,
    dinoHighScore: Int,
    spaceDodgeHighScore: Int,
    minesweeperHighScore: Int,
    isSoundEnabled: Boolean = true,
    onToggleSound: () -> Unit = {},
    onChangeNameClicked: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onStartSnake: () -> Unit,
    onStartTetrus: () -> Unit,
    onStartBreakout: () -> Unit,
    onStartDino: () -> Unit,
    onStartSpaceDodge: () -> Unit,
    onStartMinesweeper: () -> Unit,
    soundManager: SoundManager? = null
) {
    val scrollState = rememberScrollState()

    fun launchGame(startAction: () -> Unit) {
        soundManager?.playSound(SoundEffect.CLICK)
        startAction()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(20.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Greeting Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
            shape = RoundedCornerShape(20.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hi, $userName!",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan
                    )
                    Text(
                        text = "Ready to set new high scores?",
                        fontSize = 13.sp,
                        color = Color.LightGray
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            onToggleSound()
                            soundManager?.playSound(SoundEffect.CLICK)
                        },
                        modifier = Modifier
                            .background(Color(0xFF2A2A40), shape = RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = if (isSoundEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                            contentDescription = "Sound Toggle",
                            tint = if (isSoundEnabled) NeonGreen else Color.Gray
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = onChangeNameClicked,
                        modifier = Modifier
                            .background(Color(0xFF2A2A40), shape = RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Name",
                            tint = NeonPink
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            soundManager?.playSound(SoundEffect.CLICK)
                            onOpenAbout()
                        },
                        modifier = Modifier
                            .background(Color(0xFF2A2A40), shape = RoundedCornerShape(12.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "About App",
                            tint = NeonCyan
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // High Scores Display
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Trophy",
                        tint = NeonYellow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "YOUR HIGH SCORES",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonYellow
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    HighScoreItem(title = "Snake", score = snakeHighScore, color = NeonGreen)
                    HighScoreItem(title = "Tetrus", score = tetrusHighScore, color = NeonCyan)
                    HighScoreItem(title = "Breakout", score = breakoutHighScore, color = NeonOrange)
                    HighScoreItem(title = "Dino", score = dinoHighScore, color = NeonYellow)
                    HighScoreItem(title = "Dodge", score = spaceDodgeHighScore, color = NeonPurple)
                    HighScoreItem(title = "Mines", score = minesweeperHighScore, color = NeonPink)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "SELECT A GAME",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.Gray,
            modifier = Modifier.align(Alignment.Start)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 1: Eat it, Snake!
        GameCard(
            title = "Eat it, Snake!",
            subtitle = "Eat the glowing apples and grow without hitting walls!",
            accentColor = NeonGreen,
            icon = Icons.Default.SportsEsports,
            onClick = { launchGame(onStartSnake) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 2: Tetrus
        GameCard(
            title = "Tetrus",
            subtitle = "Stack the falling tetromino blocks and clear rows!",
            accentColor = NeonCyan,
            icon = Icons.Default.GridOn,
            onClick = { launchGame(onStartTetrus) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 3: Break the break
        GameCard(
            title = "Break the break",
            subtitle = "Bounce the ball off your paddle and smash all the bricks!",
            accentColor = NeonOrange,
            icon = Icons.Default.Shield,
            onClick = { launchGame(onStartBreakout) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 4: Dino Run
        GameCard(
            title = "Dino Run",
            subtitle = "Jump over cacti and obstacles in this retro infinite runner!",
            accentColor = NeonYellow,
            icon = Icons.Default.DirectionsRun,
            onClick = { launchGame(onStartDino) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 5: Space Dodge
        GameCard(
            title = "Space Dodge",
            subtitle = "Shift between 3 lanes (Left, Center, Right) to dodge falling hazards!",
            accentColor = NeonPurple,
            icon = Icons.Default.RocketLaunch,
            onClick = { launchGame(onStartSpaceDodge) }
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Game 6: Minesweeper
        GameCard(
            title = "Minesweeper",
            subtitle = "Clear the 16x8 grid without detonating hidden landmines!",
            accentColor = NeonPink,
            icon = Icons.Default.Warning,
            onClick = { launchGame(onStartMinesweeper) }
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun HighScoreItem(
    title: String,
    score: Int,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = title, fontSize = 10.sp, color = Color.Gray)
        Text(
            text = "$score",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun GameCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(accentColor.copy(alpha = 0.2f), shape = RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = Color.LightGray
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PLAY NOW",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
