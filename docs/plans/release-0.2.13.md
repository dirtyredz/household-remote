# Release 0.2.13: small backlog fixes

Base `2a6bc19` (main), branch `work/batch-0213`.

## Owner asks (verbatim)

| Ask | Covered by | Check |
|---|---|---|
| "starting at 3 AM i want you to start getting more work done, we have plenty of backlog to work through" | The four tickets below; the rest of the backlog continues after this release. | Fast gate, the Validation section, review sign-off. Ongoing ask, not complete with this release. |

## Chosen scope

| Ticket | Change |
|---|---|
| dk-28dd3241 | Probe Discover candidates as they are found; cancel stragglers 4.8 s after the scan starts. |
| dk-15368004 | Quiet probe attempts start one probe interval apart, without overlapping. |
| dk-0c5fa07b | The no-Wi-Fi message lives in the network package. |
| dk-9d383ac1 | Correct stale signing docs and script defaults. |

dk-31be608d was dropped: already fixed by `1b0c7f4`. No item here is claimed confirmed on a real phone or TV.

## Acceptance

Fast gate in docs/VERIFY.md (release lint: see dk-e545bb93, fails only on the ANU toolchain, identically on the base), signing smoke, `dk check`.

## Validation

Independent validator, comparing base `2a6bc19` with the branch.

| Claim | Metric | Method | Target | Result |
|---|---|---|---|---|
| One unresponsive device no longer holds Discover past about 5 s | Wall time of `discover()` with the real 4 s window, one candidate hanging for the 3 s call timeout, one good TV | JVM test in `SsdpDiscoveryTest` | <= 5000 ms | PASS (validator, 3 runs each): median 7040 ms at `2a6bc19`, 4061 ms at `1692630` |
| Quiet reconnect attempts start about 30 s apart | Virtual time between quiet probe starts when nothing answers | JVM test in `RecoveryPolicyTest` | 30000 ms | PASS (validator, 3 runs each): 40000 ms at `2a6bc19`, 30000 ms at `1692630`, no overlap |
