---
id: dk-d5e6b97f
type: bug
created: 2026-10-28
status: todo
since: 2026-10-28
area: release
priority: P2
rank: zzzn
parent:
fixes: []
blocked_by: []
relates: []
---
# publish.mjs dies silently on some runs; sign-and-publish needs clean tree and hand-fed IDs

v0.2.2 signing, 2026-10-28:
- Attempt 1 stopped with 'Check out the release commit in a clean worktree before signing', because untracked docs/items files were present. The check could ignore paths outside the build (docs/items), or name the offending files.
- Attempt 2: publish.mjs logged only start and argv, then the parent reported STOPPED about 65 s later. There was no error line or end line in the publish log, so the cause is unknown.
- Attempt 3 succeeded but took 10.5 min, against about 5 min for v0.2.1.
- Each run still needs -KeyDocument, -PasswordReference and -AndroidSdk passed by hand; see dk-0839b342, which asks for resolving 1Password items by title.
Fix: always write an end/error line (catch unhandled rejections and child exits), add per-stage timing to the log, and default -AndroidSdk to %LOCALAPPDATA%\Android\Sdk.

v0.2.4 signing, 2026-10-30: when 1Password was locked, the first attempt stopped with a clear message (desktop app connection timed out). In the second attempt the key document was retrieved, but the password read hit an authorization timeout, and the script then stopped with "You cannot call a method on a null-valued expression" instead of naming the 1Password approval timeout. The owner had to approve two sequential prompts, one for the document and one for the password. Fix: check the op result before using it, and report the timeout plainly; consider a single op run or inject so that one approval covers both. The third attempt succeeded in about 4 minutes.

v0.2.7 signing, 2026-10-30: four attempts timed out on the second (password) approval prompt, which the owner could not find in time. Separately, publish refused with "Check out the release commit in a clean worktree before signing" because main had moved one commit past the tag. That refusal came only after both approvals had already been spent. The successful run came from a detached worktree at the tag. Fix: check that HEAD equals the tag commit before reading any secret, or have the script create its own detached worktree at the tag; ask for one approval, not two.

What's left: the unexplained silent stop only (cause unknown). The tag/HEAD/clean check, the failed-read message, the SDK default and stage log lines shipped in 0.2.15; hand-fed IDs and the single approval are superseded by the signing broker.

2026-12-28: diagnosis (challenger upheld, narrow claim): a killed publisher or a blocked log write leaves the same two-line log; what happened on 2026-10-28 is still unknown. publish.mjs now prints a line before and after each tool call to the console (ee7f721).

What's left: on a recurrence, read the last "tool begin/end" line in the broker's captured output. The broker (onepassword-vault-mcp) probably also collapses the publisher's exit status.

## Notes

### 2026-12-28T13:34:45.863Z · open · agent

2026-12-28 check at a230907: still needed. Partly: broker path covers signing; publish.mjs has no stage steps and sign-and-publish.ps1 reads secrets before the tag/clean check.

### 2026-12-28T13:52:43.892Z · open · agent

0.2.15 S4 (branch work/0215-s4-release-script): done - attended script checks local tag/HEAD/clean tree (naming dirty files) before any 1Password read; failed password read reports a possible approval timeout; SDK defaults to LOCALAPPDATA; publish.mjs logs each stage; one stubbed test. Left - the unexplained silent stop (cause unknown, no cure claimed). Not exercised against real 1Password or publication.
