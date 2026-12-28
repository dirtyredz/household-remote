package com.dirtyredz.householdremote.discovery

import com.dirtyredz.householdremote.inventory.HouseholdImport
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.network.NoWifiException
import com.dirtyredz.householdremote.network.WifiRoute
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request

interface TvProbe : AutoCloseable {
    suspend fun probe(ip: String): Tv
    override fun close() {}
}

/** Reads a TV's information over the Wi-Fi network [wifi] resolves for each call, never the default network. */
class TvInfoClient(private val wifi: () -> WifiRoute?) : TvProbe {
    // Nothing is kept alive: a pooled connection could belong to a previously resolved network.
    private val client = OkHttpClient.Builder().callTimeout(3, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
        .followRedirects(false).retryOnConnectionFailure(false).build()

    override suspend fun probe(ip: String): Tv = probe(ip, 8001, false)

    suspend fun probe(ip: String, port: Int, testLoopback: Boolean): Tv =
        withContext(Dispatchers.IO) {
            require(HouseholdImport.privateIp(ip) || (testLoopback && ip == "127.0.0.1")) {
                "Use a private LAN IPv4 address"
            }
            val route = wifi() ?: throw NoWifiException()
            val call = client.newBuilder().socketFactory(route.sockets).build().newCall(
                Request.Builder().url("http://$ip:$port/api/v2/").build()
            )
            // execute() blocks the thread, so only cancelling the call ends it early.
            val canceller = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    call.cancel()
                }
            }
            try {
                call.execute().use { response ->
                    check(response.isSuccessful) { "TV information unavailable" }
                    val source = response.body.source()
                    source.request(65537)
                    require(source.buffer.size <= 65536) { "TV information too large" }
                    val bytes = source.readByteArray()
                    val device = Json.parseToJsonElement(
                        String(bytes)
                    ).jsonObject["device"]!!.jsonObject
                    fun field(name: String) = device[name]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val mac = field("wifiMac").ifBlank { field("mac") }.uppercase()
                    val tv =
                        Tv(
                            mac.replace(":", ""),
                            field("name").ifBlank {
                                "Samsung TV"
                            },
                            field("modelName"),
                            mac,
                            ip
                        )
                    if (testLoopback) tv else HouseholdImport.validate(tv)
                }
            } catch (error: IOException) {
                ensureActive() // a cancelled call fails here; report the cancellation instead
                throw error
            } finally {
                canceller.cancel()
            }
        }
    override fun close() {
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }
}
