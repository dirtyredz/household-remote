// Guards of run-dir.ps1 and the log export of export-logs.ps1 against a local temp root; never contacts a build host.
import assert from 'node:assert/strict';
import { spawn, spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, symlinkSync, writeFileSync } from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { fileURLToPath } from 'node:url';

const script = fileURLToPath(new URL('./run-dir.ps1', import.meta.url));
const exporter = fileURLToPath(new URL('./export-logs.ps1', import.meta.url));
const quote = (text) => `'${text.replaceAll("'", "''")}'`;

function sandbox(t) {
  const base = mkdtempSync(path.join(os.tmpdir(), 'run-dir-'));
  t.after(() => rmSync(base, { recursive: true, force: true }));
  const root = path.join(base, 'household-remote-ci');
  mkdirSync(root);
  return { base, root };
}

function invoke(root, action, name, extra = '') {
  const command = `. ${quote(script)}; Invoke-RunDir -Action ${action} -Root ${quote(root)} -Name ${quote(name)} ${extra}`;
  const run = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-Command', command], { encoding: 'utf8' });
  return { status: run.status, lines: run.stdout.split(/\r?\n/).filter(Boolean), error: run.stderr.replace(/\r?\n/g, '') };
}

test('refuses reserved, outside and aliased names', { skip: process.platform !== 'win32' }, (t) => {
  const { base, root } = sandbox(t);
  for (const name of ['repos', 'Work', 'cache', 'logs', 'tmp', 'run', 'other']) mkdirSync(path.join(root, name));
  mkdirSync(path.join(base, 'outside'));
  for (const name of ['repos', 'Work', 'cache', 'logs', 'tmp', 'repos.', '..', '.', '..\\outside', 'run\\..', 'run/x', path.join(base, 'outside'), 'REPOS~1', 'missing']) {
    const run = invoke(root, 'Remove', name);
    assert.notEqual(run.status, 0, name);
    assert.ok(!run.lines.includes('REMOVED'), name);
  }
  for (const kept of ['repos', 'Work', 'cache', 'logs', 'tmp', 'run']) assert.ok(existsSync(path.join(root, kept)), kept);
  assert.ok(existsSync(path.join(base, 'outside')));
});

test('removes the run dir only; junctions are not followed', { skip: process.platform !== 'win32' }, (t) => {
  const { base, root } = sandbox(t);
  const target = path.join(base, 'target');
  mkdirSync(target);
  writeFileSync(path.join(target, 'keep.log'), 'keep');
  const dir = path.join(root, 'run');
  mkdirSync(path.join(dir, 'sub'), { recursive: true });
  writeFileSync(path.join(dir, 'sub', 'a b.log'), '0123456789');
  symlinkSync(target, path.join(dir, 'link'), 'junction');
  symlinkSync(target, path.join(root, 'linked-run'), 'junction');

  assert.match(invoke(root, 'Remove', 'linked-run').error, /reparse point/);

  const inspected = invoke(root, 'Inspect', 'run', '-FileLimit 4');
  assert.equal(inspected.status, 0, inspected.error);
  assert.deepEqual(inspected.lines, ['SIZE 10 1', `LOG 10 4 sub\\a%20b.log ${Buffer.from('6789').toString('base64')}`]);

  const removed = invoke(root, 'Remove', 'run');
  assert.deepEqual(removed.lines, ['REMOVED'], removed.error);
  assert.ok(!existsSync(dir));
  assert.ok(existsSync(path.join(target, 'keep.log')));
});

test('refuses a dir a running process references', { skip: process.platform !== 'win32' }, async (t) => {
  const { root } = sandbox(t);
  const dir = path.join(root, 'busy');
  mkdirSync(dir);
  const holder = spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)', `${dir.replaceAll('\\', '/')}/x`], { stdio: 'ignore' });
  t.after(() => holder.kill());
  await new Promise((resolve) => holder.once('spawn', resolve));
  assert.match(invoke(root, 'Remove', 'busy').error, /references it/);
  assert.ok(existsSync(dir));
});

test('a second export of the same run name keeps the first', { skip: process.platform !== 'win32' }, (t) => {
  const { base, root } = sandbox(t);
  const archive = path.join(base, 'archive', 'run');
  mkdirSync(path.join(root, 'run'));
  const contents = ['first\r\n\u0000', 'second'];
  for (const content of contents) {
    writeFileSync(path.join(root, 'run', 'a.log'), content);
    const command = `. ${quote(script)}; . ${quote(exporter)}; Export-RunLogs (Invoke-RunDir -Action Inspect -Root ${quote(root)} -Name run) ${quote(archive)}`;
    const run = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-Command', command], { encoding: 'utf8' });
    assert.equal(run.status, 0, run.stderr);
  }
  const saved = readdirSync(archive).sort().map((dir) => readFileSync(path.join(archive, dir, 'a.log'), 'utf8'));
  assert.deepEqual(saved, contents);
});
