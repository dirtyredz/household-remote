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
    val busy: Boolean = false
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

    fun install() {
        val release = artifact ?: return
        request("Update rejected", onFailure = { file = null }) {
            val verified = file ?: updater.download(release)
            currentCoroutineContext().ensureActive()
            file = verified
            if (updater.install(verified)) {
                "Continue in Android installer"
            } else {
                "Allow installation, then tap Install again"
            }
        }
    }

    private fun request(
        fallback: String,
        onFailure: () -> Unit = {},
        operation: suspend () -> String
    ) {
        val previous = state.value
        if (previous.busy) return
        mutableState.value = previous.copy(busy = true)
        viewModelScope.launch {
            var result = previous
            try {
                val message = operation()
                result = UpdateState(message, artifact?.versionName)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                currentCoroutineContext().ensureActive()
                onFailure()
                result = previous.copy(message = error.message ?: fallback)
            } finally {
                mutableState.value = result
            }
        }
    }

    override fun onCleared() = updater.close()
}
