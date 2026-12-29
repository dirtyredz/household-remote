package com.dirtyredz.householdremote.apps

import com.dirtyredz.householdremote.network.requirePrivateLan

internal fun appUrl(ip: String, app: TvApp): String {
    requirePrivateLan(ip)
    return "http://$ip:8001/api/v2/applications/${app.appId}"
}
