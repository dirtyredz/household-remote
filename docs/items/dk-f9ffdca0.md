---
id: dk-f9ffdca0
type: bug
created: 2026-12-22
status: todo
since: 2026-12-22
area:
priority: P2
rank: zzzzzzw
parent:
fixes: []
blocked_by: []
relates: [dk-4bbfb674]
---
# TvInfoClient REST probe is not bound to the Wi-Fi network

SSDP is pinned to Wi-Fi but discovery/TvInfoClient uses the default network, so discovery can report zero TVs while on Wi-Fi.
