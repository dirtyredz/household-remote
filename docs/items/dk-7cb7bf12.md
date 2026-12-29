---
id: dk-7cb7bf12
type: task
created: 2026-10-26
status: done
since: 2026-12-28
area:
priority: P2
rank: t
parent:
fixes: []
blocked_by: []
relates: []
---
# Split household import naming and JSON codec

Separate HouseholdImport validation and merge responsibilities from JSON parsing, and replace its publicly exposed Json instance with a narrowly named codec API.

## Notes

### 2026-12-28T13:34:39.323Z · open · agent

2026-12-28 check at a230907: still needed. inventory/Household.kt:18-19 still exposes Json.
