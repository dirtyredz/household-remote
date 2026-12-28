package com.dirtyredz.householdremote.ui.remote

import androidx.annotation.StringRes
import com.dirtyredz.householdremote.R
import com.dirtyredz.householdremote.power.PowerIntent
import com.dirtyredz.householdremote.power.PowerPhase
import com.dirtyredz.householdremote.power.PowerState
import com.dirtyredz.householdremote.remote.ConnectionState

/** Pure mapping from typed state to what the controls show; composables only localize it. */
enum class PowerLabel { Power, TurnOff, TurnOn, TurningOn, Connecting, TurningOff }

@StringRes
internal fun PowerLabel.stringRes(): Int = when (this) {
    PowerLabel.Power -> R.string.power_label
    PowerLabel.TurnOff -> R.string.power_turn_off
    PowerLabel.TurnOn -> R.string.power_turn_on
    PowerLabel.TurningOn -> R.string.power_turning_on
    PowerLabel.Connecting -> R.string.power_connecting
    PowerLabel.TurningOff -> R.string.power_turning_off
}

enum class PowerStatus {
    SelectTv,
    OnConnected,
    OffOrUnreachable,
    StandbySent,
    InProgress,
    NotOnWifi
}

@StringRes
internal fun PowerStatus.stringRes(): Int = when (this) {
    PowerStatus.SelectTv -> R.string.power_status_select_tv
    PowerStatus.OnConnected -> R.string.power_status_on
    PowerStatus.OffOrUnreachable -> R.string.power_status_off
    PowerStatus.StandbySent -> R.string.power_status_standby_sent
    PowerStatus.InProgress -> R.string.power_status_in_progress
    PowerStatus.NotOnWifi -> R.string.power_status_no_wifi
}

data class PowerPresentation(val label: PowerLabel, val status: PowerStatus, val enabled: Boolean)

fun powerPresentation(
    hasSelection: Boolean,
    ready: Boolean,
    power: PowerState,
    onWifi: Boolean
): PowerPresentation {
    if (!hasSelection) {
        return PowerPresentation(
            PowerLabel.Power,
            PowerStatus.SelectTv,
            false
        )
    }
    val busyLabel = when (power.phase) {
        PowerPhase.Waking -> PowerLabel.TurningOn
        PowerPhase.Connecting -> PowerLabel.Connecting
        PowerPhase.SendingStandby -> PowerLabel.TurningOff
        PowerPhase.Idle -> null
    }
    if (busyLabel != null) {
        return PowerPresentation(busyLabel, PowerStatus.InProgress, false)
    }
    // Without Wi-Fi there is no session and no wake broadcast: say why instead of trying.
    if (!onWifi) {
        return PowerPresentation(
            PowerLabel.TurnOn,
            PowerStatus.NotOnWifi,
            enabled = false
        )
    }
    return when {
        power.standbySent -> PowerPresentation(
            PowerLabel.TurnOn,
            PowerStatus.StandbySent,
            enabled = true
        )

        power.intent(ready) == PowerIntent.Standby -> PowerPresentation(
            PowerLabel.TurnOff,
            PowerStatus.OnConnected,
            enabled = true
        )

        else -> PowerPresentation(
            PowerLabel.TurnOn,
            PowerStatus.OffOrUnreachable,
            enabled = true
        )
    }
}

enum class ConnectionLabel {
    Connected,
    Connecting,
    Reconnecting,
    ApproveOnTv,
    Unavailable,
    Offline,
    NotOnWifi
}

@StringRes
internal fun ConnectionLabel.stringRes(): Int = when (this) {
    ConnectionLabel.Connected -> R.string.connection_connected
    ConnectionLabel.Connecting -> R.string.connection_connecting
    ConnectionLabel.Reconnecting -> R.string.connection_reconnecting
    ConnectionLabel.ApproveOnTv -> R.string.connection_approve
    ConnectionLabel.Unavailable -> R.string.connection_unavailable_short
    ConnectionLabel.Offline -> R.string.connection_offline
    ConnectionLabel.NotOnWifi -> R.string.connection_no_wifi_short
}

/** No selection has no header status; otherwise no Wi-Fi outranks the session state. */
fun connectionLabel(
    hasSelection: Boolean,
    connection: ConnectionState,
    onWifi: Boolean
): ConnectionLabel? = when {
    !hasSelection -> null

    !onWifi -> ConnectionLabel.NotOnWifi

    else -> when (connection) {
        ConnectionState.Connected -> ConnectionLabel.Connected
        ConnectionState.Connecting -> ConnectionLabel.Connecting
        ConnectionState.Reconnecting -> ConnectionLabel.Reconnecting
        ConnectionState.AwaitingApproval -> ConnectionLabel.ApproveOnTv
        ConnectionState.Unavailable -> ConnectionLabel.Unavailable
        ConnectionState.Offline -> ConnectionLabel.Offline
    }
}
