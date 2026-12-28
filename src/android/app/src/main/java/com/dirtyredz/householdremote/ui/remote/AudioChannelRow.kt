package com.dirtyredz.householdremote.ui.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dirtyredz.householdremote.R
import com.dirtyredz.householdremote.ui.remote.controls.RemoteIconButton
import com.dirtyredz.householdremote.ui.remote.controls.RemoteMinTarget
import com.dirtyredz.householdremote.ui.remote.controls.RemoteRocker
import com.dirtyredz.householdremote.ui.remote.controls.RockerKey

@Composable
internal fun AudioChannelRow(enabled: Boolean, onKey: (String) -> Unit, horizontal: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RemoteRocker(
            label = stringResource(R.string.rocker_volume),
            up = RockerKey(
                R.drawable.ic_remote_plus,
                stringResource(R.string.key_volume_up),
                "KEY_VOLUP"
            ),
            down = RockerKey(
                R.drawable.ic_remote_minus,
                stringResource(R.string.key_volume_down),
                "KEY_VOLDOWN"
            ),
            enabled = enabled,
            onKey = onKey,
            horizontal = horizontal,
            modifier = Modifier.weight(1f)
        )
        RemoteIconButton(
            icon = R.drawable.ic_remote_mute,
            description = stringResource(R.string.key_mute),
            onClick = { onKey("KEY_MUTE") },
            enabled = enabled,
            shape = CircleShape,
            tag = "key_KEY_MUTE",
            modifier = Modifier.size(if (horizontal) RemoteMinTarget else 64.dp)
        )
        RemoteRocker(
            label = stringResource(R.string.rocker_channel),
            up = RockerKey(
                R.drawable.ic_remote_up,
                stringResource(R.string.key_channel_up),
                "KEY_CHUP"
            ),
            down = RockerKey(
                R.drawable.ic_remote_down,
                stringResource(R.string.key_channel_down),
                "KEY_CHDOWN"
            ),
            enabled = enabled,
            onKey = onKey,
            horizontal = horizontal,
            modifier = Modifier.weight(1f)
        )
    }
}
