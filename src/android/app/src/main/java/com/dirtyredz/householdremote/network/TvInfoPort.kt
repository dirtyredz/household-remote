package com.dirtyredz.householdremote.network

import java.io.IOException
import java.net.Proxy
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Response

/* HTTP rules shared by every caller of the TV's unauthenticated information port. */

/** A builder with the short, single-attempt, no-redirect, no-proxy settings for that port. */
internal fun tvInfoHttpBuilder(): OkHttpClient.Builder = OkHttpClient.Builder()
    .callTimeout(3, TimeUnit.SECONDS)
    .followRedirects(false)
    .retryOnConnectionFailure(false)
    .proxy(Proxy.NO_PROXY)
    // Nothing is kept alive: a pooled connection could belong to a previously resolved network.
    .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))

/** This client with sockets made by [route]; without one every connect fails as "no Wi-Fi". */
internal fun OkHttpClient.over(route: WifiRoute?): OkHttpClient =
    newBuilder().socketFactory(route.socketsOrNoWifi()).build()

/**
 * Runs this call and [read]s its response. Cancelling the coroutine cancels the call, and a
 * coroutine already cancelled (say, during the route lookup) never sends it.
 */
internal suspend fun <T> Call.executeCancellably(read: (Response) -> T): T = coroutineScope {
    // execute() blocks the thread, so only cancelling the call ends it early.
    val canceller = launch(start = CoroutineStart.UNDISPATCHED) {
        try {
            awaitCancellation()
        } finally {
            this@executeCancellably.cancel()
        }
    }
    try {
        ensureActive()
        execute().use(read)
    } catch (error: IOException) {
        ensureActive() // a cancelled call fails here; report the cancellation instead
        throw error
    } finally {
        canceller.cancel()
    }
}

internal fun requirePrivateLan(ip: String) {
    require(PrivateLan.privateIp(ip)) {
        "Use a private LAN IPv4 address"
    }
}

internal fun OkHttpClient.shutdown() {
    dispatcher.executorService.shutdown()
    connectionPool.evictAll()
}
