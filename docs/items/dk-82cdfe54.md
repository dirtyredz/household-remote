---
id: dk-82cdfe54
type: task
created: 2026-12-27
status: verify
since: 2026-12-27
area:
priority: P2
rank: zzzzzzy
parent:
fixes: []
blocked_by: []
relates: []
---
# Delete own validation run dirs after each run


Source: anu-mcp retention plan (anu-mcp/docs/plans/anu-retention.md, row 4 / owner ask 4, dk-69d39291): "household-remote should delete its own validation run dirs after each run." That lead reported household-remote validation runs taking ANU G: free space from 34 to 17 GiB (their claim; not re-measured here).

Measured 2026-12-27 on ANU: about 1.35 GiB of leftover run dirs under G:\household-remote-ci (e2e, e2e-119917c, e2e-15c0d52, fix, val-1222-0826, val-723-0850). They are made by ad hoc validation scripts and are never deleted. Nothing of household-remote's was found on Folkvangr.

Acceptance: after a validation run its own run dir is removed once results and a bounded log are copied out; nothing outside G:\household-remote-ci is touched; repos/work/cache/logs/tmp are never removed.
