## Chosen scope

The lead's decision after the trim (2026-12-28); it overrides the text below where they differ.

| Item | Decision | Why |
|---|---|---|
| S1 `SessionBinding` + `endSession()` (dk-63120852) | keep; new tests only for: first ready starts input and app check once, Offline/selection/background discard the held key, standby suppresses recovery, stale wake cannot reconnect | existing suites cover the rest |
| S2 `UpdateViewModel` (dk-c53a7399) | keep, with the small updater interface and control-scoped store; tests: busy exclusion, permission retry without second download, failure clears file and keeps artifact, cancellation, close once. No stateless-renderer test | the scoped store preserves behaviour |
| S3 move primitives, `AudioChannelRow`, `RemoteMinTarget` (dk-fb69758d, dk-efadc595) | keep; no new geometry tests | a straight move |
| S4 release script (dk-d5e6b97f) | small version only: tag/HEAD/clean check before any 1Password read, naming dirty files; check the 1Password read result before trimming it, with a plain "approval may have timed out" message; Android SDK fallback under LOCALAPPDATA; step log lines in `publish.mjs`; one stubbed test (wrong HEAD: no secret read; failing read: plain message) | causes are visible in the code; the broker covers normal signing |
| `publication-stage.mjs`, `draft.mjs` reporter, wider preflight matrix, native stderr classification | cut | no observed failure |
| The unexplained silent stop in dk-d5e6b97f | stays open on the item | cause unknown; no cure claimed |
| Stale signing lines in FEATURES and ARCHITECTURE | deferred to Docket | unrelated doc fix |
| S5 release note, STRUCTURE, one ANDROID-DISTRIBUTION line, integrated gate, tag | keep | ships the batch |

S4 Diagnosis: none (both defects are read directly in `scripts/release/sign-and-publish.ps1` around line 20 and in its check order against `publish.mjs:21-24`; the silent stop is excluded). S4 Validation: the validator runs the wrong-HEAD and failing-read cases with stub commands, baseline on 32f67d3; target: zero secret reads on wrong HEAD, plain message and nonzero exit on a failing read.

Baseline: (S4, 32f67d3, 2026-12-28) wrong HEAD made 2 secret reads before failing; a failing password read ended in "You cannot call a method on a null-valued expression". Harness: `.tmp/s4-validator/measure.ps1` in the `0215-s4-baseline` worktree.
Result (c44a983): PASS, zero secret reads on wrong HEAD and a plain message on a failed read; report in `.tmp/plan-0215/validator/s4-validator/`.

## Owner asks (verbatim)

| # | Owner's words (verbatim, with source) | Slice | Real-data acceptance check | Status |
|---|---|---|---|---|
| 1 | "starting at 3 AM i want you to start getting more work done, we have plenty of backlog to work through" (owner, 12-28, via the supervisor's dispatch brief) | S1–S5, v0.2.15 | Compare the actual Docket bodies, merged commits, independent verification evidence and checked-in release statement. Confirm each completed item has its promised extraction or tooling change in the release tree. | kept |

**Evidence hold:** S4 (`dk-d5e6b97f`) requires a diagnosis and UPHELD challenge before implementation. Neither report was supplied or found. S1–S3 can proceed independently.

## Goal

Prepare v0.2.15 as one release containing three independently mergeable, behaviour-preserving Android refactors and, subject to the evidence hold, the remaining release-tooling improvements. Preserve both flavors, existing interaction and recovery policies, and the unsigned CI/broker distribution path.

Base `main` at `32f67d3670962556da13c4c5aade4cdd03bc8126`. Plan destination `docs/plans/release-0.2.15.md`.

Diagnosis: none (S1–S3 are explicit structural backlog tasks with no reported behavioural defect).

Diagnosis: none (`dk-d5e6b97f` narrowed by Chosen scope to two defects read directly in the script).


## Placement

Android paths below use these roots.

- `M/` = `src/android/app/src/main/java/com/dirtyredz/householdremote/`
- `T/` = `src/android/app/src/test/java/com/dirtyredz/householdremote/`
- `A/` = `src/android/app/src/androidTest/java/com/dirtyredz/householdremote/`
- `R/` = `src/android/releases/`

### S1 — Session binding · dk-63120852

| File | Responsibility |
|---|---|
| `M/ui/SessionBinding.kt` — new | Own the synchronous connection-to-input policy, attempt cancellation callback, `PowerLink` adapter, power controller and shared session teardown. This coordinates existing controllers using current UI selection and foreground state. |
| `M/ui/RemoteViewModel.kt` | Extract those responsibilities. Retain lifecycle, household operations, keyboard policy, immutable state publication and command entry points. |
| `T/ui/SessionBindingTest.kt` — new | Exercise the binding through the existing ViewModel fixture with virtual time and recording transport. |

Keep the constructor and factory types compatible with `RemoteViewModelFactory.kt` and `RemoteViewModelFixture.kt`. No changes to `RemoteApp`, `RemoteSession`, `KeyDispatcher`, `PowerController`, `AppController` or their ownership of domain policy.

**Tradeoff.** Keyboard orchestration remains in the ViewModel. The proposed `KeyboardController` is an unresolved agent note. Extracting it now would expand the agreed item across the same cancellation and state-publication boundary.

### S2 — Update lifecycle · dk-c53a7399

| File | Responsibility |
|---|---|
| `M/selfupdate/ReleaseUpdater.kt` | Introduce a narrow `UpdateOperations` contract alongside its existing implementation, following `AppInstallProbe`'s pattern. Expose the existing check, download, install and close operations. |
| `M/ui/settings/UpdateViewModel.kt` — new | Own updater lifetime, immutable observable presentation state, selected artifact, verified file, busy guard, coroutine transitions and cleanup. |
| `M/ui/settings/UpdateControl.kt` | Retain the existing production entry point. Obtain the scoped ViewModel, collect its state with lifecycle awareness and render a stateless control with callbacks. |
| `T/ui/settings/UpdateViewModelTest.kt` — new | Exercise transitions and cleanup using controlled update operations. |
| `A/ui/settings/SettingsUiTest.kt` | Exercise the stateless control through the existing `updateContent` slot. |

Keep `SettingsScreen.kt`, `RemoteApp.kt` and the download, archive inspection, installer and manifest engines unchanged.

**Tradeoff.** Give the update control its own composition-scoped ViewModel store. An activity-wide ViewModel would retain work and messages after leaving Settings, changing current behaviour. The small scoped owner preserves the existing lifetime without introducing navigation infrastructure.

### S3 — Remote controls and layout · dk-fb69758d + dk-efadc595

All production paths in this table are relative to `M/ui/remote/`.

| File | Responsibility |
|---|---|
| `controls/RemoteButton.kt` — move | Button, icon button, haptics, existing `RemoteTarget` and new `RemoteMinTarget`. |
| `controls/FitText.kt` — move | Single-line adaptive control labels. |
| `controls/RemoteRocker.kt` — move | Rocker rendering and `RockerKey`. |
| `controls/DirectionPad.kt` — move | Pad sizing, directional controls and OK target. |
| `controls/HeartShape.kt` — move | Drawing dependency used exclusively by the pad. |
| `AudioChannelRow.kt` — new | Extract the volume, mute and channel bindings and their row layout from `RemoteScreen.kt`. |
| `RemoteScreen.kt` | Retain layout orchestration, `compactRemote`, glow placement and callbacks. |
| `AppButtons.kt`, `RemoteHeader.kt` | Import moved primitives and use the named minimum target. |
| `NavigationActions.kt`, `PowerControl.kt` | Update primitive imports only. |
| `T/ui/remote/RemotePresentationTest.kt` | Import moved pad sizing declarations. |
| `A/ui/remote/RemoteScreenTest.kt` | Add compact and regular rocker geometry and callback coverage. |
| `STRUCTURE.md` | Update the enforced Layout bullets alongside the package move. |

The result has eight direct Kotlin files in `ui/remote/` and five in `controls/`. Keep `ConnectionIndicator.kt` and `RemotePresentation.kt` in place.

**Tradeoff.** One controls subpackage creates a clear dependency direction and sufficient headroom. Further subdivisions would fragment this small surface. The open note proposing five or six groups has no recorded owner decision.

### S4 — Release tooling · dk-d5e6b97f · conditional

| File | Responsibility |
|---|---|
| `scripts/release/sign-and-publish.ps1` | Attended fallback arguments, SDK resolution, local checkout preflight, safe 1Password result handling and cleanup. |
| `R/publish.mjs` | Instrument existing publication stages through the standard script logger. |
| `R/publication-stage.mjs` — new | Small synchronous timing and failure-reporting helper using fixed stage names and elapsed milliseconds. |
| `R/draft.mjs` | Accept an optional stage reporter to distinguish draft mutation, download verification and final publication. |
| `R/publication.test.mjs` | Offline stage and attended-preflight regression coverage within the existing gate. |
| `R/contract.test.mjs` | Extend draft-order assertions to cover instrumented failure paths. |
| `docs/ANDROID-DISTRIBUTION.md` | Describe fallback preflight, SDK defaults and stage-log interpretation. |

Leave the verbatim `scripts/owner/owner-run.ps1` and `tools/script-run/script-run.mjs` templates unchanged. Preserve the synchronous `android-tools.mjs` contract used by both publication and disposable smoke.

### S5 — Integration and release statement

| File | Responsibility |
|---|---|
| `STRUCTURE.md` | Complete the session, updater and release-engine responsibility map. |
| `docs/ARCHITECTURE.md` | Record the extracted boundaries and correct the signing-path description. |
| `docs/FEATURES.md` | Correct the distribution row to reflect broker signing. |
| `docs/releases/v0.2.15.md` — new | Required version statement covering merged work, verification limits and rollback. |

S1–S4 have disjoint implementation and test files. S3 owns its mandatory Layout edit. Apply the remaining shared documentation changes during integration.

## Sequence

### S1 — essential — Extract session binding

1. Add characterization coverage through `startedModel` before moving policy. Use the existing injection seams and a recording transport local to the new test.
2. Construct one `SessionBinding` after the session, dispatcher and app controller are available. Supply current-state and foreground accessors, state-publication callbacks, keyboard dismissal and the existing power factory. Route session callbacks through forwarding methods so construction cannot accidentally invoke an incomplete binding.
3. Move the typed status handling intact. Capture previous readiness, publish the new connection through `updateState`, start the dispatcher and check apps only on a transition into ready, discard held input on Offline, then forward every status to power.
4. Preserve the address-recovery ordering introduced in v0.2.14. `household.saveAddress` and `refresh()` complete before app checks read the selected TV.
5. Move attempt cancellation with its existing ordering of dispatcher cancellation followed by keyboard dismissal. Preserve the distinction between cancelling queued work and discarding a held recovery key.
6. Move `PowerLink` into the binding. Wake disconnects only the session. Wake reconnect requires foreground and the selected MAC. Standby suppresses recovery before exactly one dispatcher standby attempt.
7. Extract `endSession()` for power reset, pending-key discard and session disconnect, in that order. Call it from `stop`, `disconnectForSelection` and `onCleared`. Preserve surrounding keyboard, Wi-Fi, operation, app-reset and resource-close ordering.
8. Share the reset-and-discard portion with explicit `connect(pair)`. Preserve its conditional `session.connect` replacement without introducing an intermediate Offline transition.

The item describes four full teardowns. Current main has three full sequences and one partial reconnect sequence. Selection teardown serves both `select` and successful `add`.

Keep `RemoteViewModel` smaller after extraction. No additional coroutine scope, session observer or retry mechanism.

### S2 — essential — Move manual updates into UpdateViewModel

1. Extract the minimal updater interface and implement it on `ReleaseUpdater` without changing its validation or I/O.
2. Introduce `UpdateViewModel` with `StateFlow` presentation state containing message, available version and busy status. Keep the artifact and verified file private. Use `viewModelScope` and guard actions synchronously against overlapping requests.
3. Preserve the existing transitions exactly.

| Event | Required result |
|---|---|
| Initial display | Existing manual-check message, no artifact, no request. |
| Successful check | Replace artifact, clear cached file, show available version. |
| Failed check | Show existing exception/fallback message and retain any prior artifact and verified file. |
| Install requested | Reuse the verified file when present, otherwise download and verify once. |
| Unknown-source permission required | Retain the verified file and show the existing retry message. |
| Installer opened | Show the existing Android installer message. |
| Download/install failure | Clear the cached file, retain the artifact and display the existing rejection message. |
| Cancellation | Propagate cancellation, with no failure message or subsequent installer launch. |

4. Create the production updater with application context inside the ViewModel creation path. Use a remembered `ViewModelStoreOwner` scoped to the mounted update control, clearing its store on disposal. Close the updater exactly once in `onCleared`.
5. Reduce `UpdateControl` to lifecycle collection and delegation to a stateless renderer. Preserve the two button labels, visibility and enabled conditions. Keep the existing `SettingsScreen.updateContent` injection seam.
6. Confirm ordinary recomposition and temporary backgrounding retain state while the control remains mounted. Leaving Settings, switching to TV messages or replacing the composition clears it as today.

No automatic check, background installer, saved APK path, new dependency or change to release trust rules.

### S3 — essential — Nest primitives and extract the audio row

1. Move the five primitive files together, update their Kotlin package declarations and all imports in the listed callers. Keep screen-level APIs and test tags unchanged.
2. Define `RemoteMinTarget` at 48 dp beside the existing 56 dp `RemoteTarget`. Replace the nine current production floor literals across `AppButtons`, `RemoteHeader`, `DirectionPad`, `RemoteRocker` and the extracted mute control.
3. Extract `AudioChannelRow` as an internal composable in its own file. Keep its parameters, weight, spacing, key identifiers, labels and compact orientation.
4. Preserve the 64 dp normal mute target, dedicated 56 dp power key, 150–300 dp D-pad bounds, circular OK touch area, heart drawing, compact threshold and measured glow anchor.
5. Update `STRUCTURE.md` with the move. Verify direct sibling counts and package imports.

The item mentions a literal in `ConnectionIndicator`. Current main already uses Material's `minimumInteractiveComponentSize()` there. Leave that behaviour intact. Keep independent literal size assertions in tests.

### S4 — optional — Complete the remaining release-tooling work after evidence review

1. Obtain and read the diagnosis and challenge reports. Only an UPHELD result advances the supported defect work. REFUTED returns to diagnosis and UNPROVEN requires the missing evidence. Preserve the report paths in this plan before dispatch.
2. Write the offline reproducing tests first. Separate the observable preflight and failure-reporting defects from the unexplained historical 65-second termination.
3. Preserve the current early `-DryRun` exit. For a real invocation, validate arguments and resolve the installed SDK in precedence order of explicit `-AndroidSdk`, `ANDROID_HOME`, then `%LOCALAPPDATA%\Android\Sdk`, matching `signing-smoke.ps1`.
4. Before either 1Password operation, resolve the exact local tag as a commit, compare it with HEAD and require a clean repository-root worktree, including untracked files. Reject missing tags and failed Git commands. Give distinct actionable failures without logging private paths or ignoring Docket changes.
5. Preserve the publisher's authoritative remote tag, workflow, local checkout and draft verification. The early check avoids wasted approvals and cannot replace those later checks.
6. Capture each native 1Password result and exit status before interpreting its output. Handle Windows PowerShell native stderr behaviour. Report which operation failed and identify an approval timeout when established. Reject empty password output and absent or empty document output. Never pass secret-bearing operations through the argument-logging wrapper. Retain cleanup on every exit.
7. Instrument the existing publisher with synchronous stage-start and elapsed completion/failure records. Cover source verification, statement preparation, CI download, draft download, provenance and byte checks, signing, manifest generation, forward-version verification, draft replacement, re-download, byte comparison and final publication.
8. Propagate failures through `runScript`, which already handles thrown and awaited errors and writes terminal status. Preserve child failure information without logging raw sensitive output. Keep draft publication last.

The existing publisher uses synchronous child execution. Avoid converting the release pipeline to asynchronous execution for logging. A hard process termination can prevent an end record. The last flushed stage identifies where execution stopped without claiming to cure the historical termination.

The broker already removes manual approvals and hand-maintained IDs from normal signing. **Do not spend this release on title lookup, combined approvals, automatic detached worktrees or a second signing path.** Retain the attended fallback as documented.

### S5 — essential — Integrate and prepare v0.2.15

1. Run `docket guide` before the first implementation item write. Confirm item bodies through `dk show --json`, claim each item in its implementation worktree and release claims when finished. Leave unresolved discussion notes and item bodies unchanged pending owner agreement.
2. Build and test S1–S3 independently from the stated base. S4 can proceed independently when cleared. Merge only passing slices, then run the integrated gate.
3. Complete the living documentation and required release statement using actual results. Record any held item explicitly and leave it open.
4. Run `dk check` before pushing. Preserve workflow-controlled versioning. The tag supplies `0.2.15` and the release workflow supplies the monotonically increasing code.
5. Hand the verified release commit to the existing release process. Signing and publication are outside implementation verification.

## Tests

| Location | Required coverage |
|---|---|
| `T/ui/SessionBindingTest.kt` | First ready transition starts input and app checks once. Duplicate connect and repeated foreground start do not restart them. Recovery accepts one fresh held key exactly once. Terminal Offline, selection, background and explicit reconnect discard it. |
| `T/ui/SessionBindingTest.kt` | Attempt cancellation closes typing and removes queued input. Standby sends once and prevents recovery. Wake cannot reconnect a stale selection. Explicit reconnect preserves the existing status sequence. |
| `T/ui/settings/UpdateViewModelTest.kt` | Initial state, busy exclusion, successful check, failed recheck retaining previous state, replacement artifact invalidating old file, permission retry without a second download, successful install, rejection, cancellation during check/download and exactly-once close through store clearing. |
| `A/ui/settings/SettingsUiTest.kt` | Render supplied update state with recording callbacks. Assert button labels, busy disabling, conditional install visibility and callback counts. Never construct a real updater. |
| `T/ui/remote/RemotePresentationTest.kt` | Preserve existing compact threshold and pad-size assertions with the new imports. |
| `A/ui/remote/RemoteScreenTest.kt` | Check horizontal down/label/up ordering, vertical up/label/down ordering, all five audio/channel callback mappings, and compact 48 dp versus regular 64 dp mute size. Keep existing no-scroll, fit, power, Wi-Fi and heart-target coverage. |
| `R/publication.test.mjs` — conditional | Reproduce dirty checkout, wrong HEAD, missing tag, empty/nonzero password result, document failure, SDK precedence and dry-run behaviour. Use an isolated Git checkout and inert command substitutes with no production credentials. Assert zero secret operations before successful preflight, sanitized failure output and cleanup. |
| `R/publication.test.mjs` — conditional | Stage start is flushed before work, elapsed time is recorded on success and failure, exceptions propagate, and sensitive sentinel strings are absent from logs. |
| `R/contract.test.mjs` — conditional | Preserve draft operation ordering and prove failed verification never reaches `--draft=false`, including when the reporter is supplied. |

Retain `AddressRecoveryIntegrationTest`, `RemoteViewModelWifiTest`, `DiscoverStagesTest`, `RemoteStateTest`, `TypingInputTest`, `PendingKeyTest`, `PowerControllerTest`, `AppControllerTest`, `RecoveryPolicyTest`, `ConnectionRecoveryTest`, `SessionTest`, `CoreTest` and `PowerControlTest`.

Use existing coroutine-test infrastructure. The existing `PairedPeer` intentionally rejects sends, so use a separate recording transport for binding tests without weakening its guard.

## Verification

Run builds and long suites on the remote build machines only. Use installed JDK 17/21, Android SDK 36, `ANDROID_HOME`, and the documented run directory under `<drive>\household-remote-ci\<run name>` (`G:` on ANU). Inspect `Get-CimInstance Win32_Process` command lines before Gradle. Avoid overlapping heavy builds on the same machine and global daemon stops.

Run the exact `docs/VERIFY.md` fast gate from the repository root on the integrated SHA.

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

The documented signing smoke uses disposable material only. Never access the permanent key, 1Password, broker signing or a real publication endpoint during verification.

For Compose coverage, run the following separately on Folkvangr with the dedicated emulator attached.

```powershell
.\src\android\gradlew.bat -p src/android --offline --no-daemon "-Dorg.gradle.daemon.registry.base=$daemonRegistry" connectedRemoteDebugAndroidTest connectedOwnerDebugAndroidTest
```

Without an emulator, compile `compileRemoteDebugAndroidTestKotlin` and `compileOwnerDebugAndroidTestKotlin` and report connected tests as unrun.

For S1 integration, use the documented Folkvangr fake-TV harness.

```powershell
node tools/emulator-e2e/run.mjs --apk <remote-debug-apk> --sdk <installed-sdk> --work <run-dir> --gpu host
```

Confirm connection recovery, background/foreground, Wi-Fi changes, sleep/wake and absence of key replay. Confirm Settings still presents manual updates, the compact remote fits without scrolling, and controls retain their labels, ordering and enabled states. No physical phone or TV acceptance.

`dk-e545bb93` records an ANU MCP toolchain-specific release lint failure. Prefer the CI-equivalent toolchain. If reproduced, compare the identical task against the pre-change SHA, preserve both reports and obtain a passing run on the working toolchain. Do not disable lint or alter `MainActivity` for this batch.

Archive results and run the documented cleanup from Valhalla for each remote run.

```powershell
powershell -NoProfile -File scripts/validation/remove-run.ps1 -HostName <host> -Name <run-name>
```

## Validation

S1–S3 and S5: none (behaviour-preserving refactors and release documentation with no comparative outcome claim).

S4 only, if cleared and included:

- **Claim:** The attended fallback rejects an incorrect checkout before requesting signing material and produces an actionable failure for an unsuccessful 1Password operation.
- **Metric:** Pass/fail, number of attempted secret operations before preflight rejection, and presence of the correct sanitized failure category.
- **Method:** Independent `validator` following `agents/validator.md`, on a remote Windows build machine. Before developer dispatch, prepare an isolated checkout using the actual repository history and `v0.2.14` tag (`a230907`). Exercise a clean HEAD ahead of that tag, a matching checkout with an untracked file, and a clean matching checkout with a controlled native-command failure. Isolate the command environment so neither real 1Password nor publication can run. Apply the same scenarios to both SHAs, using the candidate script under evaluation against equivalent checkout states. Inspect captured operation counts, console output and owner-run logs.
- **Runs:** One deterministic run per scenario per SHA.
- **Target:** Zero secret operations for either invalid checkout, nonzero exit with a specific checkout reason, and a plain operation-specific 1Password failure without a null-expression error or sensitive output. No signing or publication.
- **Baseline:** pending

Stage logging is tooling coverage. No claim is made that the historical silent termination has been eliminated.

## Docs

| Path | Update |
|---|---|
| `STRUCTURE.md` | Map `SessionBinding`, update state ownership, `ui/remote/controls/`, extracted audio row and the stage helper if included. |
| `docs/ARCHITECTURE.md` | Describe synchronous session binding, preserved teardown distinctions and the update control's scoped lifetime. Correct `remote/GridTyping` to `remote/grid/GridTyping` and identify the broker as the normal signing route. |
| `docs/FEATURES.md` | Correct the distribution row using the recorded broker publication in `dk-99aecb16`. Retain pending phone installation acceptance. |
| `docs/ANDROID-DISTRIBUTION.md` | If S4 lands, describe checkout requirements, SDK precedence, fallback failure reporting and stage logs. |
| `docs/releases/v0.2.15.md` | Follow v0.2.14's statement format. Describe internal maintenance, any verified tooling improvements, actual checks, unverified physical behaviour and rollback through uninstall, reinstall v0.2.14 and re-pair. |

Leave `docs/DECISIONS.md`, `docs/GOTCHAS.md` and `docs/VERIFY.md` unchanged. The planned refactors introduce no new product decision, operational limitation or gate command.

## Open questions / assumptions

- **Planning account:** Lorelei, read-only.
- The 3 AM instruction governs backlog-work timing. It introduces no scheduling requirement in the Android app.
- The three Android slices are the independently shippable core. Missing release-bug evidence must not block them.
- `dk-63120852`'s `KeyboardController` proposal and `dk-efadc595`'s broader nesting proposal remain unresolved discussion. Proceed with the authoritative item bodies and seek owner agreement before expanding either.
- The broker is the established normal signing path, supported by `docs/ANDROID-DISTRIBUTION.md` and completed `dk-99aecb16`. The attended-only descriptions in `CLAUDE.md`, `docs/ARCHITECTURE.md` and older decisions are stale on that point.
- Exclude `dk-2ddc3ffc`, unrelated topology cleanup, new features, real-device work and toolchain remediation.
- `dk show --json` returned `DOCKET_NOT_A_REPO` in this sandbox despite Git resolving the main worktree. The requested item bodies were read directly through the brief's permitted fallback.
- This is a read-only planning deliverable. No repository files or Docket items were changed. No builds, tests, signing, publication or device checks were performed.