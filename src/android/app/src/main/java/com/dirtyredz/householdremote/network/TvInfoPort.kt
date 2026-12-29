package com.dirtyredz.householdremote.network

import java.net.Proxy
import java.util.concurrent.TimeUnit
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient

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

internal fun requirePrivateLan(ip: String) {
    require(PrivateLan.privateIp(ip)) {
        "Use a private LAN IPv4 address"
    }
}

internal fun OkHttpClient.shutdown() {
    dispatcher.executorService.shutdown()
    connectionPool.evictAll()
}
