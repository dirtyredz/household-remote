package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.network.requirePrivateLan

internal fun appUrl(ip: String, app: TvApp, port: Int, allowLoopback: Boolean): String {
    requirePrivateLan(ip, allowLoopback)
    return "http://$ip:$port/api/v2/applications/${app.appId}"
}
