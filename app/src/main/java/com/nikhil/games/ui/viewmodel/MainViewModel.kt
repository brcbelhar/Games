package com.nikhil.games.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nikhil.games.data.update.UpdateApiService
import com.nikhil.games.data.update.UpdateInfo
import com.nikhil.games.update.AppUpdateDownloader
import com.nikhil.games.utils.toUserFriendlyErrorMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

import java.io.File

sealed interface UpdateState {
    object Idle : UpdateState
    object Checking : UpdateState
    data class UpdateAvailable(val updateInfo: UpdateInfo) : UpdateState
    data class UpToDate(val message: String = "Your app is up to date!") : UpdateState
    data class ForceUpdateRequired(val updateInfo: UpdateInfo) : UpdateState
    data class Downloading(val updateInfo: UpdateInfo?, val progress: Float) : UpdateState
    data class ReadyToInstall(val updateInfo: UpdateInfo, val apkFile: File) : UpdateState
    data class Error(val message: String, val updateInfo: UpdateInfo? = null) : UpdateState
}

class MainViewModel(
    private val apiService: UpdateApiService = UpdateApiService.create()
) : ViewModel() {

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private var hasCheckedOnStartup = false

    fun checkForUpdate(
        currentVersionCode: Int = 1,
        updateUrl: String = "https://raw.githubusercontent.com/brcbelhar/Games/main/update/version.json",
        isManualCheck: Boolean = false
    ) {
        if (!isManualCheck && hasCheckedOnStartup) return
        if (!isManualCheck) hasCheckedOnStartup = true

        _updateState.value = UpdateState.Checking

        viewModelScope.launch {
            try {
                val updateInfo = apiService.checkUpdate(updateUrl)
                if (updateInfo.versionCode > currentVersionCode) {
                    if (updateInfo.forceUpdate) {
                        _updateState.value = UpdateState.ForceUpdateRequired(updateInfo)
                    } else {
                        _updateState.value = UpdateState.UpdateAvailable(updateInfo)
                    }
                } else {
                    if (isManualCheck) {
                        _updateState.value = UpdateState.UpToDate("App is up to date (v$currentVersionCode)")
                    } else {
                        _updateState.value = UpdateState.Idle
                    }
                }
            } catch (e: Exception) {
                if (isManualCheck) {
                    _updateState.value = UpdateState.Error(e.toUserFriendlyErrorMessage())
                } else {
                    _updateState.value = UpdateState.Idle
                }
            }
        }
    }

    fun startDownload(context: Context, updateInfo: UpdateInfo) {
        val cachedApk = AppUpdateDownloader.getValidDownloadedApk(context)
        if (cachedApk != null) {
            _updateState.value = UpdateState.ReadyToInstall(updateInfo, cachedApk)
            installDownloadedApk(context, updateInfo, cachedApk)
            return
        }

        _updateState.value = UpdateState.Downloading(updateInfo, -1f)
        viewModelScope.launch {
            val downloader = AppUpdateDownloader(context)
            downloader.downloadAndInstall(
                downloadUrl = updateInfo.downloadUrl,
                onProgress = { progress ->
                    _updateState.value = UpdateState.Downloading(updateInfo, progress)
                },
                onSuccess = { apkFile ->
                    _updateState.value = UpdateState.ReadyToInstall(updateInfo, apkFile)
                },
                onError = { error ->
                    _updateState.value = UpdateState.Error(error, updateInfo)
                }
            )
        }
    }

    fun installDownloadedApk(context: Context, updateInfo: UpdateInfo, apkFile: File) {
        try {
            AppUpdateDownloader.installApk(context, apkFile)
        } catch (e: Exception) {
            _updateState.value = UpdateState.Error(e.toUserFriendlyErrorMessage(), updateInfo)
        }
    }

    fun startDownload(context: Context, downloadUrl: String) {
        val currentInfo = when (val s = _updateState.value) {
            is UpdateState.UpdateAvailable -> s.updateInfo
            is UpdateState.ForceUpdateRequired -> s.updateInfo
            is UpdateState.Downloading -> s.updateInfo
            is UpdateState.ReadyToInstall -> s.updateInfo
            is UpdateState.Error -> s.updateInfo
            else -> null
        }
        val infoToUse = currentInfo ?: UpdateInfo(
            versionCode = 0,
            versionName = "",
            releaseNotes = "",
            downloadUrl = downloadUrl,
            forceUpdate = false
        )
        startDownload(context, infoToUse)
    }

    fun checkResumeState(context: Context, currentVersionCode: Int) {
        val currentState = _updateState.value
        val info = when (currentState) {
            is UpdateState.UpdateAvailable -> currentState.updateInfo
            is UpdateState.ForceUpdateRequired -> currentState.updateInfo
            is UpdateState.Downloading -> currentState.updateInfo
            is UpdateState.ReadyToInstall -> currentState.updateInfo
            is UpdateState.Error -> currentState.updateInfo
            else -> null
        }

        if (info != null) {
            if (currentVersionCode >= info.versionCode) {
                AppUpdateDownloader.getUpdateApkFile(context).delete()
                _updateState.value = UpdateState.UpToDate("App successfully updated to v${info.versionName}")
            } else {
                val validApk = AppUpdateDownloader.getValidDownloadedApk(context)
                if (validApk != null) {
                    _updateState.value = UpdateState.ReadyToInstall(info, validApk)
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value !is UpdateState.ForceUpdateRequired) {
            _updateState.value = UpdateState.Idle
        }
    }
}
