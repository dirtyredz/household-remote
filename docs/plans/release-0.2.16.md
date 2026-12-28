## Chosen scope

The lead's decision after the trim (2026-12-28); it overrides everything below, including the Tests, Verification, Validation and Docs sections.

| Item | Decision | Why |
|---|---|---|
| Byte-progress callback through `VerifyingDownloader` and `ReleaseUpdater`; percent of artifact size | keep | the progress bar |
| `UpdateViewModel` `download()` and `install()`; Download, then progress bar in its place, then Install, in `UpdateControl.kt` | keep | the ask |
| Permission: activity-result launcher in the composable; on grant call `install()`, on decline leave Install | keep | first-tap install |
| Saved-state restore across recreation, awaiting-permission phase, cached-file re-verification, `UpdateActions.kt`, stale/late guards, "Verifying" phase | cut | unseen problems; add restore only if the emulator run shows granting recreates the app |
| Tests: one ViewModel test (progress advances, download does not install, Install calls once, one download) plus `FakeUpdater` update | keep | the rest of the matrix is cut |
| Docs: second-tap sentence in ANDROID-DISTRIBUTION, FEATURES row, release note, close dk-4b82a836 | keep | STRUCTURE, ARCHITECTURE, VERIFY unchanged |

Validation (cheapest form): debug APKs, `remote` flavor, one Folkvangr emulator. A throwaway patch in an exported copy, identical on both SHAs, removes the debug rejection and points the updater at a loopback HTTP feed on `10.0.2.2` that serves a throttled APK (about 20 s) with a higher version code; never committed. Candidate run: two different percentages seen; decline the permission (no installer, Install stays); Install again and grant (installer opens with no further tap); cancel and tap Install (opens once); accept (new version code, exactly one APK GET). Baseline: the same feed on the pre-change SHA, showing no progress and a second tap after granting. The real-data check in the asks table is this debug-APK run.

Baseline: 59f3a85, 2026-12-28: 0 visible progress percentages, 1 extra tap needed after granting the permission, 1 APK GET. Driver and evidence in `.tmp/plan-0216/baseline/validator/`.

## Owner asks (verbatim)

| # | Owner's words (verbatim, with source) | Slice | Real-data acceptance check | Status |
|---|---|---|---|---|
| 1 | "when downloading an update the "install button" doesnt do anything and leads the user to thinking its broken, after hitting download replace with a downloading progress bar, then after downloaded switch to install button" (owner, 12-28, about Star Sling, applied here by the supervisor, `dk-4b82a836`) | S1–S3 | Download a real, disposable-signed release APK through the local feed on Folkvangr. Observe advancing progress, then Install. One Install tap must reach Android’s installer, including after granting permission. | kept |

## Goal

Deliver v0.2.16 with a manual **Download → determinate progress → Install** flow under Settings → App updates. Install must open Android’s installer exactly once following the user's request, including when Android requires an intervening unknown-sources permission grant.

Base `main` at `01df1b12c8655010e26c4af65c897333be3b03d4`. Ticket `dk-4b82a836`. Plan destination `docs/plans/release-0.2.16.md`.

Diagnosis: none (the requested interaction change follows directly from the combined button in `UpdateControl`, the lack of progress reporting in `VerifyingDownloader`, and the explicit second-tap branch in `UpdateViewModel`. The owner's original observation concerns another app. No unexplained Household Remote runtime failure is being diagnosed).

## Placement

Android paths use these roots.

- `M/` = `src/android/app/src/main/java/com/dirtyredz/householdremote/`
- `T/` = `src/android/app/src/test/java/com/dirtyredz/householdremote/`
- `A/` = `src/android/app/src/androidTest/java/com/dirtyredz/householdremote/`

| File | Responsibility |
|---|---|
| `M/selfupdate/VerifyingDownloader.kt` | Report cumulative bytes written. Extract its final size and digest check into a reusable local-file verification operation. |
| `M/selfupdate/ReleaseUpdater.kt` | Extend `UpdateOperations` and its production implementation with progress and cached-file verification. Share artifact and archive verification between download and installation. Remove responsibility for launching Android activities. |
| `M/selfupdate/UpdateInstaller.kt` | Own the Android permission query and construction of the package-specific permission and FileProvider installer intents. The Compose route launches them. |
| `M/ui/settings/UpdateViewModel.kt` | Own the update phases, selected artifact, progress, exclusive operations, permission continuation and verified installation handoff. Keep `UpdateState` here. |
| `M/ui/settings/UpdateControl.kt` | Retain the control-scoped ViewModel store. Own activity-result registration, pending permission restoration, lifecycle-aware collection and one-shot Android launches. |
| `M/ui/settings/UpdateActions.kt` — new | Extract the stateless renderer from `UpdateControl`. Render the message, Check action and mutually exclusive download, progress or install content. |
| `T/selfupdate/VerifyingDownloaderTest.kt` — new | Exercise the production streaming and integrity checks against loopback HTTP using existing MockWebServer dependencies. |
| `T/ui/settings/UpdateViewModelTest.kt` | Extend the existing controlled updater fixture and transition tests. |
| `A/ui/settings/SettingsUiTest.kt` | Exercise the extracted renderer through the existing `SettingsScreen.updateContent` slot. |
| Living docs and `docs/releases/v0.2.16.md` | Listed under Docs. |

Leave `ReleaseFeedClient`, `UpdateContract`, `PackageInspector`, `SettingsScreen`, `RemoteApp`, `MainActivity`, Android manifest, FileProvider paths, Gradle dependencies and release tooling unchanged.

**Sibling precedent.** Follow `gvm-led/src/mobile/android/app/src/main/java/com/dirtyredz/gvmled/` in `data/remote/ApkDownloader.kt`, `update/UpdateController.kt`, `feature/settings/SettingsUiState.kt` and `MainActivity.kt`. Reuse its cumulative byte reporting, manifest-sized progress, verification boundary, permission result handling and cached-file revalidation. Household Remote requires a separate explicit Install tap after download. Star Sling’s current `settings/update/UpdateFlow.kt` still asks for another tap after permission.

**Tradeoff.** Retain v0.2.15’s control-scoped lifetime. Add narrowly scoped restoration for the permission round trip because the remembered store is cleared on composition replacement. Avoid a process-wide update controller, persistent download manager or background service.

## Sequence

### S1 — essential — Report verified download progress

1. Add the downloader regression tests first. Introduce a cumulative `Long` progress callback on `VerifyingDownloader.download`, `UpdateOperations.download` and `ReleaseUpdater.download`. Update `FakeUpdater` and the existing ViewModel caller together.
2. Report bytes after each successful bounded write in the existing 32 KiB loop. Keep the manifest size as the authoritative total, including when HTTP omits `Content-Length`. Preserve cancellation checks, excess-byte rejection and deletion on failure.
3. Extract reusable final-file size and SHA-256 verification. Factor the existing release validation and package/version/signer checks so a cached file can pass through the same checks immediately before installation. Keep blocking file and package inspection off the main thread.
4. Preserve the debug rejection, HTTPS host allowlist including redirects, canonical metadata and APK URLs, schema and two-flavor selection, version limits, size ceiling, digest rules, installed-signer equality and private cache location.

The progress callback reports transfer only. Its final invocation cannot authorize installation.

### S2 — essential — Split Download and Install

1. Replace the current busy-plus-version presentation with explicit phases in `UpdateViewModel`. Derive enabled actions from the phase. Keep the artifact and verified file private.
2. Replace the combined `install()` operation with separate download and install requests. Preserve synchronous exclusion before launching work and cancellation propagation. Replace the existing unconditional final-state assignment where it would overwrite a newer transition.
3. Implement these transitions.

| Event | Required outcome |
|---|---|
| Initial display | Existing manual-check message. No network request. |
| Check succeeds | Replace artifact, invalidate previous readiness, offer **Download** with the available version visible. |
| Check fails | Show the error and retain any previously usable artifact and verified download. |
| Download tapped | Immediately replace Download with a zeroed determinate progress bar. Disable Check and reject duplicate actions. |
| Bytes written | Advance monotonically using bytes written divided by validated artifact size. Publish changed whole percentages to bound UI updates. |
| All bytes written | Keep the completed bar and show **Verifying…** until every verification succeeds. |
| Verification succeeds | Replace progress with **Install**. Do not launch an Android activity. |
| Download or verification fails | Clear readiness, retain the offer, show an actionable error and restore Download. |
| Install tapped | Accept only a ready artifact. Begin the permission and verified-file handoff described in S3. |
| Control disposed | Cancel work, invalidate pending callbacks and close the updater exactly once. |

4. Extract `UpdateActions` and use Material 3 `LinearProgressIndicator` with a clamped fraction and visible **Downloading …%** text. Keep progress semantics accessible. Preserve the existing Settings layout and manual Check action.
5. Guard progress against cancelled or superseded work. A late callback must never restore a completed, failed or disposed download.

### S3 — essential — Continue installation after permission

1. Separate `UpdateInstaller`’s Android operations into permission inspection and intent construction. Keep the package-specific `ACTION_MANAGE_UNKNOWN_APP_SOURCES` URI, APK MIME type, `${packageName}.updates` authority and temporary read grant.
2. Register activity-result launchers unconditionally in `UpdateControl` using the existing Activity Compose dependency. Launch from the activity-result mechanism without `FLAG_ACTIVITY_NEW_TASK`. Keep Android contexts and launchers out of the ViewModel.
3. On Install, query `canRequestPackageInstalls()`. If granted, proceed to cached-file verification. Otherwise enter an awaiting-permission phase before opening Android Settings exactly once.
4. Preserve only the pending artifact’s serialized metadata through `rememberSaveable` while permission is outstanding. Restore that pending phase when the control is recreated for the outstanding result. Resolve the file from the existing private cache location. Never restore a supplied filesystem path or assume a restored file is verified.
5. On the corresponding permission result, consume the pending request once and query actual permission again regardless of Android’s result code.
   - Granted proceeds automatically to cached-file verification and installer launch.
   - Denied or cancelled returns to Install with a short explanation and no automatic re-prompt. Retain the download.
   - An unrelated resume, duplicate result or obsolete request does nothing.
6. Revalidate the artifact, cached bytes, archive identity and installed signer before each installer handoff. A missing, changed or rejected file returns to Download with an error. No automatic second download.
7. Deliver the verified handoff once while the control is active and foregrounded. Consume it before launching. Handle unavailable activities and launch failures without leaving the UI busy. Installer cancellation permits another explicit Install attempt. Never describe opening the installer as successful installation.

Retain the current reset on deliberately leaving Settings or opening TV messages. No automatic update checks, automatic installation after download or installation triggered by a generic lifecycle resume.

**Tradeoff.** Hashing the APK again adds a bounded local read on Install. It protects the newly introduced interval between verification and installation, including the permission round trip, without introducing a second trusted cache format.

### S4 — essential — Integrate and document

1. Run the integrated gate and separate Compose instrumentation.
2. Obtain the independent before/after validation verdict using the method below.
3. Update living documentation and prepare the release statement with actual evidence.
4. Follow `docket guide` before the first item write, claim `dk-4b82a836` in the implementation worktree, record the outcome through `dk`, release the claim when finished and run `dk check` before pushing.

## Tests

Write the reproducing ViewModel and renderer tests before changing their respective behavior.

| Location | Coverage |
|---|---|
| `T/ui/settings/UpdateViewModelTest.kt` | Download starts at zero, intermediate callbacks advance progress, completion alone never invokes installation, and Install becomes available only after verified return. |
| Same | Check/download/install exclusion, duplicate taps, failed recheck preserving readiness, successful recheck invalidating readiness, rejection and explicit retry. |
| Same | Already-granted permission, grant on return with exactly one handoff and one download, denial without re-prompt, subsequent explicit retry, duplicate/stale results, restored pending permission, absent or changed cached file and launch failure. |
| Same | Preserve existing store-clear cancellation, late non-cancellable return, late I/O failure and exactly-once close coverage. Include late progress after cancellation. |
| `T/selfupdate/VerifyingDownloaderTest.kt` | Multi-chunk cumulative progress, chunked response without declared length, exact final size, truncated response, excessive bytes, wrong digest, HTTP failure, cancellation and partial-file cleanup. Recheck a cached file after alteration or deletion. |
| `A/ui/settings/SettingsUiTest.kt` | Through the existing injection slot, assert Download and Install are mutually exclusive, progress replaces both, determinate semantics match the supplied fraction, verification blocks Install, Check is disabled during work, and each enabled action receives one callback. |

Retain `CoreTest.updateRejectsWrongFlavorSignerDowngradeAndHost` and the release contract and publication suites. Compose instrumentation remains pure, with supplied state and recording callbacks. Exercise actual Android permission and installer behavior only in the separate emulator validation.

## Verification

Use installed JDK 17/21, Android SDK 36, build-tools 35.0.0 and `ANDROID_HOME`. Inspect `Get-CimInstance Win32_Process` before Gradle, avoid overlapping heavy builds and never stop shared daemons.

Run the exact `docs/VERIFY.md` fast gate from the integrated repository root.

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

Run separately on Folkvangr with the dedicated emulator attached and the same environment.

```powershell
.\src\android\gradlew.bat -p src/android --offline --no-daemon "-Dorg.gradle.daemon.registry.base=$daemonRegistry" connectedRemoteDebugAndroidTest connectedOwnerDebugAndroidTest
```

Without an available emulator, compile `compileRemoteDebugAndroidTestKotlin` and `compileOwnerDebugAndroidTestKotlin` and report connected tests as unrun. The installed-flow validation remains outstanding.

Confirm the Settings section remains usable at compact height, progress text is readable, and both flavors preserve their existing current-version display.

No real TV, public update feed, permanent signing key, broker, publication or physical phone is involved.

## Validation

- **Claim:** A manual download visibly advances to a separately requested installation, and one Install tap reaches Android’s installer even when permission must first be granted.
- **Metric:** Deterministic pass/fail per scenario, distinct intermediate progress percentages, APK GET count, application Install tap count and Android installer launch count.
- **Method:** Independent `validator` following `~/.claude/agents/validator.md`, using the Folkvangr emulator procedure below. The orchestrator obtains the baseline before developer dispatch. Use the identical external driver and assertions on both SHAs.
- **Runs:** One deterministic run per scenario per flavor per SHA.
- **Target:** Both flavors show advancing determinate progress with at least two distinct intermediate percentages, no installation before explicit Install, one APK GET, one Install tap and exactly one installer launch in each grant scenario. Denial, cancellation and invalid downloads produce zero unintended launches.
- **Baseline:** see Chosen scope

### Build the isolated local feed

1. Create a fresh `<drive>\household-remote-ci\<run name>` on Folkvangr. Keep the validator driver, exported source, generated certificates, APKs, AVD and logs beneath it. Export each measured SHA with `git archive` into a disposable build directory. Preserve the original worktree unchanged.
2. Generate a disposable APK signing key using the `src/android/releases/signing-smoke.mjs` recipe, PKCS12 alias `household` and a random process-local `HOUSEHOLD_SIGN_PASSWORD`. Use one key for the installed and offered packages of both flavors. Generate a separate wrong-signer key for the negative case.
3. Build release APKs using the documented isolated Gradle invocation with `assembleRemoteRelease assembleOwnerRelease`. Build each measured SHA as the installed version with `-PversionCode=15 -PversionName=0.2.15`. Build one common offered payload from the baseline SHA with `-PversionCode=16 -PversionName=0.2.16`. These are fixture versions only. Preserve outputs before rebuilding.
4. In the disposable installed-build export only, configure the updater’s OkHttp client to use no proxy and a closed DNS mapping of `api.github.com` and `github.com` to emulator-host address `10.0.2.2`, rejecting every other lookup. Route those HTTPS connections to the fixture’s loopback port 8443 through a port-only application interceptor after canonical URL construction. Keep the existing network interceptor and URL checks intact.
5. Generate a short-lived fixture CA and server certificate covering those two hostnames using installed OpenSSL. Trust that CA only in the disposable installed build through a release resource and manifest overlay. Retain normal certificate and hostname verification. Serve exclusively on `127.0.0.1:8443`, with no forwarding, redirects or upstream fallback. Record the identical fixture-only overlay diff for both SHAs. Never commit it, change production trust configuration or use a permissive trust manager.
6. Use `android-tools.mjs`’s `signApk`, `apkIdentity` and `apkSigner` to align, sign and verify the four release APKs. Require the real package IDs `com.dirtyredz.householdremote.remote` and `com.dirtyredz.householdremote.owner`, expected versions and matching disposable signers.
7. Generate `update.json` with `src/android/releases/publication.mjs`’s `buildManifest`, using each signed offered APK’s measured byte size, `contract.mjs` SHA-256, actual package identity, flavor and canonical URL. Provide exactly these local HTTPS responses.

| Host | GET path | Response |
|---|---|---|
| `api.github.com` | `/repos/dirtyredz/household-remote/releases/latest` | JSON with `tag_name` equal to `v0.2.16` and one `update.json` asset whose `browser_download_url` is the canonical GitHub URL below. |
| `github.com` | `/dirtyredz/household-remote/releases/download/v0.2.16/update.json` | Generated schema-1, two-flavor manifest. |
| `github.com` | `/dirtyredz/household-remote/releases/download/v0.2.16/household-remote.apk` | Signed remote APK. |
| `github.com` | `/dirtyredz/household-remote/releases/download/v0.2.16/household-owner.apk` | Signed owner APK. |

The manifest and asset URLs use `https://github.com` with the listed paths and no explicit port. Keep metadata below 65,536 bytes. Stream each actual APK in four roughly equal portions with five-second pauses between portions, comfortably within the updater’s timeouts. Log request paths, byte boundaries and timestamps. Reject unexpected routes.

### Measure the installed flow

1. Reuse the AVD creation and ownership guards in `tools/emulator-e2e/run.mjs` and `guest.mjs` from the validator’s external driver. Use API 36 x86_64, `-gpu host`, a fresh wiped AVD and verified `emulator-5580` ownership. Do not run the existing connection scenario, which installs the debug package and adds a TV.
2. Install the measured lower-version release APK on the disposable emulator. Start `com.dirtyredz.householdremote.ui.MainActivity` under the flavor’s actual package. Leave the TV inventory empty.
3. Use UIAutomator dumps, screenshots, fixture request logs and Android activity-transition logs. Navigate **More options → Settings → App updates → Check for update**. Tap the offered download action once, accepting the old combined label for baseline observation.
4. Capture the screen at each transfer pause and after completion. Record visible progress, action availability and any premature permission or installer activity. Record the baseline’s actual behavior without compensating taps.
5. Exercise these scenarios independently with reset fixture state.

| Scenario | Required candidate observation |
|---|---|
| Permission already granted through Android Settings | Download finishes without opening another activity. One Install tap opens Android’s package confirmation once. Cancel there and confirm no automatic reopening. |
| Permission initially denied | One Install tap opens the app-specific unknown-sources page. Enable permission and return. Android’s package confirmation opens once without another app tap or APK GET. |
| Permission declined | Return without enabling permission. No installer or repeated prompt. Install remains available. A later explicit attempt may proceed using the existing file. |
| Permission round trip with recreation | Recreate the app activity while the permission page is open, grant permission and return. The pending requested update receives one verified handoff. |
| Invalid payload | Serve an altered APK against its original digest, then a correctly described APK signed by the wrong disposable key. Neither becomes installable. |
| Successful confirmation | In a separate granted case, accept Android’s confirmation. Verify the installed package’s version code becomes 16 through Package Manager. |

Count installer launches from actual Android activity transitions, independent of application messages. A missing local request log, uncontrolled network route or unverified emulator identity makes the run inconclusive.

Archive evidence and the fixture recipe, excluding private keys. Stop the fixture and owned emulator. Preserve failure evidence before performing the documented cleanup from Valhalla.

```powershell
powershell -NoProfile -File scripts/validation/remove-run.ps1 -HostName folkvangr -Name <run name>
```

## Docs

| Path | Update |
|---|---|
| `STRUCTURE.md` | Name the update renderer, control-scoped orchestration and Android installation boundary in the existing Layout bullets. |
| `docs/ARCHITECTURE.md` | Describe manual download, verified readiness, explicit installation and permission continuation. |
| `docs/FEATURES.md` | Update the Distribution row with determinate download progress and separate Install action. Retain physical acceptance limits. |
| `docs/ANDROID-DISTRIBUTION.md` | Replace the second-tap instruction with automatic continuation after grant and explicit retry after denial. |
| `docs/VERIFY.md` | Document the isolated Folkvangr update-validation recipe separately from the fast gate and fake-TV harness. |
| `docs/releases/v0.2.16.md` — new | Record the visible update changes, actual verification results, outstanding phone acceptance and rollback to the latest previously published release. Include relevant unreleased v0.2.15 maintenance if it ships in this tag. |

Leave `docs/DECISIONS.md` and `docs/GOTCHAS.md` unchanged unless validation establishes a new platform limitation. `docs/OWNER-CHECK.md` is version-specific historical guidance for v0.2.12.

## Open questions / assumptions

- Planning account **Lorelei**, read-only. No owner ask is narrowed.
- The first-tap requirement ends at Android’s installation confirmation. Android retains the final attended installation decision.
- The explicit brief’s Folkvangr emulator requirement governs this validation. The generic validator instructions otherwise restrict installed measurements to Valhalla. The orchestrator should include the disposable-emulator authorization in the validation dispatch.
- The validation transport overlay exists only in disposable exported sources. The unmodified production build still passes the ordinary gate. This measures the real updater UI, downloader, package inspection, signer checks and Android handoff without claiming validation of GitHub’s public infrastructure.
- Current `main` contains the v0.2.15 refactor, while the latest local release tag is v0.2.14. Do not assume v0.2.15 was published when writing rollback instructions.
- `dk show --json` and filtered `dk list --json` returned `DOCKET_NOT_A_REPO` because sandboxed Node could not spawn Git. Git independently resolved the worktree, and the ticket body was read directly. No relevant diagnosis or challenge report was found.
- This is a read-only planning deliverable for `docs/plans/release-0.2.16.md`. No repository files or Docket items were changed. No builds, tests, signing or emulator measurements were performed.