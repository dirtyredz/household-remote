# Discovery: stay on Wi-Fi and say which stage failed (dk-46864487)

## Owner asks (verbatim)

| Ask (dk-46864487 acceptance) | In this plan |
|---|---|
| "on a real phone on home Wi-Fi, Discover lists both TVs within ~5 s" | Not provable by agents; stays open for the owner's one phone test. This plan makes that test conclusive. |
| "add a JVM/instrumented test for the multicast-lock lifecycle" | Already in `SsdpDiscoveryTest`; keep it green. |
| "record any permission prompt in GOTCHAS" | No prompt at target SDK 36; GOTCHAS wording corrected to "observed recovery, cause unproven". |

## Chosen scope

The phone's cause is unproven (independent challenge: UNPROVEN). These are confirmed code defects, fixed as defects; none is claimed to fix the phone.

Kept:
1. Real-socket tests first (real UDP/TCP, injected Android collaborators), failing on 0dab9c1: cheap proof of each item below.
2. No Wi-Fi: `AndroidSsdpSocket` fails with the Wi-Fi message, sends nothing, and closes the socket if setup throws (closes dk-bc90c085).
3. `TvInfoClient` probes through the phone Wi-Fi network's socket factory, resolved per call by the same rule as SSDP; covers Discover, Add and wake (dk-f9ffdca0).
4. One line in the existing `state.message`: counts of replies, private Samsung addresses, verified TVs and probe failures by kind (timeout, connect, bad response); socket/bind/send/receive errors name the step and exception class. Shown on partial success too. No IPs, names, MACs or tokens.
5. Wi-Fi lost during Discover or Add: report no Wi-Fi, do not merge or save (dk-accd4470).
6. Fix the GOTCHAS/ADR lines made wrong by this, and the "clear app data" advice (record the result line first).

Cut: captured Network object shared across UDP and TCP with client pools (network swap mid-scan never seen); separate interface status, job tracking and rejoin handling; expandable/copyable panel and extra fields (one screenshot line is enough); permission UI and target-37 work (dk-2ddc3ffc holds it); Android divergent-route fixture (route change is proven structurally only; say so).

Deferred: parallel or streaming probing and a 5 s budget (dk-28dd3241). The one real TV answered in 40 ms; a stalled peer can still push past 5 s.

## Fast gate

`docs/VERIFY.md`, exactly. No real TV, no phone, no emulator in the developer's run.

## Validation

metric = distinct messages across 5 injected failures (no Wi-Fi, silence, non-Samsung only, HTTP 503, timeout) plus healthy-pair time; method = validator runs the same real-socket fixtures on both SHAs, then one Discover tap on Wi-Fi in an emulator on Folkvangr to show lock, bind and socket factory run on real Android; target = 5/5 distinct, 2 TVs within 5.0 s, emulator tap ends in a stage line without an exception; baseline at 0dab9c1 = silence, 503 and timeout all read "Found 0 TV(s)" (re-measure the other two), healthy pair 4.24 s. This does not validate the phone outcome.

Reference evidence (ignored files): `C:/Users/dirty/projects/.worktrees/household-remote/diag-ssdp/.tmp/ssdp/` (`report.md`, `cases/WireDiagnostic.kt`).
