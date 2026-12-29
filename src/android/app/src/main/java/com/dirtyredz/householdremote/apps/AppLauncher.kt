package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.network.WifiRoute
import com.dirtyredz.householdremote.network.executeCancellably
import com.dirtyredz.householdremote.network.over
import com.dirtyredz.householdremote.network.shutdown
import com.dirtyredz.householdremote.network.tvInfoHttpBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Sends one state-changing request to launch an app on a TV. */
interface AppLauncher : AutoCloseable {
    suspend fun launch(ip: String, app: TvApp): Boolean
    override fun close() {}
}

/** REST launcher for the TV's unauthenticated application endpoint, over [wifi] only. */
class RestAppLauncher(private val wifi: () -> WifiRoute?) : AppLauncher {
    private val client = tvInfoHttpBuilder().build()

    /** A non-2xx reply or I/O failure returns false so the controller can use its fallback. */
    override suspend fun launch(ip: String, app: TvApp): Boolean = withContext(Dispatchers.IO) {
        val url = appUrl(ip, app)
        try {
            val request = Request.Builder()
                .url(url)
                .post(ByteArray(0).toRequestBody())
                .build()
            client.over(wifi()).newCall(request).executeCancellably { it.isSuccessful }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }

    override fun close() = client.shutdown()
}
