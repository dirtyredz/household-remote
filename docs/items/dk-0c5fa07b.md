---
id: dk-0c5fa07b
type: task
created: 2026-12-27
status: done
since: 2026-12-28
area:
priority: P2
rank: zzzzzzzn
parent:
fixes: []
blocked_by: []
relates: []
---
# Move the shared no-Wi-Fi message into the network package

From the v0.2.12 push sign-off (P2). src/android/app/src/main/java/com/dirtyredz/householdremote/network/WifiRoute.kt: NoWifiException imports its message from the remote-session package, so editing the session status text also changes the Discover and Add error. Define the shared Wi-Fi message in network and have the remote session use it.

Done 2026-12-28 (work/batch-0213): NO_WIFI_MESSAGE is defined in network/WifiRoute.kt and the remote session uses it. Visible text unchanged.
