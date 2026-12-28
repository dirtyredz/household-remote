package com.dirtyredz.householdremote.network

import com.dirtyredz.householdremote.inventory.HouseholdImport
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient

/* HTTP rules shared by every caller of the TV's unauthenticated information port. */

/** A builder with the short, single-attempt, no-redirect settings for that port. */
internal fun tvInfoHttpBuilder(): OkHttpClient.Builder = OkHttpClient.Builder()
    .callTimeout(3, TimeUnit.SECONDS)
    .followRedirects(false)
    .retryOnConnectionFailure(false)

/** Refuses any address off the private LAN; [allowLoopback] admits 127.0.0.1 for tests. */
internal fun requirePrivateLan(ip: String, allowLoopback: Boolean) {
    require(HouseholdImport.privateIp(ip) || (allowLoopback && ip == "127.0.0.1")) {
        "Use a private LAN IPv4 address"
    }
}

internal fun OkHttpClient.shutdown() {
    dispatcher.executorService.shutdown()
    connectionPool.evictAll()
}
