# Keep the control socket on Wi-Fi (dk-d2ce7989), 0.2.17

## Owner asks (verbatim)

| Ask | Covered by |
|---|---|
| Earlier stuck "No Wi-Fi" report (brief said real phone; Skippy: unverified, no owner words exist) | Not claimed. 0.2.17 claims only dk-d2ce7989; dk-db3a4c8e stays open, unconfirmed on a real phone. |

## Plan

- **Goal:** every control WebSocket attempt leaves over the phone's Wi-Fi network.
- **Files:** `remote/TvTransport.kt`, `security/TvTrust.kt`, `remote/RemoteSession.kt`, `ui/RemoteViewModelFactory.kt`, their unit tests; `tools/emulator-e2e/run.mjs` and `fake-tv.mjs` (dk-5f06233d); `docs/GOTCHAS.md`, `docs/VERIFY.md`, `docs/releases/v0.2.17.md`.
- **App:** pass `connectivity::phoneWifiRoute` to the production transport; resolve it on every attempt and set its `SocketFactory` on the OkHttp builder. No route: the attempt fails through the existing recoverable failure path, with no default-network fallback. TLS pins, heartbeat and recovery policy unchanged. No process-wide binding, no second retry loop.
- **Harness:** the reconnect check requires Connected plus exactly one channel that answers a bounded ping (a stale, unresponsive entry is ignored; two responsive ones fail), and fails if the guest's connection to `10.0.2.2:8002` is not from the `wlan0` address.
- **Acceptance:** unit test showing the transport opens its socket through the supplied route and fails without one; fast gate green.
- **Out of scope:** app-launch/install REST calls (default network, unmeasured; filed), private Netsim and Wi-Fi association checks (dk-db3a4c8e).
- **Fast gate:** `docs/VERIFY.md` fast gate.

## Validation

- **Metric:** connections from the app to `10.0.2.2:8002` on a non-`wlan0` interface after Wi-Fi is re-enabled (emulated cellular on).
- **Method:** repeat "run five" of `.tmp/diag-wifi/wifi/diagnosis.md` on Folkvangr (`-gpu host`): connect, `svc wifi disable`, `svc wifi enable`, sample the guest's sockets until Connected and for 40 s more. 3 trials per build, same method for both.
- **Target:** 0 non-`wlan0` connections in all 3 trials, and Connected within 60 s with no key replay.
- **Baseline:** pre-change SHA `b62cd5f` (app code identical to `v0.2.16`); expected at least one cellular connection in at least one trial. No cellular connection on the baseline means INCONCLUSIVE.

Recorded: `b62cd5f`, median 1, min-max 1-1 cellular connections (3/3 trials), report `.tmp/validate-wifi/report.md`.
