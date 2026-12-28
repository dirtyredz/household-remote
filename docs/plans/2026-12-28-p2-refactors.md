## Chosen scope

Set by the project lead 2026-12-28 after the plan trim. Where this differs from the slice text below, this wins. All nine items stay in; landings drop from 12 to four gated groups. Each slice is still its own commit; a group is gated once on ANU.

| Group | Slices | Closes |
|---|---|---|
| G1 (mechanical) | S1, S2, S3, S6, S7 | dk-bc241114, dk-e617a02c, dk-0c3c765e, dk-8d08faff, dk-9f91e29d |
| G2 (inventory, network) | S4, S5 | dk-7cb7bf12, dk-9e9542f8, dk-2d4ef604 (the address predicate moves anyway) |
| G3 (typing) | S8, S9 | dk-7ad682bb |
| G4 (diagnostics) | S10, S11, S12 | dk-4906d09a |

- **Cut:** separate `GridPacingSettings.kt` (move `GridPacing.kt` whole; the item only asks for nesting).
- **Cut:** separate validation and merge files; one `HouseholdRules.kt` beside `HouseholdCodec.kt` is enough.
- **Cut:** moving `fakeRestParsesIdentity`; adapt it where S1 puts it.
- **Cut:** `RemoteStringResources.kt` and its test; put the mappers beside the enums in `RemotePresentation.kt` (the item allows this).
- **Cut:** extra theme mapping tests; update references, keep the generator `--check` and byte comparison.
- **Cut:** separate `MessageRedactorTest` and a full `ImeEvents` matrix; add only cases the existing tests lack.
- **Cut:** local Gradle setup (Verification step 1) and the manual compact/large-text comparisons (step 6); no item asks for them.
- **Kept:** `PrivateLanTest` range boundaries (the guard is moving). In G4, run the unchanged `TvMessageLogTest` after the extraction commit, before the typed-history commit; if it cannot be kept green, split G4 into two landings.

## Owner asks (verbatim)

| # | Owner's words (verbatim, with source) | Slice | Real-data acceptance check | Status |
|---|---|---|---|---|
| — | None beyond the standing backlog, per the dispatch brief. | All | No new owner acceptance requested. Preserve existing contracts and pass the fast gate. | kept |

## Goal

Complete the remaining work in the nine enumerated P2 refactors as independently landable changes, preserving behavior, appearance, network routing, privacy and test coverage. The brief says eight but supplies nine distinct IDs.

**Diagnosis:** none (structural refactors with no reported regression).

### Current-tree assessment

Checked against `c5662d64d08e501ca20be154f3740ff2fa221680`. Filtered `dk list --json` and `dk show --json` returned `DOCKET_NOT_A_REPO` despite Git recognizing the checkout. The tracked item bodies and notes were read directly and checked against source. Open notes remain discussion input.

| Item | Verified current state | Disposition |
|---|---|---|
| `dk-0c3c765e` | `CoreTest.kt` contains six tests across five responsibilities. No shortcut case survives. | Split remaining cases. |
| `dk-7cb7bf12` | `HouseholdImport` still exposes `Json` and combines parsing, validation, address policy and merging. | Complete refactor. |
| `dk-9e9542f8` | `SessionTiming.approvalMs` is already injected. HTTP loopback exceptions, validation bypass and configurable HTTP/WSS ports remain. | Complete endpoint work only. |
| `dk-bc241114` | `PowerTest` and `SessionTest` remain at the test root. The diagram is shallow. Calibration and shortcut files are gone. `ui/typing` now has three files. | Move two tests and update diagram. No UI folding needed. |
| `dk-8d08faff` | Public `powerLabelText`, inline power-status mapping and inline connection mapping remain. | Consolidate all three. |
| `dk-9f91e29d` | Scheme, aliases and excess generated XML remain. The power alias is now `RemotePowerPink`. | Complete refactor using current names. |
| `dk-4906d09a` | Session-owned log, IME matching and pending flag remain. Log still combines protocol recognition, redaction, history and rendering. Settings still has only two pages. | Extract responsibilities. Navigation condition has not arisen. |
| `dk-7ad682bb` | `GridKeyboard` already owns vocabulary, start and character lookup. `GridLayout` owns BFS order. Queue already accepts `InputEntry.Grid`. OK, digit generation, implicit pacing, literal cap and duplicate opening decisions remain. | Complete remaining seams. |
| `dk-e617a02c` | Main and test `remote/grid/` exist. `GridPacing`, `KeyDispatcher` and `InputQueue` remain directly under `remote/`. | Finish nesting and mirrors. |

**None of the nine items is ready to close unchanged.** Close each after its remaining slices pass verification. Keep completed portions intact and retire obsolete instructions without recreating removed features.

## Placement

Paths below use these roots.

- `M/` = `src/android/app/src/main/java/com/dirtyredz/householdremote/`
- `T/` = `src/android/app/src/test/java/com/dirtyredz/householdremote/`
- `A/` = `src/android/app/src/androidTest/java/com/dirtyredz/householdremote/`
- `R/` = `src/android/app/src/main/res/`

### S1 — Test mirror and tree (`dk-bc241114`)

- Move `T/PowerTest.kt` → `T/power/PowerTest.kt` and `T/SessionTest.kt` → `T/remote/SessionTest.kt`, changing package declarations and imports. Preserve class and method names.
- `STRUCTURE.md` — extend the Layout diagram through the Android package root to `apps`, `discovery`, `inventory`, `network`, `persistence`, `power`, `remote`, `security`, `selfupdate` and `ui`. Break the oversized package-root bullet into responsibility-specific bullets while preserving the hook-recognized layout.
- Leave `ui/setup`, `ui/typing` and `ui/theme` intact. No calibration or shortcut package restoration.

### S2 — Input and pacing packages (`dk-e617a02c`)

| Move | Responsibility |
|---|---|
| `M/remote/KeyDispatcher.kt` → `M/remote/input/KeyDispatcher.kt` | Serialized dispatch, held key and cancellation |
| `M/remote/InputQueue.kt` → `M/remote/input/InputQueue.kt` | Typed entries, bounds and barriers |
| `M/remote/GridPacing.kt` → `M/remote/grid/GridPacing.kt` | Grid delay constants and coercion |
| Extract `M/remote/grid/GridPacingSettings.kt` | Existing preference persistence, retaining `typing` and `gridDelayMs` |
| `T/remote/{GridQueueTest,InputQueueTest,PendingKeyTest,StandbyDispatchTest,TextInputTest}.kt` → corresponding `T/remote/input/` paths | Dispatcher and queue test mirror |

Update imports in `M/ui/{RemoteViewModel,RemoteViewModelFactory,RemoteState,SessionBinding}.kt`, `M/ui/settings/SettingsScreen.kt`, `T/CoreTest.kt`, `T/remote/{AppLaunchTest,ConnectionRecoveryTest}.kt`, `T/ui/{RemoteStateTest,RemoteViewModelFixture}.kt` and `T/ui/typing/TypingInputTest.kt`. Restore explicit `SamsungProtocol` imports where moving out of its package removes implicit visibility.

Keep mixed app-launch and connection-recovery integration tests under `T/remote/`. Their principal contracts still span the session and protocol.

### S3 — Component tests (`dk-0c3c765e`)

Remove `T/CoreTest.kt` after transferring every assertion.

| Existing method | Destination |
|---|---|
| `identitySurvivesIpDriftAndDeduplicates` | `T/inventory/HouseholdMergeTest.kt` |
| `manifestsRejectSecretsAndPublicAddresses` | `T/inventory/HouseholdCodecTest.kt` |
| `exactProtocolAndTokenEncoding` | `T/remote/SamsungProtocolTest.kt` |
| `wakePacketIsSixFfAndSixteenMacs` | `T/power/WakePacketTest.kt` |
| `inputIsImmediateAndNeverReplayedAfterCancellation` | `T/remote/input/KeyDispatcherTest.kt` |
| `updateRejectsWrongFlavorSignerDowngradeAndHost` | `T/selfupdate/UpdateContractTest.kt` |

Use small local fixtures. Sharing a globally available test TV solely to eliminate a few literal values would couple unrelated tests.

### S4 — Household codec and rules (`dk-7cb7bf12`)

- `M/inventory/Household.kt` — retain serializable `Tv` and `Household` models only.
- New `M/inventory/HouseholdCodec.kt` — private strict `Json`, bounded decode and narrowly typed `decode(text): Household` and `encode(household): String`. Decoding delegates semantic validation.
- New `M/inventory/HouseholdValidation.kt` — TV normalization, field constraints, inventory cardinality, duplicate detection and selected-ID validation.
- New `M/inventory/HouseholdMerge.kt` — validated MAC-based merge, preserving identity, selection and existing name while refreshing IP and model.
- New `M/network/PrivateLan.kt` — the single pure canonical private-IPv4 predicate shared by inventory and network consumers. No DNS or Android dependency.
- `M/inventory/TvRepository.kt` — use the codec for reads/writes and merge function for folding. Preserve atomic storage and load fallback.
- `M/discovery/{SsdpDiscovery,TvInfoClient}.kt`, `M/network/TvInfoPort.kt`, `M/ui/RemoteViewModel.kt` — migrate address checks, validation and manifest decoding.
- `T/ui/{RemoteViewModelFixture,AddressRecoveryIntegrationTest}.kt` and S3 inventory tests — migrate merge and encoding callers.

Keep `HouseholdRepository.merge` and `HouseholdState` behavior unchanged. Removing the repository method would expand a naming and codec refactor into a persistence-interface redesign.

### S5 — Test-only endpoints (`dk-9e9542f8`)

**Production**

- `M/network/TvInfoPort.kt` — unconditional private-LAN guard with no loopback parameter. Retain common HTTP policy and shutdown.
- `M/discovery/TvInfoClient.kt` — only `probe(ip)` remains. Use port 8001 and always validate the returned TV.
- `M/apps/{AppInstallClient,AppLauncher,AppRest}.kt` — remove port and loopback parameters. Retain existing injectable HTTP clients, fixed application URL and guard locations.
- `M/remote/RemoteSession.kt` — remove `DEFAULT_PORT`, port arguments and port-bearing `Target`. Store the selected `Tv` directly, preserving full-TV equality, candidate handling, saved-address comparison and halted-target semantics.
- `M/remote/SamsungProtocol.kt` — fixed control port 8002 in the two-argument URL builder.
- Leave `SessionTiming`, `TvTransport`, `WifiRoute` and production composition wiring intact.

**Tests**

- New `T/network/LoopbackSockets.kt` — extract the TCP redirection mechanism from `T/discovery/FakeLan.kt`. Inject a loopback destination and optional dial-observation hook. Use direct sockets, reject unexpected logical destinations and never forward to the original address.
- `T/discovery/FakeLan.kt` — retain announcement handling, unreachable-device simulation and dial tracking through the extracted factory.
- `T/remote/TvTransportTest.kt` — adapt `loopbackTransport` to receive the fake peer destination through `FakeWifi`, retaining production `OkHttpTvTransport`.
- `T/remote/{SessionTest,ConnectionRecoveryTest,AppLaunchTest,SamsungProtocolTest}.kt`, `T/apps/AppInstallTest.kt`, `T/network/TvInfoPortTest.kt` — inject test endpoints through socket factories or existing clients. Give fixtures valid fictional private logical addresses. Keep actual TCP destinations on loopback.
- Move `SessionTest.fakeRestParsesIdentity` into `T/discovery/TvInfoClientTest.kt` during this slice, where the production probe contract can be exercised without the old bypass.

The shared test socket factory adds a small fixture abstraction, justified by discovery, application HTTP and WSS all needing the same logical-address-to-loopback translation.

### S6 — UI resource mapping (`dk-8d08faff`)

- New `M/ui/remote/RemoteStringResources.kt` — internal exhaustive, `@StringRes`-annotated mappings for `PowerLabel`, `PowerStatus` and `ConnectionLabel`.
- `M/ui/remote/{PowerControl,ConnectionIndicator}.kt` — remove public `powerLabelText` and inline mapping tables. Resolve mapped IDs through `stringResource`.
- New `T/ui/remote/RemoteStringResourcesTest.kt` — explicit enum-to-ID contract.

Keep `RemotePresentation.kt` a pure state-to-enum mapping. `RemoteScreen`, `RemoteHeader`, resource text, click behavior and accessibility modifiers remain unchanged.

### S7 — Theme and palette (`dk-9f91e29d`)

- Extract `remoteColors` unchanged from `M/ui/theme/RemoteTheme.kt` into `M/ui/theme/RemoteColorScheme.kt`. Retain theme assembly, shapes and typography in `RemoteTheme.kt`.
- `M/ui/theme/RemoteTokens.kt` — retain derived borders, enabled-state ring and measured background treatment. Remove direct color aliases.
- `M/ui/remote/PowerControl.kt` and `M/ui/remote/controls/{RemoteButton,RemoteRocker,DirectionPad}.kt` — use generated `RemotePalette` fields directly for former aliases.
- Move `src/android/icons/palette.json` → `src/android/palette/palette.json`. Preserve every value and key.
- `src/android/icons/generate-icons.mjs` — read the relocated source and update generated headers. Retain the existing command entry point, deterministic checks and SVG/vector generation.
- Regenerate `M/ui/theme/RemotePalette.kt`, `R/values/colors.xml` and `R/values/remote_colors.xml`. Keep all Kotlin palette fields and only XML colors `icon_background` and `remote_background`. Other generated assets must remain byte-identical.
- `T/ui/theme/RemoteTokensTest.kt` — update alias references and strengthen mapping coverage.

Preserve these distinctions exactly.

| Existing use | Generated field |
|---|---|
| Button surface | `control` |
| Rocker and ring surfaces | `surface` |
| Content and disabled content | `text`, `disabled` |
| Disabled heart | `disabledSurface` |
| Accent and power fill | `accent`, `power` |

Keep `power` and `accent` as distinct source roles despite identical current values. Keeping one generator avoids changing CI and verification entry points.

### S8 — Grid planning and pacing (`dk-7ad682bb`, part 1)

- `M/remote/grid/GridKeyboard.kt` — own the OK key and direct-digit key lookup alongside existing keyboard vocabulary and target data. Retain current defaults.
- `M/remote/grid/GridTyping.kt` — `GridWalk` consumes those mappings. Give `GridPress` an explicit required pacing flag independent of its optional diagnostic target.
- `M/remote/input/KeyDispatcher.kt` — translate planner presses into queue entries. Capture configured spacing for paced presses and zero for unpaced presses at enqueue time. Target presence controls logging only.
- `M/remote/input/InputQueue.kt` — name the existing 8192 limit beside `CONTROL_LIMIT`. Retain its current total-entry counting rule and atomic batch acceptance.
- `T/remote/grid/{GridTypingTest,JellyfinGridTypingTest}.kt`, `T/remote/input/{GridQueueTest,InputQueueTest}.kt` — update constructors and cover the independent contracts.

Keep `GridLayout.directions`, `GridKeyboard` page/shift logic and `InputQueue.grid(List<InputEntry.Grid>)` intact. The queue's captured delay already represents dispatch timing, so it needs no additional duplicate flag.

### S9 — Keyboard lifecycle (`dk-7ad682bb`, part 2)

- `M/ui/typing/TypingInput.kt` — own closed, manual-grid and TV-IME generation transitions through `onManualOpen()` and `onTvIme(active)`, including the active layout policy, draft and focus invalidation. Expose the resulting open state.
- `M/ui/RemoteViewModel.kt` — retain foreground/input eligibility and dispatcher orchestration. Forward opening events and mirror the returned state instead of choosing open versus upgrade itself.
- `M/ui/RemoteState.kt` — retain immutable `keyboardOpen` and derived `keyboardVisible` as presentation output. Preserve keyboard invalidation when usable input disappears.
- `T/ui/typing/TypingInputTest.kt`, `T/ui/{RemoteStateTest,SessionBindingTest}.kt` — cover transitions through both the controller and ViewModel.

The immutable UI snapshot remains a projection of controller state. This preserves Compose observation without adding another mutable state owner.

### S10 — Attempt-scoped IME events (`dk-4906d09a`, part 1)

- New `M/remote/ImeEvents.kt` — exact event matching, pending-start state, readiness delivery and reset.
- `M/remote/RemoteSession.kt` — delegate matching after current-attempt filtering and incoming logging. Retain event parsing, recovery and connection ownership.
- New `T/remote/ImeEventsTest.kt` — isolated event-state cases.
- `T/remote/RecoveryPolicyTest.kt` — retain integration coverage. It is already 769 lines, so put additional cases in the focused test file.

### S11 — Diagnostic ownership and sanitization (`dk-4906d09a`, part 2)

- Move `M/remote/TvMessageLog.kt` → `M/remote/messages/TvMessageLog.kt` — bounded history, selected identity and reconnect bookkeeping.
- New `M/remote/messages/MessageRedactor.kt` — recursive sanitization, sensitive-field rules, identity scrubbing, patterns, malformed-message handling and safe base64 transformation.
- `M/remote/SamsungProtocol.kt` — recognize outgoing keyboard frames and distinguish snapshot, input-end, digit and unrelated frames. Keep sanitization outside the protocol.
- `M/remote/RemoteSession.kt` — require an injected log, retaining all existing observation points.
- `M/ui/{RemoteViewModelFactory,RemoteViewModel}.kt` — create one log per ViewModel at the composition root, pass that same instance through the session factory, dispatcher grid callbacks, ignored-character callback and UI stream.
- `T/ui/RemoteViewModelFixture.kt` and `T/remote/{SessionTest,AddressRecoverySessionTest,ConnectionRecoveryTest,RecoveryPolicyTest}.kt` — supply explicit per-fixture logs. Preserve the trailing transport lambda by keeping transport last.
- Move `T/remote/TvMessageLogTest.kt` → `T/remote/messages/TvMessageLogTest.kt`. Add `T/remote/messages/MessageRedactorTest.kt` and extend `T/remote/SamsungProtocolTest.kt`.

Retain the existing formatted stream for this intermediate landing so the privacy extraction can be verified independently.

### S12 — Typed diagnostic history and rendering (`dk-4906d09a`, part 3)

- New `M/remote/messages/LoggedMessage.kt` — immutable sanitized records with timestamp, typed direction or marker, sanitized JSON, optional sanitized decoded text and grid target as appropriate. Represent reconnect and ignored-character notices explicitly.
- `M/remote/messages/TvMessageLog.kt` — publish `StateFlow<List<LoggedMessage>>`. Only sanitized values may enter history.
- New `M/ui/settings/TvMessageFormatter.kt` — exact existing timestamp, direction, pretty JSON, decoded suffix, placeholder and marker rendering. Provide the single clipboard formatting path.
- `M/ui/settings/{SettingsScreen,TvMessagesScreen}.kt` — accept typed entries, render through the formatter and copy the same display strings separated by two newlines.
- `M/ui/RemoteViewModel.kt` — expose the typed flow. `RemoteApp.kt` continues passing it through unchanged.
- `T/remote/messages/TvMessageLogTest.kt`, `T/remote/RecoveryPolicyTest.kt` — assert structured history and ordering. New `T/ui/settings/TvMessageFormatterTest.kt` — exact displayed and copied output.

Keep the existing two-page settings navigation. The item's third-page condition remains unmet because update controls are inline.

## Sequence

Each numbered slice is a separate buildable landing and developer dispatch. Use the current integrated base for each wave. Recheck the named callers before editing and keep each dispatch limited to its listed files, direct dependencies and tests.

| Wave | Slice | Priority | Work and ordering |
|---|---|---|---|
| 1 | S1 | essential | Move root tests and establish the package diagram. No behavior edits. |
| 1 | S6 | essential | Consolidate UI resource mappings. Can run alongside S1. |
| 2 | S2 | essential | Move input and pacing before any dispatcher, grid, session-fixture or ViewModel edits. |
| 3 | S3 | essential | Split `CoreTest` directly into final package locations. |
| 3 | S7 | essential | Split theme and relocate palette after S6 has landed its `PowerControl` changes. |
| 3 | S8 | essential | Finish planner vocabulary and pacing after S2. Can run alongside S3 and S7. |
| 4 | S4 | essential | Extract inventory responsibilities and migrate all codec/address callers using the focused S3 tests. |
| 5 | S5 | essential | Remove endpoint escapes after S4 establishes the common address predicate. Migrate the already-moved session tests. |
| 5 | S9 | essential | Consolidate keyboard transitions after S8. Can run alongside S5. |
| 6 | S10 | essential | Extract IME handling after S5 finishes `RemoteSession` target changes. |
| 7 | S11 | essential | Inject the diagnostic log and extract recognition/redaction after session and ViewModel changes settle. |
| 8 | S12 | essential | Change history representation and UI rendering together after S11. |

**Parallelism:** S1/S6, S3/S7/S8 and S5/S9 have disjoint implementation files within their waves. Assign shared living-document edits to one integration owner per wave. Serialize Gradle verification on ANU.

Do not dispatch all nine items together to one developer. Even the largest slice, S11, is bounded to one diagnostic data path and its direct construction sites. Keep each dispatch well below 250k context.

For implementation, run `docket guide` before the first item write, claim through `dk` in the current worktree and release claims when finished. Re-read authoritative bodies and raise unresolved notes with the owner before changing bodies. Close multi-slice items only after their final slice passes.

## Tests

| Slice | Required coverage |
|---|---|
| S1–S3 | Compare discovered tests before and after moves. Preserve all six CoreTest methods, two PowerTest methods and five SessionTest methods, including assertions, fake peers and coroutine scheduling. Confirm no accidentally duplicated tests or stale package references. |
| S4 | `HouseholdCodecTest` covers strict unknown-key rejection using an otherwise valid manifest, 64 KiB text limit, 1–32 TVs, duplicate IDs and normalized MACs, unknown selection and round-trip fidelity. `HouseholdMergeTest` covers MAC normalization, IP/model drift, retained ID/name/selection, conflicts and full inventory. Add `T/network/PrivateLanTest.kt` for all private-range boundaries, public, loopback, malformed and noncanonical addresses. Retain address-recovery integration tests. |
| S5 | Assert private logical addresses reach only injected loopback peers. Reject loopback, public addresses and hostnames before network work. Verify invalid TV metadata cannot bypass validation. Assert port 8001/8002, paths, query encoding, GET/POST semantics, one empty launch POST, timeout/cancellation, no retries or redirects, changed-pin rejection, approval timeout and recovery through `FaultProxy`. Construct recovery transport after server/proxy startup or resolve its destination lazily. |
| S6 | Explicit expected resource IDs for all six `PowerLabel`, six `PowerStatus` and seven `ConnectionLabel` values, including short unavailable/no-Wi-Fi labels. Retain existing `RemotePresentationTest` and independent Compose semantics assertions. |
| S7 | Preserve palette ARGB values, every Material role including fixed roles, contrast, derived borders, disabled treatments and power alpha. Compare generated vectors and launcher XML with the pre-change tree. Assert only the two consumed XML colors remain. |
| S8 | Preserve all-pairs shortest paths, exact household and Jellyfin sequences, shift/page landings and projected focus. Test unpaced labeled and paced unlabeled presses independently. Verify direct shared digits remain unpaced and Jellyfin digits remain grid-paced. Check delay capture across setting changes, 8192-entry boundary, atomic rejection, 16-control limit, cancellation and no replay. |
| S9 | Test repeated manual open without resetting the draft, manual-to-IME upgrade, repeated start, early end, end during manual input, Jellyfin ignoring both events, saved-layout startup, layout changes, close versus dismissal, standby, selection, background and reconnect. Assert one reserved end barrier on phone close and no automatic Enter. |
| S10 | Test case-sensitive top-level events, unrelated IME events, early start followed by readiness, early end cancellation, repeated channel-connect, teardown and stale callbacks. Deferred start must occur after Connected is emitted. |
| S11–S12 | Test nested sensitive keys including numeric values, arrays, unknown strings, names, addresses, serials, malformed JSON/base64, safe grid targets and sanitized base64 regeneration. Inspect stored records independently from rendered text. Verify incoming-before-parse ordering, outgoing-attempt filtering, 100-entry bound including notices, same-MAC identity refresh, clear on switch, reconnect marker only on subsequent usable sessions, unchanged pretty-printing and clipboard separators. |

Preserve existing route tests in `T/discovery/WifiSocketsTest.kt`, `T/remote/TvTransportTest.kt`, `T/power/WakeOnLanTest.kt` and recovery tests. Include the supplied-route, absent-route and SOCKS-proxy cases in every network-related verification.

## Verification

Run the exact `docs/VERIFY.md` fast gate for every independently landed slice and the integrated result. No build or test was run during planning.

1. Use installed JDK 17/21 and SDK 36 with `ANDROID_HOME` configured. Follow the documented `.tmp/test-temp`, `TEMP`, `TMP` and isolated Gradle registry setup. Inspect competing Android builds with `Get-CimInstance Win32_Process`.
2. Run **`anu_run fastGate`** on ANU using `anu.commands.json`. Require `ktlintCheck`, both debug JVM suites, both release lint tasks, `assemble` and `bundle`. Preserve offline, no-daemon and in-process Kotlin settings. No local Gradle build on Valhalla.
3. Run the remaining gate commands locally from repository root.

   - `node --test src/household/export.test.mjs src/household/privacy.test.mjs src/android/releases/contract.test.mjs src/android/releases/publication.test.mjs tools/script-run/script-run.test.mjs tools/emulator-e2e/guest.test.mjs scripts/validation/run-dir.test.mjs`
   - `node src/android/icons/generate-icons.mjs --check`
   - `powershell -NoProfile -File scripts/release/signing-smoke.ps1`
   - `dk check`

4. For S7, regenerate with `node src/android/icons/generate-icons.mjs` before checking generated files. Inspect the generated diff and source-path references.
5. Review both flavor test reports for preserved coverage. Check package declarations against final paths and confirm no obsolete `HouseholdImport`, endpoint override, loopback bypass, public label mapper or removed color alias remains.
6. For UI slices, retain the separate fake-state Compose checks under `A/ui/remote/{PowerControlTest,RemoteScreenTest}.kt`, `A/ui/settings/SettingsUiTest.kt` and `A/ui/typing/LiveTypingTest.kt`. Where separately available, compare compact and tall layouts, large text, power semantics, Wi-Fi action, D-pad glow, keyboard visibility and sanitized message display/Copy. Report connected tests separately from the fast gate.

**Network invariants:** preserve fresh Wi-Fi resolution on every control attempt, `socketsOrNoWifi`, direct sockets, `Proxy.NO_PROXY`, TLS pinning, discovery binding and multicast lock, per-call Wi-Fi probes with zero idle connections, and Wi-Fi-bound wake broadcasts. Keep the strict private-LAN guard and all existing address-validation paths. No test may contact a real TV.

No release, permanent signing, publication, installed-device smoke or live-TV acceptance. The documented disposable signing smoke remains part of the gate. Clean up ANU validation directories through `scripts/validation/remove-run.ps1` as documented.

Validation: none (behavior-preserving refactors).

## Docs

- `STRUCTURE.md` — S1 establishes the package diagram. S2 records input/grid ownership and mirrors. S4 records inventory and address policy. S7 records the palette source. S11–S12 record diagnostic ownership and UI formatting.
- `docs/ARCHITECTURE.md` — correct stale `remote/GridTyping` and `InputQueue.Grid` references to `remote/grid/GridTyping` and `InputEntry.Grid`. Document explicit pacing, typing lifecycle ownership, attempt-scoped IME handling and injected sanitized history.
- `docs/GOTCHAS.md` — update palette source/output paths and test-only endpoint guidance. Preserve Wi-Fi and private-LAN warnings.
- `docs/DECISIONS.md` — update the palette source reference and current grid path while retaining historical decisions and unverified Jellyfin assumptions.
- `docs/FEATURES.md` — no feature changes. Leave acceptance status unchanged.
- `docs/VERIFY.md` — retain existing commands and wildcard test filters. The moved `SessionTest` and `PendingKeyTest` remain discoverable.

## Open questions / assumptions

- **Routing scope.** `dk-d2ce7989` is done and the control WebSocket is Wi-Fi-bound. Current `AppInstallClient` and `RestAppLauncher` still use default-network clients, explicitly recorded in `docs/GOTCHAS.md` and separate P3 `dk-3a8d8381`. Assume the constraint means preserve every existing routing guarantee and introduce no new fallback. Changing the two REST routes requires separate behavioral work. Do not claim the present tree already guarantees Wi-Fi routing for every TV request.
- **Obsolete backlog directions.** Assume removed shortcut/calibration files require no replacement. The conditional third settings page and additional UI grouping have no current trigger.
- **Docket notes.** Existing open discussion includes a proposal to fold `ui/typing`. Its current three-file responsibility is coherent. Retain it and surface that conclusion when settling the note with the owner.
- **Scope count.** All nine explicitly named IDs are included. No additional backlog item, release work or real-TV verification is authorized by this plan.