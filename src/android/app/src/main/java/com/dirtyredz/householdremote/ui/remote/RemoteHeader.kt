package com.dirtyredz.householdremote.ui.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dirtyredz.householdremote.R
import com.dirtyredz.householdremote.ui.remote.controls.RemoteButton
import com.dirtyredz.householdremote.ui.remote.controls.RemoteIconButton
import com.dirtyredz.householdremote.ui.remote.controls.RemoteMinTarget

/**
 * Selected-TV picker, compact connection status, and overflow entry on one line. The picker
 * receives the larger width share; the short status may ellipsize when both cannot fit.
 */
@Composable
fun RemoteHeader(
    tvName: String?,
    connection: ConnectionLabel?,
    onPickTv: () -> Unit,
    onWifiSettings: () -> Unit,
    onOverflow: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val name = tvName ?: stringResource(R.string.header_choose_tv)
        RemoteButton(
            description = stringResource(R.string.header_picker_description, name),
            onClick = onPickTv,
            color = Color.Transparent,
            border = null,
            minSize = RemoteMinTarget,
            tag = "tv_picker",
            modifier = Modifier.weight(2f)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(painterResource(R.drawable.ic_remote_picker), contentDescription = null)
            }
        }
        connection?.let {
            ConnectionIndicator(it, onWifiSettings, Modifier.weight(1f))
        }
        RemoteIconButton(
            icon = R.drawable.ic_remote_more,
            description = stringResource(R.string.header_more),
            onClick = onOverflow,
            color = Color.Transparent,
            border = null,
            tag = "overflow",
            modifier = Modifier.size(RemoteMinTarget)
        )
    }
}
