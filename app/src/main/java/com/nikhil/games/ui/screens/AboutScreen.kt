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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.nikhil.games.ui.theme.NeonPink
import com.nikhil.games.ui.theme.NeonYellow
import com.nikhil.games.ui.viewmodel.UpdateState

@Composable
fun AboutScreen(
    currentVersionName: String = "1.0",
    currentVersionCode: Int = 1,
    updateState: UpdateState = UpdateState.Idle,
    onCheckForUpdates: () -> Unit,
    onStartDownload: (String) -> Unit,
    onBackToHome: () -> Unit,
    soundManager: SoundManager? = null
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ArcadeDarkBg)
            .padding(20.dp)
            .verticalScroll(scrollState),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header with Back Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    soundManager?.playSound(SoundEffect.CLICK)
                    onBackToHome()
                },
                modifier = Modifier.background(Color(0xFF2A2A40), shape = RoundedCornerShape(12.dp))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = NeonCyan
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = "ABOUT APP",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan
            )
        }

        Spacer(modifier = Modifier.height(30.dp))

        // App Header Card
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(NeonCyan.copy(alpha = 0.2f), shape = RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.SportsEsports,
                contentDescription = "App Icon",
                tint = NeonCyan,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Retro Arcade Games",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "Version $currentVersionName (Build $currentVersionCode)",
            fontSize = 14.sp,
            color = Color.Gray
        )

        Spacer(modifier = Modifier.height(24.dp))

        // App Information Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "App Info",
                        tint = NeonPink,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "APP FEATURES",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = NeonPink
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Enjoy classic retro games including Snake, Tetrus, Breakout, Space Dodge, and Minesweeper in one arcade collection!",
                    fontSize = 13.sp,
                    color = Color.LightGray
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Auto-Update Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ArcadeCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "SOFTWARE UPDATES",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = NeonGreen
                )

                Spacer(modifier = Modifier.height(12.dp))

                when (updateState) {
                    is UpdateState.Checking -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = NeonGreen,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Checking for updates...", fontSize = 13.sp, color = Color.LightGray)
                        }
                    }
                    is UpdateState.UpToDate -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Up to date",
                                tint = NeonGreen,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(updateState.message, fontSize = 13.sp, color = NeonGreen)
                        }
                    }
                    is UpdateState.UpdateAvailable -> {
                        val info = updateState.updateInfo
                        Column {
                            Text("New Version Available: v${info.versionName}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(info.releaseNotes, fontSize = 12.sp, color = Color.LightGray)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onStartDownload(info.downloadUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Download & Install", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    is UpdateState.ForceUpdateRequired -> {
                        val info = updateState.updateInfo
                        Column {
                            Text("Mandatory Update Required: v${info.versionName}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonYellow)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(info.releaseNotes, fontSize = 12.sp, color = Color.LightGray)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onStartDownload(info.downloadUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Update Now", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    is UpdateState.ReadyToInstall -> {
                        val info = updateState.updateInfo
                        Column {
                            Text("Update Ready: v${info.versionName}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("APK downloaded. Tap below to install.", fontSize = 12.sp, color = Color.LightGray)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { onStartDownload(info.downloadUrl) },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Install Now", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    is UpdateState.Downloading -> {
                        Column {
                            if (updateState.progress < 0f) {
                                Text(
                                    text = "Downloading update...",
                                    fontSize = 13.sp,
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = NeonGreen,
                                    trackColor = Color.DarkGray
                                )
                            } else {
                                Text(
                                    text = "Downloading... ${(updateState.progress * 100).toInt()}%",
                                    fontSize = 13.sp,
                                    color = NeonGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { updateState.progress },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = NeonGreen,
                                    trackColor = Color.DarkGray
                                )
                            }
                        }
                    }
                    is UpdateState.Error -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = "Error",
                                tint = NeonPink,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(updateState.message, fontSize = 13.sp, color = NeonPink)
                        }
                    }
                    is UpdateState.Idle -> {
                        Text(
                            text = "Check if a new app version is available on GitHub.",
                            fontSize = 13.sp,
                            color = Color.LightGray
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        soundManager?.playSound(SoundEffect.CLICK)
                        onCheckForUpdates()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2A40), contentColor = NeonCyan),
                    shape = RoundedCornerShape(12.dp),
                    enabled = updateState !is UpdateState.Checking && updateState !is UpdateState.Downloading
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Check for Updates",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Check for Updates",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
