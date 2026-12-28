package com.dirtyredz.householdremote.discovery

import com.dirtyredz.householdremote.inventory.Tv
import java.io.InterruptedIOException
import java.net.SocketException

/** Why a Samsung address was not confirmed as a TV. */
enum class ProbeFailure(val label: String) {
    Timeout("timeout"),
    Connect("connect failure"),
    BadResponse("bad response");

    companion object {
        fun of(error: Exception) = when (error) {
            is InterruptedIOException -> Timeout
            is SocketException -> Connect
            else -> BadResponse
        }
    }
}

/**
 * What one scan saw at each stage: every reply, the distinct private [samsung] addresses among them, and
 * how each probe of those ended. [summary] holds counts only, never addresses, names or MACs.
 */
data class DiscoveryReport(
    val tvs: List<Tv>,
    val replies: Int,
    val samsung: Int,
    val verified: Int,
    val failures: Map<ProbeFailure, Int>
) {
    val summary: String
        get() = "Found ${tvs.size} TV(s): $replies replies, $samsung Samsung, $verified verified" +
            ProbeFailure.entries.mapNotNull { kind ->
                failures[kind]?.let { ", $it ${kind.label}" }
            }.joinToString("")
}
