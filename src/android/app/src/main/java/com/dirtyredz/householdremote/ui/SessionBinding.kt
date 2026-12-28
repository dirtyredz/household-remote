package com.dirtyredz.householdremote.ui

import com.dirtyredz.householdremote.apps.AppController
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.power.PowerLink
import com.dirtyredz.householdremote.power.PowerState
import com.dirtyredz.householdremote.remote.ConnectionState
import com.dirtyredz.householdremote.remote.ConnectionStatus
import com.dirtyredz.householdremote.remote.RemoteSession
import com.dirtyredz.householdremote.remote.input.KeyDispatcher
import kotlinx.coroutines.CoroutineScope

internal class SessionBinding(
    scope: CoroutineScope,
    private val session: RemoteSession,
    private val dispatcher: KeyDispatcher,
    private val apps: AppController,
    private val current: () -> RemoteState,
    private val foreground: () -> Boolean,
    private val publishConnection: (ConnectionStatus) -> Unit,
    publishPower: (PowerState) -> Unit,
    private val dismissKeyboard: () -> Unit,
    powerFactory: PowerControllerFactory
) {
    private val power = powerFactory(
        scope,
        object : PowerLink {
            override fun disconnect() = session.disconnect()

            override fun connect(tv: Tv): Boolean {
                if (!foreground() || current().selected?.mac != tv.mac) return false
                session.connect(tv)
                return true
            }

            override fun standby(): Boolean {
                session.suppressRecovery()
                return dispatcher.standby()
            }
        },
        publishPower
    )

    fun onConnection(status: ConnectionStatus) {
        val wasReady = current().ready
        publishConnection(status)
        if (status.ready && !wasReady) {
            dispatcher.start()
            current().selected?.let(apps::check)
        } else if (status.state == ConnectionState.Offline) {
            dispatcher.discardPending()
        }
        power.onConnection(status)
    }

    fun onAttemptCancelled() {
        dispatcher.cancel()
        dismissKeyboard()
    }

    fun togglePower(tv: Tv, ready: Boolean) {
        power.toggle(tv, ready)
    }

    fun resetPowerAndPendingKey() {
        power.reset()
        dispatcher.discardPending()
    }

    fun endSession() {
        resetPowerAndPendingKey()
        session.disconnect()
    }
}
