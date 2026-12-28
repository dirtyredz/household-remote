package com.dirtyredz.householdremote.discovery

import android.content.Context
import com.dirtyredz.householdremote.inventory.HouseholdImport
import com.dirtyredz.householdremote.inventory.Tv
import com.dirtyredz.householdremote.network.NoWifiException
import com.dirtyredz.householdremote.network.WifiRoute
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Finds Samsung TVs by SSDP, then confirms each with [info] (:8001/api/v2/). Mirrors the LAN-proven Node
 * reference in tv-tuneup (`ssdp.mjs`): query `ssdp:all`, keep replies that mention Samsung, resend once
 * because UDP is lossy. The multicast lock is held from before the first send until the socket is closed.
 * The [DiscoveryReport] counts what each stage saw, so an empty result says where it stopped.
 *
 * Each candidate (at most [MAX_CANDIDATES]) is probed as soon as it is collected, all side by side. Probes
 * still running [deadlineMs] after the scan started are cancelled and counted as timeouts.
 */
class SsdpDiscovery(
    private val info: TvProbe,
    private val lock: () -> MulticastLockHandle,
    private val openSocket: () -> SsdpSocket,
    private val windowMs: Long = 4_000,
    private val resendAfterMs: Long = 700,
    private val deadlineMs: Long = 4_800
) {
    constructor(context: Context, info: TvProbe, wifi: () -> WifiRoute?) :
        this(info, { AndroidMulticastLock(context) }, { AndroidSsdpSocket(wifi()) })

    suspend fun replacementIp(tv: Tv): String? = try {
        discover().tvs.firstOrNull {
            it.mac == tv.mac && it.ip != tv.ip && HouseholdImport.privateIp(it.ip)
        }?.ip
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    suspend fun discover(): DiscoveryReport = withContext(Dispatchers.IO) {
        val probes = linkedMapOf<String, Deferred<Result<Tv>>>()
        var replies = 0
        val start = System.nanoTime()
        fun elapsedMs() = (System.nanoTime() - start) / 1_000_000
        lock().withLock {
            openSocket().use { socket ->
                var sends = 0
                while (elapsedMs() < windowMs && probes.size < MAX_CANDIDATES) {
                    currentCoroutineContext().ensureActive()
                    if (sends == 0 || (sends == 1 && elapsedMs() >= resendAfterMs)) {
                        socket.send(QUERY)
                        sends++
                    }
                    val reply = socket.receive(RECEIVE_SLICE_MS) ?: continue
                    replies++
                    if (isSamsung(reply) &&
                        HouseholdImport.privateIp(reply.ip)
                    ) {
                        probes.getOrPut(reply.ip) { async { probe(reply.ip) } }
                    }
                }
            }
        }
        withTimeoutOrNull(deadlineMs - elapsedMs()) { probes.values.joinAll() }
        val verified = mutableListOf<Tv>()
        val failures = mutableMapOf<ProbeFailure, Int>()
        for (probe in probes.values) {
            if (!probe.isCompleted) {
                probe.cancel()
                failures.merge(ProbeFailure.Timeout, 1, Int::plus)
                continue
            }
            probe.await()
                .onSuccess { verified += it }
                .onFailure { failures.merge(ProbeFailure.of(it as Exception), 1, Int::plus) }
        }
        DiscoveryReport(
            verified.distinctBy { it.mac },
            replies,
            probes.size,
            verified.size,
            failures
        )
    }

    /** A failed probe is a result to count; losing Wi-Fi or being cancelled ends the whole scan. */
    private suspend fun probe(ip: String): Result<Tv> = try {
        Result.success(info.probe(ip))
    } catch (error: NoWifiException) {
        throw error
    } catch (error: Exception) {
        currentCoroutineContext().ensureActive()
        Result.failure(error)
    }

    private fun isSamsung(reply: SsdpReply) = reply.text.contains("samsung", ignoreCase = true)

    private companion object {
        const val MAX_CANDIDATES = 16
        const val RECEIVE_SLICE_MS = 300
        val QUERY = (
            "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
                "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n"
            ).toByteArray()
    }
}
