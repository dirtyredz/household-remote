import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { test } from 'node:test';
import { guardAdb, verifyGuest } from './guest.mjs';

test('no adb call once the emulator process has exited', async () => {
  const child = spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)'], { stdio: 'ignore' });
  await once(child, 'spawn');
  const calls = [];
  const adb = guardAdb(() => child, (...args) => calls.push(args));
  adb('shell', 'true');
  assert.equal(calls.length, 1);

  child.kill();
  // Block without yielding, so the child object has not seen the exit yet.
  Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, 1000);
  assert.equal(child.exitCode ?? child.signalCode, null);
  assert.throws(() => adb('emu', 'kill'), /has exited/);
  await once(child, 'exit');
  assert.throws(() => adb('install', 'app.apk'), /has exited/);
  assert.equal(calls.length, 1);
});

test('a guest with another AVD name is refused', () => {
  verifyGuest(() => 'e2e-1\r\nOK\r\n', 'e2e-1');
  assert.throws(() => verifyGuest(() => 'Pixel\r\nOK\r\n', 'e2e-1'), /not ours/);
});
