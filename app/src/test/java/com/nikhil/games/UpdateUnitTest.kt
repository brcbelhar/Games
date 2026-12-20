package com.nikhil.games

import com.google.gson.Gson
import com.nikhil.games.data.update.UpdateApiService
import com.nikhil.games.data.update.UpdateInfo
import com.nikhil.games.ui.viewmodel.MainViewModel
import com.nikhil.games.ui.viewmodel.UpdateState
import com.nikhil.games.utils.NetworkErrorFormatter
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateUnitTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testUpdateInfo_JsonParsing() {
        val jsonContent = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "releaseNotes": "Performance improvements and bug fixes.",
              "downloadUrl": "https://example.com/app-release.apk",
              "forceUpdate": true
            }
        """.trimIndent()

        val gson = Gson()
        val updateInfo = gson.fromJson(jsonContent, UpdateInfo::class.java)

        assertEquals(2, updateInfo.versionCode)
        assertEquals("1.1.0", updateInfo.versionName)
        assertEquals("Performance improvements and bug fixes.", updateInfo.releaseNotes)
        assertEquals("https://example.com/app-release.apk", updateInfo.downloadUrl)
        assertTrue(updateInfo.forceUpdate)
    }

    @Test
    fun testGitHubReleaseUrl_JsonParsing() {
        val versionName = "5.1"
        val expectedUrl = "https://github.com/brcbelhar/Games/releases/download/v$versionName/app-release.apk"
        val jsonContent = """
            {
              "versionCode": 8,
              "versionName": "$versionName",
              "releaseNotes": "GitHub Release v$versionName notes",
              "downloadUrl": "$expectedUrl",
              "forceUpdate": false
            }
        """.trimIndent()

        val gson = Gson()
        val updateInfo = gson.fromJson(jsonContent, UpdateInfo::class.java)

        assertEquals(8, updateInfo.versionCode)
        assertEquals("5.1", updateInfo.versionName)
        assertEquals(expectedUrl, updateInfo.downloadUrl)
        assertTrue(updateInfo.downloadUrl.contains("/releases/download/v5.1/"))
    }

    @Test
    fun testAppUpdateDownloader_BuildDownloadUrlsList() {
        val primaryReleaseUrl = "https://github.com/brcbelhar/Games/releases/download/v7.1/app-release.apk"
        val urls = com.nikhil.games.update.AppUpdateDownloader.buildDownloadUrlsList(primaryReleaseUrl)

        assertEquals(2, urls.size)
        assertEquals(primaryReleaseUrl, urls[0])
        assertEquals("https://raw.githubusercontent.com/brcbelhar/Games/main/update/app-release.apk", urls[1])
    }

    @Test
    fun testUpdateInfo_VersionComparison() {
        val currentVersionCode = 1

        val newerInfo = UpdateInfo(
            versionCode = 2,
            versionName = "1.1",
            releaseNotes = "New features",
            downloadUrl = "http://example.com/apk",
            forceUpdate = false
        )

        val sameInfo = UpdateInfo(
            versionCode = 1,
            versionName = "1.0",
            releaseNotes = "No change",
            downloadUrl = "http://example.com/apk",
            forceUpdate = false
        )

        assertTrue(newerInfo.versionCode > currentVersionCode)
        assertFalse(sameInfo.versionCode > currentVersionCode)
    }

    @Test
    fun testMainViewModel_OptionalUpdateState() = runTest {
        val fakeInfo = UpdateInfo(
            versionCode = 5,
            versionName = "2.0.0",
            releaseNotes = "Major update",
            downloadUrl = "https://example.com/v2.apk",
            forceUpdate = false
        )

        val fakeService = object : UpdateApiService {
            override suspend fun checkUpdate(url: String): UpdateInfo = fakeInfo
        }

        val viewModel = MainViewModel(apiService = fakeService)
        assertEquals(UpdateState.Idle, viewModel.updateState.value)

        viewModel.checkForUpdate(currentVersionCode = 1, isManualCheck = true)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.updateState.value
        assertTrue(state is UpdateState.UpdateAvailable)
        assertEquals(fakeInfo, (state as UpdateState.UpdateAvailable).updateInfo)
    }

    @Test
    fun testMainViewModel_ForceUpdateState() = runTest {
        val fakeInfo = UpdateInfo(
            versionCode = 3,
            versionName = "1.2.0",
            releaseNotes = "Critical security update",
            downloadUrl = "https://example.com/v3.apk",
            forceUpdate = true
        )

        val fakeService = object : UpdateApiService {
            override suspend fun checkUpdate(url: String): UpdateInfo = fakeInfo
        }

        val viewModel = MainViewModel(apiService = fakeService)
        viewModel.checkForUpdate(currentVersionCode = 1, isManualCheck = false)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.updateState.value
        assertTrue(state is UpdateState.ForceUpdateRequired)
        assertEquals(fakeInfo, (state as UpdateState.ForceUpdateRequired).updateInfo)
    }

    @Test
    fun testMainViewModel_UpToDateState() = runTest {
        val fakeInfo = UpdateInfo(
            versionCode = 1,
            versionName = "1.0.0",
            releaseNotes = "Current version",
            downloadUrl = "https://example.com/v1.apk",
            forceUpdate = false
        )

        val fakeService = object : UpdateApiService {
            override suspend fun checkUpdate(url: String): UpdateInfo = fakeInfo
        }

        val viewModel = MainViewModel(apiService = fakeService)
        viewModel.checkForUpdate(currentVersionCode = 1, isManualCheck = true)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.updateState.value
        assertTrue(state is UpdateState.UpToDate)
    }

    @Test
    fun testMainViewModel_UnknownHostErrorHandling() = runTest {
        val fakeService = object : UpdateApiService {
            override suspend fun checkUpdate(url: String): UpdateInfo {
                throw UnknownHostException("Unable to resolve host \"raw.githubusercontent.com\": No address associated with hostname")
            }
        }

        val viewModel = MainViewModel(apiService = fakeService)
        viewModel.checkForUpdate(currentVersionCode = 1, isManualCheck = true)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.updateState.value
        assertTrue(state is UpdateState.Error)
        assertEquals(
            "Unable to connect to server. Please check your internet connection.",
            (state as UpdateState.Error).message
        )
    }

    @Test
    fun testMainViewModel_DownloadingAndErrorStateWithUpdateInfo() {
        val fakeInfo = UpdateInfo(
            versionCode = 8,
            versionName = "4.2",
            releaseNotes = "Fix release updates",
            downloadUrl = "https://example.com/v8.apk",
            forceUpdate = false
        )

        val downloadingState = UpdateState.Downloading(fakeInfo, 0.5f)
        assertEquals(fakeInfo, downloadingState.updateInfo)
        assertEquals(0.5f, downloadingState.progress)

        val errorState = UpdateState.Error("Network error", fakeInfo)
        assertEquals(fakeInfo, errorState.updateInfo)
        assertEquals("Network error", errorState.message)
    }

    @Test
    fun testReadyToInstallState() {
        val fakeInfo = UpdateInfo(
            versionCode = 10,
            versionName = "2.5",
            releaseNotes = "New features",
            downloadUrl = "https://example.com/v10.apk",
            forceUpdate = false
        )
        val mockFile = java.io.File("mock/path/update.apk")
        val readyState = UpdateState.ReadyToInstall(fakeInfo, mockFile)

        assertEquals(fakeInfo, readyState.updateInfo)
        assertEquals(mockFile, readyState.apkFile)
    }

    @Test
    fun testDownloadingState_IndeterminateProgress() {
        val fakeInfo = UpdateInfo(
            versionCode = 10,
            versionName = "2.5",
            releaseNotes = "New features",
            downloadUrl = "https://example.com/v10.apk",
            forceUpdate = false
        )
        val downloadingState = UpdateState.Downloading(fakeInfo, -1f)
        assertEquals(fakeInfo, downloadingState.updateInfo)
        assertEquals(-1f, downloadingState.progress)
    }

    @Test
    fun testNetworkErrorFormatter() {
        val hostException = UnknownHostException("Unable to resolve host \"raw.githubusercontent.com\": No address associated with hostname")
        assertEquals(
            "Unable to connect to server. Please check your internet connection.",
            NetworkErrorFormatter.format(hostException)
        )

        val timeoutException = SocketTimeoutException("connect timed out")
        assertEquals(
            "Connection timed out. Please check your internet connection and try again.",
            NetworkErrorFormatter.format(timeoutException)
        )

        val connectException = ConnectException("Failed to connect to raw.githubusercontent.com")
        assertEquals(
            "Failed to connect to update server. Please try again later.",
            NetworkErrorFormatter.format(connectException)
        )
    }
}
