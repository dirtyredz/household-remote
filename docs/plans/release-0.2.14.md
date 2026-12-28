## Chosen scope

The lead's decision after the trim; it overrides the text below where they differ.

| Item | Decision | Why |
|---|---|---|
| Household holder extracted from `RemoteViewModel` | keep, small (load, selection, save) | RemoteViewModel must not grow; a write behind its cache would be overwritten |
| Change listener, save-before-publish reorder, guarded update API | cut, except the previous-IP guard: restored after sign-off P0 | job cancellation and `merge` cover the rest; import and discover do not cancel a connecting candidate, so the address save checks the selected MAC and the starting IP, else the session follows the saved address |
| `AddressRecovery` class | cut to one small function in `discovery/` | discovery and probe already verify and dedupe |
| `RemoteSession` trigger, provisional address, pinned connect, save only after authentication | keep | the feature |
| Failed candidate falls back to the dead saved address | changed: keep the candidate for the rest of the window and quiet probes; clear on success or stop | one transient failure must not strand the TV |
| Extra generation checks | only those a failing test needs | no observed failure |
| Tests | one virtual-time session test and one ViewModel end-to-end test (real `HouseholdImport::merge` in the fixture) | covers acceptance and trust rules |
| `RecoveryFixture` extraction, `HouseholdStateTest`, `AddressRecoveryTest`, race matrix | cut | covered by the two tests |
| Docs | FEATURES, DECISIONS, STRUCTURE, one line in ARCHITECTURE, release note | GOTCHAS and VERIFY edits not needed |

## Owner asks (verbatim)

| # | Owner's words (verbatim, with source) | Slice | Real-data acceptance check | Status |
|---|---|---|---|---|
| 1 | "starting at 3 AM i want you to start getting more work done, we have plenty of backlog to work through" — owner, dispatch brief | S1–S4, `dk-b147d361` for v0.2.14 | Verify the actual backlog item, implementation commit, independent validation report and release statement against the repository. This item contributes to the ongoing backlog request. | kept |

## Goal

A previously paired TV whose DHCP address changed reconnects automatically when its saved address fails. Rediscover it by MAC, authenticate the replacement endpoint with the existing certificate pin, and persist the corrected address for subsequent sessions.

Diagnosis: none (`dk-b147d361` is an open feature adding a missing automatic trigger).

### Scope

- Both Android flavors, foreground recovery on Wi-Fi.
- One bounded automatic SSDP scan per recovery window, using existing discovery and REST probes.
- Pinned reconnect, inventory persistence and immediate selected-TV state refresh.
- Offline JVM coverage and v0.2.14 release documentation.

### Out of scope

- Automatic pairing, certificate replacement, credential deletion, wake, key generation or input replay.
- Changes to manual Discover, Add by IP, import, wake readiness polling, heartbeat or quiet-probe cadence.
- DUID support, inventory schema changes, new dependencies, new UI, broader `dk-63120852` work.
- Real-TV contact, emulator runs, tagging, signing and publication.

### Acceptance

`docs/items/dk-b147d361.md` specifies “a TV whose DHCP address changed reconnects without manual rediscovery; covered by a JVM test with a fake discovery and probe.”

The test must demonstrate saved-address failure, automatic discovery, matching by MAC, authenticated connection at the replacement address, and reuse of that address after reloading inventory. Other TVs and saved identity metadata remain unchanged.

## Placement

Production paths below are relative to `src/android/app/src/main/java/com/dirtyredz/householdremote/`. Test paths use the corresponding `app/src/test/java/com/dirtyredz/householdremote/` root.

| File | Responsibility |
|---|---|
| `inventory/HouseholdState.kt` — new | Extract the authoritative in-memory household, selection lookup, save and change notification from `RemoteViewModel`. Provide a guarded selected-TV address update using the existing repository. |
| `remote/AddressRecovery.kt` — new | Resolve a replacement address from an injected discovery operation, verify the selected identity is still current, and delegate confirmed address changes to the inventory owner. Own no timers, sockets or coroutine scope. |
| `remote/RemoteSession.kt` | Integrate one discovery opportunity into existing recovery, carry a provisional endpoint through an attempt, and promote it only after authenticated channel establishment. Remain the sole retry owner. |
| `ui/RemoteViewModel.kt` | Replace its household cache and mutation helpers with the extracted inventory owner. Pass the recovery collaborator through `RemoteSessionFactory`. Keep existing input, power and presentation wiring unchanged. Net file size must decrease. |
| `ui/RemoteViewModelFactory.kt` | Construct one `SsdpDiscovery` using the existing shared `TvInfoClient` and Wi-Fi route. Wire the recovery collaborator into the session factory. |
| `inventory/HouseholdStateTest.kt` — new | Exercise persistence, identity preservation and stale-update rejection. |
| `remote/AddressRecoveryTest.kt` — new | Test discovery matching, failure handling and cancellation with injected discovery results. |
| `remote/AddressRecoverySessionTest.kt` — new | Exercise trigger eligibility, bounded retries, provisional connections and lifecycle races in virtual time. |
| `remote/RecoveryPolicyTest.kt` and `remote/RecoveryFixture.kt` — extraction | Move only the reusable scripted transport, credentials and socket recording helpers into the fixture. The existing test is approximately 770 lines and should shrink. |
| `ui/RemoteViewModelFixture.kt` | Adapt the session factory and allow seeded, reloadable inventory, saved credentials, recording transport and install probe. Preserve existing unpaired defaults. |
| `ui/AddressRecoveryIntegrationTest.kt` — new | Exercise the complete automatic path through the ViewModel, production discovery orchestration, fake SSDP socket, fake probe and recording transport. |

Living documentation and the release statement are listed under Docs.

**Reference comparison.** `../tv-tuneup/src/discovery/resolve.mjs` tries the configured address before discovering and probing candidates concurrently. Android already performs the initial WSS attempt and `SsdpDiscovery.discover()` already returns concurrently probed, MAC-deduplicated `DiscoveryReport.tvs`. Reuse both. Android requires an affirmative MAC match and the saved WSS pin. The reference's DUID preference, unknown-identity fallback and identifying diagnostic output do not belong here.

## Sequence

### S1 — essential — Extract inventory ownership

1. Run `docket guide` before the first item write, confirm the current item through `dk show --json`, and claim it in the implementation worktree.
2. Extract household loading, selection lookup and mutation from `RemoteViewModel` into `HouseholdState`. Keep one authoritative snapshot for selection, Discover, Add, import and automatic recovery.
3. Save the proposed household successfully before replacing its published snapshot. Notify the ViewModel synchronously so `RemoteState.tvs` and `selected` update together.
4. Add a guarded address update accepting the expected selected TV and replacement IP. Require matching selection ID, canonical MAC and previous IP. Validate the private address and preserve the current TV's ID, name and model by merging a copy with only its IP changed.
5. Migrate `start`, `select`, `discover`, `add` and `importManifest` to the extracted owner. Preserve their existing connection and cancellation behavior.

Run inventory and existing ViewModel discovery tests independently.

### S2 — essential — Resolve a replacement endpoint

1. Introduce `AddressRecovery` with an injected suspend discovery operation and access to the selected household snapshot.
2. Invoke the existing scan once. Select the verified TV matching the saved canonical MAC with a different, private IPv4 address. Ignore unrelated TVs. Never merge the entire scan.
3. Treat empty results, unchanged IP, failed probes and ordinary discovery errors as a miss. Propagate coroutine cancellation. Leave manual discovery messages untouched.
4. Recheck the expected selection and address after suspension. Reject stale results.
5. Keep discovery separate from persistence. A matching REST response supplies a candidate only.

Reuse the existing maximum of 16 candidates, four-second collection window, 4.8-second probe deadline, Wi-Fi routing and multicast-lock lifecycle. Add no second information request.

### S3 — essential — Integrate with foreground recovery

1. Add a defaulted recovery dependency to `RemoteSession` before its final `TvTransport` parameter. Preserve positional timing arguments and the trailing transport lambda used by existing tests. Extend `RemoteSessionFactory` and update both production and fixture implementations.
2. In `dropped`, distinguish a failed saved-credential connection attempt from a previously established socket dropping. Capture the pre-teardown connection state, since `send()` can clear `ready` before reporting a failure.
3. Preserve the first ordinary saved-IP retry after a live socket drop. Start discovery only after an eligible saved-IP attempt fails with `ConnectionFailure.Transport`, including its attempt timeout.
4. Keep existing terminal, explicit pairing, standby suppression, foreground and Wi-Fi guards ahead of discovery. A changed certificate, denial, missing pairing, unreadable credentials or protocol failure must never trigger a scan.
5. Spend at most one scan opportunity per visible recovery window. Reset that allowance when a fresh window starts or a session becomes usable. Perform discovery inside the existing cancellable retry job, respecting its scheduled backoff and the original 60-second window. Never call public `connect()` from recovery.
6. On a miss, continue the normal saved-address recovery sequence. On a match, use the replacement IP for the next scheduled attempt, preserving the original port, MAC, saved credentials and `pairing = false`. Keep the authoritative target unchanged while the connection is provisional.
7. Check coroutine activity, owner generation, attempt identity, current target, Wi-Fi availability and selection before opening the replacement socket. Existing teardown, expiry and replacement paths must cancel pending discovery. `exhausted()` invalidates attempts without incrementing `owner`, so an owner check alone is insufficient.
8. On the first authenticated `ms.channel.connect`, retain existing observed-pin and credential-refresh handling. Confirm the address through `HouseholdState`, refresh the session target and diagnostic redaction identity, then emit `Connected`. The current status callback immediately starts input and calls `apps.check(selected)`, so the selected address must already be current.
9. Handle a stale commit by abandoning the provisional attempt and respecting the latest selection or saved address. A persistence failure must leave the previous saved snapshot intact and end through the existing typed failure path without publishing a misleading successful migration. A candidate transport failure resumes bounded recovery at the saved address without another scan.
10. Preserve the existing quiet WSS probes after exhaustion, with their 30-second start spacing. Do not add recurring multicast scans.

**Tradeoff.** One scan per recovery window limits traffic when a TV is asleep. A TV absent during that scan and later available exclusively at a changed address may need a fresh recovery window. The normal quiet probes continue to recover TVs returning at their saved address.

### S4 — essential — Complete integration and release coverage

1. Exercise the full selected-TV path through the JVM fixture, including state publication, subsequent install checks, repeated foreground start and inventory reload.
2. Run the exact fast gate on ANU and obtain the independent comparison.
3. Update living documentation and `docs/releases/v0.2.14.md` with measured results and outstanding physical acceptance.
4. Record evidence through Docket commands, release the implementation claim when finished, and run `dk check` before pushing.

## Tests

| Location | Required cases |
|---|---|
| `inventory/HouseholdStateTest.kt` | Address-only update preserves selection, metadata, order and unrelated TVs. Reload sees the new IP. Changed selection, newer manual IP and failed save leave the prior authoritative snapshot intact. |
| `remote/AddressRecoveryTest.kt` | Matching MAC among unrelated candidates, unchanged IP, empty scan, wrong MAC, invalid address, discovery exception, cancellation and selection change during discovery. Verify one scan and no extra REST probe. |
| `remote/AddressRecoverySessionTest.kt` | Initial refusal and timeout trigger discovery. A live drop first retries the saved IP. Replacement attempt uses the saved pin, latest token and original port. No persistence before authenticated connect. Duplicate connect events save the address once. |
| `remote/AddressRecoverySessionTest.kt` | Missing credentials, pairing, denial, changed pin, protocol failure, standby and off-Wi-Fi produce zero eligible scans. A wrong-pin replacement leaves the original inventory and pairing intact and stops recovery. |
| `remote/AddressRecoverySessionTest.kt` | Miss and repeated transport failure consume one scan per window. No overlapping attempts, extended window or quiet-probe scan loop. Background, selection, explicit reconnect, Wi-Fi loss and window expiry invalidate delayed discovery and candidate callbacks. |
| `ui/AddressRecoveryIntegrationTest.kt` | Seed two TVs and saved credentials. Fail the selected TV's old endpoint. Return the unrelated TV first and the matching MAC at its new IP through fake SSDP and `TvProbe`. Observe `Connected` without any Discover or Reconnect action, one address save, correct install-check endpoint and direct connection after reload. |
| `ui/AddressRecoveryIntegrationTest.kt` | Manual Discover/import changes the selected address while automatic work is pending. Late automatic results cannot overwrite the newer address. No automatic pairing, control frames, credential removal or unsolicited management message. |

Keep existing `RecoveryPolicyTest`, `ConnectionRecoveryTest`, `PendingKeyTest`, `SessionTest`, `SsdpDiscoveryTest`, `DiscoverStagesTest` and `RemoteViewModelWifiTest` green. Preserve the existing five-second allowance for one explicitly requested, never-submitted ordinary key. Recovery itself generates no input.

## Verification

### Fast gate

Run on ANU only, from the repository root under `G:\household-remote-ci\<run name>`, using installed JDK 17/21, SDK 36 and `ANDROID_HOME`. Inspect `Get-CimInstance Win32_Process` command lines for other Android builds first. Keep one heavy build running at a time.

Use the exact `docs/VERIFY.md` gate.

```powershell
New-Item -ItemType Directory -Force .tmp/test-temp | Out-Null
$env:TEMP = (Resolve-Path .tmp/test-temp).Path
$env:TMP = $env:TEMP
$daemonRegistry = Join-Path (Resolve-Path .tmp).Path 'gradle-daemon'
.\src\android\gradlew.bat -p src/android --offline --no-daemon "-Dorg.gradle.daemon.registry.base=$daemonRegistry" ktlintCheck testRemoteDebugUnitTest testOwnerDebugUnitTest lintRemoteRelease lintOwnerRelease assembleRemoteDebug assembleOwnerDebug assembleRemoteRelease assembleOwnerRelease bundleRemoteRelease bundleOwnerRelease
node --test src/household/export.test.mjs src/household/privacy.test.mjs src/android/releases/contract.test.mjs src/android/releases/publication.test.mjs tools/script-run/script-run.test.mjs tools/emulator-e2e/guest.test.mjs scripts/validation/run-dir.test.mjs
node src/android/icons/generate-icons.mjs --check
powershell -NoProfile -File scripts/release/signing-smoke.ps1
dk check
```

`dk-e545bb93` records an ANU-specific release-lint failure on an earlier base. If encountered, compare the identical task and toolchain against the current pre-change SHA. Report any failure accurately and retain the lint evidence.

Confirm through the running JVM state integration that the header transitions from Connecting through Reconnecting to Connected, the TV management list contains the corrected address, and no pairing prompt appears. Physical device behavior remains unverified.

Preserve results and use the documented cleanup from Valhalla after the run.

`powershell -NoProfile -File scripts/validation/remove-run.ps1 -HostName anu -Name <run name>`

## Validation

- **Claim:** A paired TV reachable only at its changed DHCP address reconnects automatically and retains the corrected address across restart.
- **Metric:** Deterministic pass/fail for automatic authenticated connection and persisted address reuse, plus counts of automatic scans, pairing attempts, unsolicited control frames and inventory writes.
- **Method:** Independent `validator` following `~/.claude/agents/validator.md`, on ANU. Before developer dispatch, prepare a temporary JVM driver named `DhcpRecoveryValidationTest` against pre-change main `d8195bba3c646eb1ba90261bd0bc7b0a253a14d1`. Use the existing ViewModel injection seams, a two-TV inventory matching the household scale recorded in `dk-46864487`, injected credentials, fake Wi-Fi, fake SSDP socket and probe, and recording transport. Reject the original address, advertise an unrelated TV and the matching MAC at a replacement private address, and accept only the expected pinned replacement connection. Start the model once with no further user actions. Observe for one recovery window, reload persisted inventory into a fresh model, and record the first subsequent endpoint. Freeze the scenario and assertions for both SHAs, adapting only constructor wiring where required. Run with the fast-gate environment and `.\src\android\gradlew.bat -p src/android --offline --no-daemon "-Dorg.gradle.daemon.registry.base=$daemonRegistry" testRemoteDebugUnitTest --tests '*DhcpRecoveryValidationTest' --rerun-tasks`. No external network endpoints or household secrets.
- **Runs:** One deterministic run per SHA, with baseline before implementation and independent before/after comparison.
- **Target:** Before, the replacement endpoint is never reached automatically. After, `Connected` at the replacement address within the original recovery window, exactly one scan and one inventory update, direct reuse after reload, zero pairing attempts, zero unsolicited frames and unchanged unrelated inventory.
- **Baseline:** `d8195bb`: replacement address never reached (7 attempts at the old one, 0 scans).
- **Result:** PASS (independent validator, one deterministic run per SHA): `144e704` connected at the replacement address in 5.144 s, 1 scan, 1 inventory write, reused after reload, 0 pairing attempts.

This validates automatic recovery under controlled DHCP drift. No recorded real-household DHCP-change trace was available in the checkout. Real-phone DHCP recovery remains unverified and must be identified separately in release notes.

## Docs

| Path | Update |
|---|---|
| `STRUCTURE.md` | Map the extracted inventory state and address-recovery collaborator to their owning packages. |
| `docs/ARCHITECTURE.md` | Document the saved-address attempt, provisional MAC match, pinned authentication and inventory publication order. |
| `docs/DECISIONS.md` | Amend the foreground-recovery ADR with the one-scan budget and retained terminal trust rules. |
| `docs/FEATURES.md` | Describe automatic DHCP recovery and its offline verification status. Correct the stale “TV unavailable” header wording to “Unavailable”. |
| `docs/GOTCHAS.md` | Explain filtered multicast, the bounded scan opportunity, changed-certificate behavior and manual fallback. |
| `docs/VERIFY.md` | List the new offline recovery tests alongside existing connection coverage. |
| `docs/releases/v0.2.14.md` | Record the feature, actual verification evidence, unverified physical behavior and rollback to v0.2.13 following the previous statement format. |

## Open questions / assumptions

- **Account:** `lorelei`, read-only planning dispatch.
- The 3 AM instruction establishes backlog-work timing. This slice adds no scheduling functionality to the Android app.
- The proposed scan budget is one per visible recovery window. Quiet probes retain their existing behavior.
- A saved IP reassigned to another TV that presents a different certificate remains a terminal trust failure under the accepted ADR. Automatic recovery covers transport failures.
- Discovery already deduplicates by MAC. Retain its first verified result and require the existing pin before committing an address. No additional candidate-ranking mechanism is proposed.
- Version naming and codes remain workflow-controlled. No Gradle version bump is required.
- `dk show` and filtered `dk list` returned `DOCKET_NOT_A_REPO` in this sandbox despite Git resolving main. The requested item bodies were read directly. No item writes, implementation, builds, tests or TV contact occurred.