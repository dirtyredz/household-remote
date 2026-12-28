import test from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync, spawn, spawnSync } from 'node:child_process';
import { once } from 'node:events';
import { copyFileSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { SOURCE_REPO, flavors } from './contract.mjs';
import { publishDraft } from './draft.mjs';
import { assertForwardVersion, buildManifest, verifySource, writeReleaseNotes } from './publication.mjs';

const commit = 'a'.repeat(40);
const workflow = {
  conclusion: 'success', status: 'completed', event: 'push',
  path: '.github/workflows/android-release.yml',
  head_repository: { full_name: SOURCE_REPO }, head_sha: commit
};

test('source verification binds successful CI, tag draft, and clean local commit', () => {
  const input = { workflow, commit, localCommit: commit, localDirty: '', sourceRelease: { isDraft: true, tagName: 'v1.2.3' }, tag: 'v1.2.3' };
  assert.doesNotThrow(() => verifySource(input));
  assert.throws(() => verifySource({ ...input, localDirty: ' M publish.mjs' }), /clean worktree/);
  assert.throws(() => verifySource({ ...input, sourceRelease: { isDraft: false, tagName: 'v1.2.3' } }), /draft/);
  assert.throws(() => verifySource({ ...input, workflow: { ...workflow, head_sha: 'b'.repeat(40) } }), /CI head/);
});

function artifact(flavor) {
  return {
    flavor,
    packageName: `com.dirtyredz.householdremote.${flavor}`,
    versionCode: 12,
    versionName: '1.2.3',
    sha256: 'b'.repeat(64),
    size: 123,
    url: `https://github.com/${SOURCE_REPO}/releases/download/v1.2.3/household-${flavor}.apk`
  };
}

test('manifest construction requires exact signed flavor metadata', () => {
  const artifacts = flavors.map(artifact);
  assert.deepEqual(buildManifest(artifacts), { schema: 1, artifacts });
  assert.throws(() => buildManifest([artifact('remote')]), /exactly one/);
  assert.throws(() => buildManifest([artifact('remote'), artifact('remote')]), /exactly one/);
  assert.throws(() => buildManifest([artifact('remote'), { ...artifact('owner'), url: 'https://example.test/owner.apk' }]), /URL/);
  assert.throws(() => buildManifest([artifact('remote'), { ...artifact('owner'), versionCode: 13 }]), /versions differ/);
});

test('forward version check rejects equal or older version codes', () => {
  assert.doesNotThrow(() => assertForwardVersion(12, { artifacts: [{ versionCode: 11 }, { versionCode: 11 }] }));
  assert.throws(() => assertForwardVersion(12, { artifacts: [{ versionCode: 12 }, { versionCode: 11 }] }), /non-forward/);
  assert.throws(() => assertForwardVersion(12, { artifacts: [{ versionCode: 13 }, { versionCode: 11 }] }), /non-forward/);
});

test('the per-version statement is in the notes set before publication, and is required', () => {
  const root = fileURLToPath(new URL('../../../', import.meta.url));
  mkdirSync(join(root, '.tmp'), { recursive: true });
  const work = mkdtempSync(join(root, '.tmp/notes-'));
  try {
    const path = join(work, 'notes.md');
    const notes = writeReleaseNotes({ root, tag: 'v0.2.11', commit, path });
    const calls = [];
    let sent = '';
    const gh = args => {
      calls.push(args);
      if (args.includes('--notes-file')) sent = readFileSync(args[args.indexOf('--notes-file') + 1], 'utf8');
    };
    publishDraft({ gh, repo: SOURCE_REPO, tag: 'v0.2.11', release: { isDraft: true, tagName: 'v0.2.11', assets: [] },
      unsignedNames: [], names: [], signedPath: name => name, checkedPath: 'checked', notes, verify: () => {} });
    assert.match(sent, /Real-phone TV discovery has not been verified in this release\./);
    assert.ok(calls.findIndex(args => args.includes('--notes-file')) < calls.findIndex(args => args.includes('--draft=false')));
    assert.throws(() => writeReleaseNotes({ root, tag: 'v0.0.0', commit, path }), /Missing release notes file/);
  } finally { rmSync(work, { recursive: true, force: true }); }
});

test('attended signing reads nothing on the wrong HEAD and explains a failed read', { skip: process.platform !== 'win32' }, () => {
  const root = fileURLToPath(new URL('../../../', import.meta.url));
  mkdirSync(join(root, '.tmp'), { recursive: true });
  const work = mkdtempSync(join(root, '.tmp/attended-test-'));
  try {
    const repo = join(work, 'repo'); const stubs = join(work, 'stubs'); const calls = join(work, 'stub-calls.log');
    mkdirSync(stubs);
    for (const file of ['scripts/release/sign-and-publish.ps1', 'scripts/owner/owner-run.ps1']) {
      mkdirSync(dirname(join(repo, file)), { recursive: true });
      copyFileSync(join(root, file), join(repo, file));
    }
    writeFileSync(join(repo, '.gitignore'), '.tmp/\n');
    for (const tool of ['gh', 'node', 'keytool', 'jarsigner']) writeFileSync(join(stubs, `${tool}.cmd`), '@exit /b 1\r\n');
    writeFileSync(join(stubs, 'op.cmd'), `@echo off\r\necho %1>>"${calls}"\r\nexit /b 1\r\n`);
    // A minimal environment: only the stubs, git and Windows are reachable, so no real signing tool can run.
    const windows = process.env.SystemRoot;
    const system = join(windows, 'System32');
    const gitDir = dirname(execFileSync('where.exe', ['git'], { encoding: 'utf8' }).split(/\r?\n/)[0]);
    const environment = { SystemRoot: windows, PATH: [stubs, gitDir, system].join(';'), PATHEXT: '.EXE;.CMD', TEMP: work, TMP: work, LOCALAPPDATA: work };
    const git = (...args) => execFileSync('git', ['-C', repo, '-c', 'user.name=test', '-c', 'user.email=test@example.test', '-c', 'core.hooksPath=none', ...args], { stdio: 'pipe' });
    const sign = () => spawnSync(join(system, 'WindowsPowerShell/v1.0/powershell.exe'), ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File',
      join(repo, 'scripts/release/sign-and-publish.ps1'), '-Tag', 'v1.2.3', '-RunId', '1', '-KeyDocument', 'stub', '-PasswordReference', 'stub'], { env: environment, encoding: 'utf8' });
    git('init', '-q'); git('add', '.'); git('commit', '-qm', 'release'); git('tag', 'v1.2.3'); git('commit', '-qm', 'later', '--allow-empty');

    const wrongHead = sign();
    assert.equal(wrongHead.status, 1);
    assert.match(wrongHead.stdout, /HEAD is not the v1\.2\.3 commit/);
    assert.equal(existsSync(calls), false);

    git('checkout', '-q', 'v1.2.3');
    const failedRead = sign();
    assert.equal(failedRead.status, 1);
    assert.match(failedRead.stdout, /approval may have timed out/);
    assert.doesNotMatch(failedRead.stdout, /null-valued/);
    assert.equal(readFileSync(calls, 'utf8').trim(), 'read');
  } finally { rmSync(work, { recursive: true, force: true }); }
});

test('a publisher killed inside a tool call leaves that call as the last console line', async () => {
  const root = fileURLToPath(new URL('../../../', import.meta.url));
  mkdirSync(join(root, '.tmp'), { recursive: true });
  const work = mkdtempSync(join(root, '.tmp/trace-test-'));
  try {
    const repo = join(work, 'repo'); const sdk = join(work, 'sdk/build-tools/35.0.0');
    for (const file of ['tools/script-run/script-run.mjs', ...['publish', 'android-tools', 'contract', 'draft', 'publication'].map(name => `src/android/releases/${name}.mjs`)]) {
      mkdirSync(dirname(join(repo, file)), { recursive: true });
      copyFileSync(join(root, file), join(repo, file));
    }
    writeFileSync(join(repo, 'package.json'), '{}');
    writeFileSync(join(repo, 'src/android/releases/signing-certificate.json'), JSON.stringify({ certificateSha256: 'a'.repeat(64) }));
    mkdirSync(join(sdk, 'lib'), { recursive: true });
    for (const tool of ['aapt', 'aapt.exe', 'zipalign', 'zipalign.exe', 'lib/apksigner.jar']) writeFileSync(join(sdk, tool), '');
    // Stubs every tool: the first call returns, the second never does. No real tool, network or key is touched.
    const stub = join(work, 'stub.cjs');
    writeFileSync(stub, `let calls = 0;
      require('node:child_process').spawnSync = () => {
        if (++calls === 1) return { status: 0, signal: null, stdout: '{}', stderr: '' };
        require('node:fs').writeSync(2, 'blocked');
        Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 60000);
      };
      require('node:module').syncBuiltinESMExports();`);
    const child = spawn(process.execPath, ['--require', stub, join(repo, 'src/android/releases/publish.mjs'), 'v1.2.3', '1'],
      { env: { ...process.env, ANDROID_HOME: join(work, 'sdk'), HOUSEHOLD_KEY_FILE: 'fake-key-path', HOUSEHOLD_SIGN_PASSWORD: 'fake-password' } });
    let output = '';
    child.stdout.on('data', data => { output += data; });
    child.stderr.on('data', data => { if (String(data).includes('blocked')) child.kill('SIGKILL'); });
    await once(child, 'close');
    const lines = output.trim().split(/\r?\n/).filter(line => line.startsWith('tool '));
    assert.equal(lines.length, 3, output);
    assert.equal(lines[0], 'tool begin: gh api');
    assert.match(lines[1], /^tool end: gh api elapsedMs=\d+ status=0 signal=none error=none$/);
    assert.equal(lines[2], 'tool begin: gh api');
    assert.ok(output.trimEnd().endsWith(lines[2]), output);
  } finally { rmSync(work, { recursive: true, force: true }); }
});
