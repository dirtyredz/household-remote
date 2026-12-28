package com.dirtyredz.householdremote.ui.settings

import androidx.compose.material3.Button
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
    UpdateControl(state, model::check, model::install)
}

@Composable
private fun UpdateControl(state: UpdateState, onCheck: () -> Unit, onInstall: () -> Unit) {
    Text(state.message)
    Button(enabled = !state.busy, onClick = onCheck) { Text("Check for update") }
    state.availableVersion?.let { version ->
        Button(enabled = !state.busy, onClick = onInstall) { Text("Download and install $version") }
    }
}
