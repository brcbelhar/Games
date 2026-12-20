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

sealed interface UpdateState {
    object Idle : UpdateState
    object Checking : UpdateState
    data class UpdateAvailable(val updateInfo: UpdateInfo) : UpdateState
    data class UpToDate(val message: String = "Your app is up to date!") : UpdateState
    data class ForceUpdateRequired(val updateInfo: UpdateInfo) : UpdateState
    data class Downloading(val updateInfo: UpdateInfo?, val progress: Float) : UpdateState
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
        _updateState.value = UpdateState.Downloading(updateInfo, 0f)
        viewModelScope.launch {
            val downloader = AppUpdateDownloader(context)
            downloader.downloadAndInstall(
                downloadUrl = updateInfo.downloadUrl,
                onProgress = { progress ->
                    _updateState.value = UpdateState.Downloading(updateInfo, progress)
                },
                onError = { error ->
                    _updateState.value = UpdateState.Error(error, updateInfo)
                }
            )
        }
    }

    fun startDownload(context: Context, downloadUrl: String) {
        val currentInfo = when (val s = _updateState.value) {
            is UpdateState.UpdateAvailable -> s.updateInfo
            is UpdateState.ForceUpdateRequired -> s.updateInfo
            is UpdateState.Downloading -> s.updateInfo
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

    fun dismissUpdateDialog() {
        if (_updateState.value !is UpdateState.ForceUpdateRequired) {
            _updateState.value = UpdateState.Idle
        }
    }
}
