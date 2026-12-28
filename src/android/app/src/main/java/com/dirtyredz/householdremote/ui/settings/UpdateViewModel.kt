package com.dirtyredz.householdremote.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dirtyredz.householdremote.selfupdate.UpdateArtifact
import com.dirtyredz.householdremote.selfupdate.UpdateOperations
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal data class UpdateState(
    val message: String = "Updates are checked only when requested",
    val availableVersion: String? = null,
    val busy: Boolean = false,
    val downloadPercent: Int? = null,
    val readyToInstall: Boolean = false
)

internal class UpdateViewModel(private val updater: UpdateOperations) : ViewModel() {
    private val mutableState = MutableStateFlow(UpdateState())
    val state = mutableState.asStateFlow()
    private var artifact: UpdateArtifact? = null
    private var file: File? = null

    fun check() = request("Update check failed") {
        val release = updater.check()
        currentCoroutineContext().ensureActive()
        artifact = release
        file = null
        "Version ${release.versionName} available"
    }

    fun download() {
        val release = artifact ?: return
        if (file != null) return
        request("Update rejected", downloading = true) {
            val verified = updater.download(release) { bytes ->
                val percent = (bytes * 100 / release.size).toInt()
                mutableState.value = state.value.copy(downloadPercent = percent)
            }
            currentCoroutineContext().ensureActive()
            file = verified
            "Version ${release.versionName} ready to install"
        }
    }

    fun install(requestPermission: () -> Unit = {}) {
        val verified = file ?: return
        request("Update rejected", onFailure = { file = null }) {
            if (updater.install(verified)) {
                "Continue in Android installer"
            } else {
                requestPermission()
                "Allow installation from this app"
            }
        }
    }

    private fun request(
        fallback: String,
        downloading: Boolean = false,
        onFailure: () -> Unit = {},
        operation: suspend () -> String
    ) {
        val previous = state.value
        if (previous.busy) return
        mutableState.value = previous.copy(
            busy = true,
            downloadPercent = if (downloading) 0 else null
        )
        viewModelScope.launch {
            var result = previous
            try {
                val message = operation()
                result = UpdateState(message, artifact?.versionName, readyToInstall = file != null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                onFailure()
                result = previous.copy(
                    message = error.message ?: fallback,
                    readyToInstall = file != null
                )
            } finally {
                mutableState.value = result
            }
        }
    }

    override fun onCleared() = updater.close()
}
