package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.network.WifiRoute
import com.dirtyredz.householdremote.network.executeCancellably
import com.dirtyredz.householdremote.network.over
import com.dirtyredz.householdremote.network.requirePrivateLan
import com.dirtyredz.householdremote.network.shutdown
import com.dirtyredz.householdremote.network.tvInfoHttpBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request

/** Reads installed-app status from a TV. */
interface AppInstallProbe : AutoCloseable {
    suspend fun installed(ip: String): Map<TvApp, AppInstall>
    override fun close() {}
}

/**
 * Read-only `GET http://<ip>:8001/api/v2/applications/<id>` per app over the TV's
 * unauthenticated information port. A failed request reads as [AppInstall.Unknown], so a
 * network blip never greys out a button; only a definite 404 does. Every request takes the
 * route [wifi] resolves for it, never the default network.
 */
class AppInstallClient(private val wifi: () -> WifiRoute?) : AppInstallProbe {
    private val client = tvInfoHttpBuilder().build()

    override suspend fun installed(ip: String): Map<TvApp, AppInstall> {
        requirePrivateLan(ip)
        return coroutineScope {
            TvApp.entries.map { app -> async { app to status(ip, app) } }.awaitAll().toMap()
        }
    }

    private suspend fun status(ip: String, app: TvApp): AppInstall = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(appUrl(ip, app))
                .build()
            client.over(wifi()).newCall(request)
                .executeCancellably { AppInstall.fromHttpStatus(it.code) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            AppInstall.Unknown
        }
    }

    override fun close() = client.shutdown()
}
