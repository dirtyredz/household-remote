---
id: dk-ceb69a8e
type: task
created: 2026-10-28
status: dropped
since: 2026-12-28
area: ui
priority: P3
rank: t
parent:
fixes: []
blocked_by: []
relates: []
---
# Split RemotePresentation into power and connection presentation files

Structure review 2026-10-28 (componentization): RemotePresentation.kt maps both power and connection, while their composables are already split. Optional while the file stays small.

Dropped 2026-12-28: RemotePresentation.kt is 134 lines, so the split this item calls optional is not worth doing.
