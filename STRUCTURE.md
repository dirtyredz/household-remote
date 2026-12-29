# Structure

## Layout

```text
.
|-- .github/
|   `-- workflows/          unsigned Android CI and draft release jobs
|-- config/                 fictional public example
|-- docs/                   living maps, verification, plans, research notes, and Docket items
|-- scripts/                owner, release, validation cleanup and CI runner entry points
|-- src/
|   |-- android/            app build, resources, release engines, and shared palette and icon sources
|   |   `-- app/src/main/java/com/dirtyredz/householdremote/
|   |       |-- apps/
|   |       |-- discovery/
|   |       |-- inventory/
|   |       |-- network/
|   |       |-- persistence/
|   |       |-- power/
|   |       |-- remote/
|   |       |-- security/
|   |       |-- selfupdate/
|   |       `-- ui/
|   `-- household/          local manifest export and privacy guard
`-- tools/                  shared script runner and tests; emulator-e2e/ drives the app against a fake TV
```

- `src/android/`: independent Kotlin/Compose Gradle build; `app/src/main/res/` owns Android resources and `gradle/` owns the pinned catalog and wrapper.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/inventory/`: serializable models, strict bounded JSON decoding and encoding (`HouseholdCodec`), validation and MAC-based merge (`HouseholdRules`), atomic storage and the selected household snapshot (`HouseholdState`).
- `src/android/app/src/main/java/com/dirtyredz/householdremote/discovery/`: the SSDP query and Samsung filter (`SsdpDiscovery`, including `replacementIp` for MAC-based recovery), the Wi-Fi-pinned `SsdpSocket` seam, the per-stage `DiscoveryReport`, the `MulticastLockHandle` lifecycle (`withLock`, in `MulticastLock.kt`) and REST probes (`TvProbe`).
- `src/android/app/src/main/java/com/dirtyredz/householdremote/security/`: encrypted credentials, digests, and TV certificate trust.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/remote/`: the foreground session and its bounded recovery state machine (`RemoteSession`, timing in `SessionTiming`), the `TvTransport` socket seam with its OkHttp/heartbeat implementation, the Samsung protocol frames (keys, `SamsungProtocol.text`, and `ed.apps.launch`), current-attempt IME forwarding (`ImeEvents` defers early starts), outgoing keyboard frame recognition, and the typed `ConnectionStatus`/`ConnectionFailure` contract (`RemoteSession` keeps its own credential steps: storage is already behind `security/Credentials`, and each read, discard or token/pin store picks the next session transition under the attempt identity, so a separate collaborator would only add a result type).
- `src/android/app/src/main/java/com/dirtyredz/householdremote/remote/messages/`: one `TvMessageLog` per ViewModel tracks the selected TV, reconnects and the last 100 sanitized `LoggedMessage` records. `MessageRedactor` scrubs identities and sensitive fields before storage.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/remote/input/`: `KeyDispatcher` serializes taps, app-launch fallbacks, cancellable grid batches and live text through `InputQueue`. It holds one fresh recovery key and handles one-shot standby. It captures the delay for explicitly paced presses when queuing a batch. The queue coalesces unsent snapshots and reserves an input-end barrier.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/remote/grid/`: `GridLayout` plans directed paths. `GridKeyboard` defines OK and direct digit keys, pages, switches and shift for `GridKeyboard.household` and the photo-derived `JellyfinGridLayout`. `GridTyping` tracks projected page, shift and focus. `GridPacing.kt` owns delay bounds and persisted settings.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/power/`: WOL, identity-checked awake polling, and `PowerController` (power intent, operation state, cancellation, wake orchestration; no Compose).
- `src/android/app/src/main/java/com/dirtyredz/householdremote/apps/`: the four app buttons' Samsung app IDs (`TvApp`), the read-only private-LAN install probe (`AppInstallClient`), the state-changing REST launcher (`RestAppLauncher`), and `AppController` (install checks, REST-to-websocket launch fallback, cancellation and stale-session guards; no Compose), plus the one-time removal of v0.2.0 calibration data.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/network/`: canonical private IPv4 policy (`PrivateLan`) shared by inventory, discovery and HTTP, the phone's Wi-Fi availability (`WifiMonitor`/`AndroidWifiMonitor` over the pure `WifiNetworks` bookkeeping), the TV information port's shared HTTP rules (`TvInfoPort`: client settings, private-LAN guard, shutdown; used by `apps` and `TvInfoClient`, which route each call through `over`), the one phone-Wi-Fi resolver (`PhoneWifi.pickWifi`/`phoneWifiNetwork`, used by `WifiRoute`, which hands that network's interface to `WakeOnLan` and its sockets to `AndroidSsdpSocket`, `TvInfoClient`, the app REST clients and the control socket (`remote/OkHttpTvTransport`, direct, never through a system proxy)) and the Wi-Fi settings shortcut.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/selfupdate/`: release feeds, verified downloads, package inspection, and installation.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/persistence/`: shared atomic file writes.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/`: the activity, the `RemoteApp` lifecycle route, `RemoteState`, and the ViewModel plus its factory (the composition root); `ui/SessionBinding` maps connection status to input, implements `PowerLink` for the power controller, and owns the shared session teardown (`endSession()`).
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/remote/`: stateless screen sections including the TV/status header, power row, navigation, `AudioChannelRow` and app buttons. `RemoteScreen` owns the no-scroll layout rule (`compactRemote`) and `RemotePresentation` maps state to power and connection labels and their string resource IDs.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/remote/controls/`: shared buttons, haptics, touch targets (`RemoteTarget` and `RemoteMinTarget`), one-line `FitText`, rockers and the D-pad with its decorative `HeartShape` and circular OK touch target.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/setup/`: TV management sheet, JSON import and pairing dialogs; the manual Keyboard button stays with its navigation row in `ui/remote/NavigationActions.kt`.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/typing/`: `LiveTyping` owns the invisible focused field and its IME-visibility latch; `TypingInput` owns manual and TV-IME transitions, layout policy and each generation's draft, routes no-IME edits to `remote/grid/GridTyping`, and routes TV-IME edits to full-string snapshots; `TypingLayout` (Shared or Jellyfin, with its persisted `TypingLayoutSettings`) picks the TV grid, set by app buttons or Settings. There is no visible strip, dialog or submit.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/settings/`: overflow quick-actions sheet, full-screen settings (including the `TypingLayoutControl` keyboard-layout choice), manual updates (`UpdateControl` renders; its control-scoped `UpdateViewModel` owns the updater, artifact, verified file and busy state), and `TvMessagesScreen` with shared display and clipboard formatting in `TvMessageFormatter`.
- `src/android/app/src/main/java/com/dirtyredz/householdremote/ui/theme/`: Material 3 black/hot-pink theme; `RemoteColorScheme.kt` maps Material roles. Controls use generated `RemotePalette` colours directly. `RemoteTokens.kt` owns borders, ring state and the D-pad-centred radial background brush.
- `src/android/app/src/test/`: offline JVM and fake-server tests mirror production packages, including `remote/input/`, `remote/grid/` and `remote/messages/`. Mixed app-launch and recovery tests stay in `remote/`. `discovery/FakeLan` puts fake TVs on loopback behind the production UDP and TCP sockets.
- `src/android/app/src/androidTest/`: Compose UI instrumentation tests that mount pure composables with fake state; never the ViewModel, updater or a TV.
- `src/android/palette/palette.json`: shared colour source for Compose, Android backgrounds and launcher artwork.
- `src/android/icons/`: heart/arrows source SVG and deterministic generator/check for adaptive and monochrome vectors, `icon_background`, `remote_background` and `ui/theme/RemotePalette.kt`.
- `src/android/releases/`: `.mjs` engines for unsigned staging, provenance, signing, manifest construction, and draft publication.
- `src/household/`: explicit manifest export, private-data guard and offline tests. Real input is ignored `config/household.local.json`; exports stay under `.tmp/`.
- `scripts/release/`: `.ps1` entry points for the retired one-time provisioning and the disposable signing smoke; the signing/publication engines live in `src/android/releases/` and are run by the vault broker.
- `scripts/validation/`: `remove-run.ps1` saves a finished ANU/Folkvangr run's logs and deletes its run dir; `run-dir.ps1` is the guarded part sent to the host; `export-logs.ps1` writes each export to a new local directory; `run-dir.test.mjs` tests both.
- `scripts/owner/owner-run.ps1`: verbatim owner-run 1.0.0 template.
- `tools/script-run/`: verbatim script-run template and tests from ~/.claude/templates/scripts.
- `tools/emulator-e2e/`: `run.mjs` boots a headless emulator and runs the connection cases; `fake-tv.mjs` is its loopback-only TV; `guest.mjs` stops all adb traffic once that emulator is gone.
- `.github/workflows/`: unsigned Android CI and draft release jobs, on the repository's own ANU runner (no hosted runners).
- `scripts/ci-runner/`: `setup-runner.ps1` installs that runner on ANU (dry run unless `-Apply`); `job-started.ps1` waits for spare ANU capacity.
- `config/`: fictional inventory example only; no household data shipped.
- `docs/`: living maps, verification and distribution notes; `plans/` records implementation plans, `research/` records supporting research notes, `releases/` holds the per-version release statements publication requires, and `items/` contains Docket work items.

Place code with its owning responsibility; keep files below approximately 800 lines.
