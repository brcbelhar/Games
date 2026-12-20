package com.nikhil.games.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import com.nikhil.games.utils.toUserFriendlyErrorMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class AppUpdateDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
                .build()
            chain.proceed(request)
        }
        .build()

    suspend fun downloadAndInstall(
        downloadUrl: String,
        onProgress: (Float) -> Unit,
        onError: (String) -> Unit
    ) {
        withContext(Dispatchers.IO) {
            val urlsToTry = buildDownloadUrlsList(downloadUrl)
            var lastErrorMessage = ""

            for ((index, currentUrl) in urlsToTry.withIndex()) {
                try {
                    val request = Request.Builder()
                        .url(currentUrl)
                        .build()

                    val response = client.newCall(request).execute()
                    if (!response.isSuccessful) {
                        lastErrorMessage = "Download failed with HTTP code ${response.code}"
                        if ((response.code == 404 || response.code == 403) && index < urlsToTry.size - 1) {
                            continue
                        }
                        withContext(Dispatchers.Main) {
                            onError(lastErrorMessage)
                        }
                        return@withContext
                    }

                    val body = response.body
                    if (body == null) {
                        lastErrorMessage = "Empty response body from download server"
                        if (index < urlsToTry.size - 1) {
                            continue
                        }
                        withContext(Dispatchers.Main) {
                            onError(lastErrorMessage)
                        }
                        return@withContext
                    }

                    val targetDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
                    if (!targetDir.exists()) {
                        targetDir.mkdirs()
                    }
                    val apkFile = File(targetDir, "update.apk")
                    if (apkFile.exists()) {
                        apkFile.delete()
                    }

                    val contentLength = body.contentLength()
                    var bytesReadTotal = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(apkFile).use { output ->
                            val buffer = ByteArray(8192)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                bytesReadTotal += bytesRead
                                if (contentLength > 0) {
                                    val progress = bytesReadTotal.toFloat() / contentLength.toFloat()
                                    withContext(Dispatchers.Main) {
                                        onProgress(progress)
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    withContext(Dispatchers.Main) {
                        onProgress(1.0f)
                        try {
                            installApk(context, apkFile)
                        } catch (e: Exception) {
                            onError(e.toUserFriendlyErrorMessage())
                        }
                    }
                    return@withContext
                } catch (e: Exception) {
                    lastErrorMessage = e.toUserFriendlyErrorMessage()
                    if (index < urlsToTry.size - 1) {
                        continue
                    }
                    withContext(Dispatchers.Main) {
                        onError(lastErrorMessage)
                    }
                    return@withContext
                }
            }
        }
    }

    companion object {
        fun buildDownloadUrlsList(primaryUrl: String): List<String> {
            val list = mutableListOf<String>()
            if (primaryUrl.isNotBlank()) {
                list.add(primaryUrl)
            }
            val rawFallback = "https://raw.githubusercontent.com/brcbelhar/Games/main/update/app-release.apk"
            if (primaryUrl.contains("/releases/download/") && !list.contains(rawFallback)) {
                list.add(rawFallback)
            } else if (!primaryUrl.contains("raw.githubusercontent.com") && !list.contains(rawFallback)) {
                list.add(rawFallback)
            }
            return list
        }

        fun validateApk(context: Context, apkFile: File): Boolean {
            if (!apkFile.exists() || apkFile.length() <= 0) {
                return false
            }
            return try {
                val pm = context.packageManager
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
                }
                info != null && (info.packageName == context.packageName)
            } catch (_: Exception) {
                false
            }
        }

        fun installApk(context: Context, apkFile: File) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                Toast.makeText(
                    context,
                    "Please allow 'Install unknown apps' permission and tap Update again.",
                    Toast.LENGTH_LONG
                ).show()
                throw IllegalStateException("Permission 'Install unknown apps' required. Settings opened.")
            }

            if (!validateApk(context, apkFile)) {
                throw IllegalStateException("Downloaded APK package is invalid or corrupted. Please try downloading again.")
            }

            val authority = "${context.packageName}.fileprovider"
            val uri: Uri = FileProvider.getUriForFile(context, authority, apkFile)

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        }
    }
}
