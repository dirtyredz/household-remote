# Handoff: 2026-12-28, next fix is dk-d2ce7989

## State
- v0.2.15 and v0.2.16 are published (v0.2.16: commit 2a4c69e, release run 52337193739, 10:41 AM CT). The owner installed 0.2.16.
- `main` has local docs commits after 2a4c69e, not pushed. No open branches or worktrees. No code change is in flight.

## Next fix: dk-d2ce7989 (P2 bug), not started
The replacement control WebSocket can open over cellular after Wi-Fi returns, because it is not bound to the Wi-Fi network.

**Challenger verdict: UPHELD** (Sonnet `diagnosis-challenger`, 2026-12-28).
- Diagnosis: `.tmp/diag-wifi/wifi/diagnosis.md` (evidence and logs beside it; also `.tmp/diag-wifi/wifi-evidence.zip`). `.tmp` is git-ignored: keep it until the fix is validated.
- Code: `remote/TvTransport.kt:52-56` and `security/TvTrust.kt:44-53` build OkHttp with no Wi-Fi `socketFactory`. `network/WifiRoute.kt:22-28` already exists, but `ui/RemoteViewModelFactory.kt:29-30` passes it only to the probe and discovery. `docs/GOTCHAS.md:11` records the default-network use.
- The challenger's corrections: the 2.5 s reconnect is not a maximum. The socket stays on cellular as long as something keeps cellular up (about 68 s in run four). On a real phone cellular cannot reach the LAN, so expect failed or delayed attempts. On Wi-Fi without internet (from the code, not measured) every attempt could go over cellular.

**Plan direction:** bind each new control socket to the existing phone Wi-Fi route, keeping TLS pinning and recovery policy. The app's REST calls also use the default network (GOTCHAS:11); this was not measured, so decide in the plan whether they are in scope.

**Validation needed** (baseline first): repeat the diagnosis "run five" on a bound build. The first replacement must be on `wlan0`, with no cellular socket to port 8002.

## Related
- **dk-5f06233d, harness false failure, UPHELD:** `tools/emulator-e2e/run.mjs:130` requires exactly one channel, and `fake-tv.mjs:91-92` removes a stale one only on close or error. A fixed check must also assert the `wlan0` route, or a cellular channel would pass.
- **dk-db3a4c8e, stuck "No Wi-Fi":** reproduced as emulator network loss (Netsim). Attribution of the two original incidents is UNPROVEN. Emulator runs should use a private Netsim and record Wi-Fi association.
- **dk-4b82a836 stays in verify:** the owner can only see the 0.2.16 progress bar on the next update. No release just for this; it rides the next real one (the dk-d2ce7989 fix). Ask for the phone check when that ships.
- Also open: dk-82349a33, dk-078fa52e (P3), and the P2 refactors.

## Process notes
- Order used today: baseline validator, build, merge to main, validator compare, full gate, `cli.js review-launch codex-review` on main's checkout (needs Skippy's go-ahead; Skippy reads the verdict before the gate clear).
- Folkvangr scripts need `powershell -NoProfile -ExecutionPolicy Bypass -File`.
- Release push is refused until each open item worked on since the last tag has a "What's left:" line.
- Astra builders lose uncommitted state on a Command Deck restart; re-run the same brief on the same worktree with a resume note.
