---
id: dk-accd4470
type: bug
created: 2026-12-22
status: todo
since: 2026-12-22
area:
priority: P2
rank: zzzzzzt
parent:
fixes: []
blocked_by: []
relates: [dk-4bbfb674]
---
# Wi-Fi loss during Discover or Add TV shows a wrong result

RemoteViewModel.lanAction checks Wi-Fi only at the start, so Discover can publish Found 0 TV(s) and Add a socket error.
