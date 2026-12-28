package com.dirtyredz.householdremote.ui.settings

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dirtyredz.householdremote.selfupdate.UpdateArtifact
import com.dirtyredz.householdremote.selfupdate.UpdateOperations
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val store = ViewModelStore()
    private val updater = FakeUpdater()
    private lateinit var model: UpdateViewModel

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val factory = viewModelFactory { initializer { UpdateViewModel(updater) } }
        model = ViewModelProvider.create(store, factory)[UpdateViewModel::class]
    }

    @After fun tearDown() {
        store.clear()
        Dispatchers.resetMain()
    }

    @Test fun downloadWaitsForExplicitInstall() {
        model.check()
        val gate = CompletableDeferred<Unit>()
        updater.downloadAction = { progress ->
            progress(50)
            assertEquals(25, model.state.value.downloadPercent)
            progress(150)
            gate.await()
        }
        model.download()
        assertEquals(75, model.state.value.downloadPercent)
        gate.complete(Unit)
        assertTrue(model.state.value.readyToInstall)
        assertTrue(updater.installs.isEmpty())
        model.install()
        assertEquals(listOf(File("1.apk")), updater.installs)
        assertEquals(1, updater.downloads)
    }

    @Test fun busyExcludesBothActionsDuringCheckAndDownload() {
        model.check()
        val gate = CompletableDeferred<Unit>()
        updater.checkAction = { gate.await() }
        model.check()
        assertTrue(model.state.value.busy)
        model.download()
        model.install()
        model.check()
        assertEquals(2, updater.checks)
        assertEquals(0, updater.downloads)
        gate.complete(Unit)

        val download = CompletableDeferred<Unit>()
        updater.downloadAction = { download.await() }
        model.download()
        assertTrue(model.state.value.busy)
        model.check()
        model.download()
        model.install()
        assertEquals(2, updater.checks)
        assertEquals(1, updater.downloads)
        download.complete(Unit)
        assertEquals(
            UpdateState("Version 2 ready to install", "2", readyToInstall = true),
            model.state.value
        )
    }

    @Test fun permissionRetryReusesVerifiedFileEvenAfterFailedCheck() {
        model.check()
        model.download()
        updater.installAction = { false }
        model.install()
        assertEquals(
            UpdateState("Allow installation from this app", "2", readyToInstall = true),
            model.state.value
        )
        updater.checkAction = { error("Offline") }
        model.check()
        assertEquals(UpdateState("Offline", "2", readyToInstall = true), model.state.value)
        updater.installAction = { true }
        model.install()
        assertEquals(1, updater.downloads)
        assertEquals(listOf(File("1.apk"), File("1.apk")), updater.installs)
        assertEquals(
            UpdateState("Continue in Android installer", "2", readyToInstall = true),
            model.state.value
        )
    }

    @Test fun rejectionClearsVerifiedFileAndKeepsArtifactForRetry() {
        model.check()
        model.download()
        updater.installAction = { false }
        model.install()
        updater.installAction = { throw IllegalStateException() }
        model.install()
        assertEquals(UpdateState("Update rejected", "2"), model.state.value)
        updater.installAction = { true }
        model.download()
        model.install()
        assertEquals(2, updater.downloads)
        assertEquals(File("2.apk"), updater.installs.last())
    }

    @Test fun clearingStoreCancelsCheckWithoutFailureAndClosesOnce() {
        val gate = CompletableDeferred<Unit>()
        updater.checkAction = { gate.await() }
        model.check()
        store.clear()
        store.clear()
        gate.complete(Unit)
        assertEquals(UpdateState(), model.state.value)
        assertEquals(1, updater.closes)
    }

    @Test fun cancelledDownloadCannotOpenInstallerEvenIfItReturnsAFile() {
        val gate = CompletableDeferred<Unit>()
        updater.downloadAction = { withContext(NonCancellable) { gate.await() } }
        model.check()
        val available = model.state.value
        model.download()
        store.clear()
        gate.complete(Unit)
        assertTrue(updater.installs.isEmpty())
        assertEquals(available, model.state.value)
    }

    @Test fun cancelledDownloadDoesNotReportLateIoFailure() {
        val gate = CompletableDeferred<Unit>()
        updater.downloadAction = {
            withContext(NonCancellable) {
                gate.await()
                throw IOException("Download interrupted")
            }
        }
        model.check()
        val available = model.state.value
        model.download()
        store.clear()
        gate.complete(Unit)
        assertEquals(available, model.state.value)
    }

    private class FakeUpdater : UpdateOperations {
        var checks = 0
        var downloads = 0
        var closes = 0
        val installs = mutableListOf<File>()
        var checkAction: suspend () -> Unit = {}
        var downloadAction: suspend ((Long) -> Unit) -> Unit = {}
        var installAction: () -> Boolean = { true }

        override suspend fun check(): UpdateArtifact {
            checks++
            checkAction()
            return UpdateArtifact("remote", "example", 2, "2", "", 200, "")
        }

        override suspend fun download(artifact: UpdateArtifact, onProgress: (Long) -> Unit): File {
            downloads++
            downloadAction(onProgress)
            return File("$downloads.apk")
        }

        override fun install(file: File): Boolean {
            installs.add(file)
            return installAction()
        }

        override fun close() {
            closes++
        }
    }
}
