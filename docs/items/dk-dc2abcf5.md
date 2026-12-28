---
id: dk-dc2abcf5
type: task
created: 2026-10-28
status: done
since: 2026-12-28
area: apps
priority: P2
rank: zzn
parent:
fixes: []
blocked_by: []
relates: []
---
# Share the TV information-port client and private-LAN guard

Structure review 2026-10-28 (abstraction): apps/AppInstallClient.kt:24-53 nearly duplicates discovery/TvInfoClient.kt:20-62: the same 3 s/no-redirect/no-retry OkHttp config, the privateIp-or-loopback guard with the same message, and the same close(). Extract a shared helper (client factory plus requirePrivateLan(ip, allowLoopback)).

Done 2026-12-28: network/TvInfoPort.kt holds the shared client builder, requirePrivateLan and shutdown, used by AppInstallClient, RestAppLauncher and TvInfoClient. Network routing is unchanged; app REST calls stay on the default network (dk-3a8d8381).

## Notes

### 2026-12-28T13:34:47.624Z · open · agent

2026-12-28 check at a230907: still needed. Partly: TvInfoClient still duplicates the private-LAN guard.
