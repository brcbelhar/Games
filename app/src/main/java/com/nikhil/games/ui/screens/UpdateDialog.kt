package com.nikhil.games.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nikhil.games.data.update.UpdateInfo
import com.nikhil.games.ui.theme.ArcadeCardBg
import com.nikhil.games.ui.theme.NeonCyan
import com.nikhil.games.ui.theme.NeonGreen
import com.nikhil.games.ui.theme.NeonPink

@Composable
fun UpdateDialog(
    updateInfo: UpdateInfo,
    downloadProgress: Float? = null,
    isReadyToInstall: Boolean = false,
    onUpdateClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    val canDismiss = downloadProgress == null || isReadyToInstall

    AlertDialog(
        onDismissRequest = { if (canDismiss) onDismissClick() },
        containerColor = ArcadeCardBg,
        title = {
            Text(
                text = if (isReadyToInstall) "Update Ready to Install! (v${updateInfo.versionName})" else "New Update Available! (v${updateInfo.versionName})",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NeonCyan
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "What's New:",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = updateInfo.releaseNotes,
                    fontSize = 13.sp,
                    color = Color.LightGray
                )

                if (isReadyToInstall) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "APK file downloaded. Tap 'Install Now' to proceed.",
                        fontSize = 13.sp,
                        color = NeonGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                } else if (downloadProgress != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    if (downloadProgress < 0f) {
                        Text(
                            text = "Downloading update...",
                            fontSize = 12.sp,
                            color = NeonGreen
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonGreen,
                            trackColor = Color.DarkGray
                        )
                    } else {
                        Text(
                            text = "Downloading... ${(downloadProgress * 100).toInt()}%",
                            fontSize = 12.sp,
                            color = NeonGreen
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonGreen,
                            trackColor = Color.DarkGray
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onUpdateClick,
                enabled = canDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isReadyToInstall) "Install Now" else "Update Now",
                    color = Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            if (canDismiss) {
                OutlinedButton(
                    onClick = onDismissClick,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Later", color = Color.Gray)
                }
            }
        }
    )
}

@Composable
fun UpdateErrorDialog(
    errorMessage: String,
    onRetryClick: () -> Unit,
    onDismissClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismissClick,
        containerColor = ArcadeCardBg,
        title = {
            Text(
                text = "Update Error",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = NeonPink
            )
        },
        text = {
            Text(
                text = errorMessage,
                fontSize = 13.sp,
                color = Color.LightGray
            )
        },
        confirmButton = {
            Button(
                onClick = onRetryClick,
                colors = ButtonDefaults.buttonColors(containerColor = NeonGreen),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Retry", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismissClick,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Close", color = Color.Gray)
            }
        }
    )
}
