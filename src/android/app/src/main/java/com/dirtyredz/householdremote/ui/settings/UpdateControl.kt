package com.dirtyredz.householdremote.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dirtyredz.householdremote.selfupdate.ReleaseUpdater

@Composable
fun UpdateControl() {
    val context = LocalContext.current.applicationContext
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    val model = viewModel(viewModelStoreOwner = owner) { UpdateViewModel(ReleaseUpdater(context)) }
    val state by model.state.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (context.packageManager.canRequestPackageInstalls()) model.install()
    }
    UpdateControl(state, model::check, model::download) {
        model.install {
            permission.launch(
                Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                )
            )
        }
    }
}

@Composable
private fun UpdateControl(
    state: UpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit
) {
    val percent = state.downloadPercent
    Text(if (percent == null) state.message else "Downloading $percent%")
    Button(enabled = !state.busy, onClick = onCheck) { Text("Check for update") }
    state.availableVersion?.let { version ->
        when {
            percent != null -> LinearProgressIndicator(progress = { percent / 100f })

            state.readyToInstall -> Button(enabled = !state.busy, onClick = onInstall) {
                Text("Install")
            }

            else -> Button(enabled = !state.busy, onClick = onDownload) {
                Text("Download $version")
            }
        }
    }
}
