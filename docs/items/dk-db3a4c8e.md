---
id: dk-db3a4c8e
type: bug
created: 2026-12-28
status: todo
since: 2026-12-28
area: android
priority: P3
rank: zzw
parent:
fixes: []
blocked_by: []
relates: []
---
# Check on a real phone: app may stay on 'No Wi-Fi' after Wi-Fi returns (seen twice on 0.2.15 emulator runs)

Seen 2026-12-28 on the Folkvangr fake-TV emulator at 6fcecb5, not in two runs of v0.2.14 (a230907); cause unknown. Run e2e-run1 (harness log run-1798468055149): screen stayed 'No Wi-Fi' after Wi-Fi off/on although the emulator reported Wi-Fi enabled. Run 6fcecb5-1 of the comparison (run-1798469809196): 'Phone not on Wi-Fi' from the first Add TV while Wi-Fi was reported enabled. Logs: .tmp/plan-0215/emulator/validation-logs/hr-0215-s5/. Check: on a real phone turn Wi-Fi off and on with the app open, and after switching apps; it should leave 'No Wi-Fi' and reconnect.

What's left: unconfirmed on a real phone; turn Wi-Fi off and on there. 0.2.17 does not claim to fix it.

## Notes

### 2026-12-28T17:38:14.683Z · open · agent

2026-12-28: reproduced as emulator network loss; attribution of the original two incidents unproven. See docs/handoffs/2026-12-28-wifi-route.md.

### 2026-12-28T17:39:59.018Z · resolved · owner

2026-12-28: not confirmed on a real phone. The only sightings are emulator runs; a 'real phone' report relayed in a brief had no source (Skippy confirms it was unverified). 0.2.17 does not claim to fix this.

### 2026-12-28T17:40:05.681Z · open · agent

(agent; the resolved note above was recorded as owner by mistake) 2026-12-28: not confirmed on a real phone. Only emulator sightings; the relayed 'real phone' report had no source (Skippy). 0.2.17 does not claim to fix this.

### 2026-12-28T21:04:30.978Z · open · agent

2026-12-28 owner phone check on 0.2.17: Wi-Fi off/on with the app open left 'No Wi-Fi' and reconnected: Pass. The after-switching-apps variant was not part of the check.
