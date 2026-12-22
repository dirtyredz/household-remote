import test from 'node:test';
import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { join } from 'node:path';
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
