---
id: dk-6bedd80c
type: task
created: 2026-10-28
status: done
since: 2026-12-28
area:
priority: P3
rank: n
parent:
fixes: []
blocked_by: []
relates: []
---
# Retire LegacyShortcuts migration; decide persistence/ single-file package

Structure review 2026-10-28:
- (componentization) apps/LegacyShortcuts.kt is a one-time v0.2.0 cleanup sitting in apps/. Delete it and its STRUCTURE clause once v0.2.0 installs are gone, or record the removal condition in GOTCHAS.
- (topology) persistence/ holds only AtomicWrite.kt. Keep it as a declared seam, or move the file to its caller.

Resolution 2026-12-28: LegacyShortcuts deleted. Only v0.2.0 and earlier read the "shortcuts" preferences and backup is off, so a leftover file is inert. persistence/ stays: inventory and security both use it.

## Notes

### 2026-12-28T13:34:50.419Z · resolved · agent

2026-12-28 check at a230907: still needed. LegacyShortcuts still called (RemoteViewModelFactory.kt:32).
