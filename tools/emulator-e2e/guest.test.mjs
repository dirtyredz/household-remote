import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { once } from 'node:events';
import { test } from 'node:test';
import { guardAdb, verifyGuest, verifyWifiRoute } from './guest.mjs';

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

test('the remote channel must leave from the wlan0 address', () => {
  const guest = (...sources) => (command) => (command.startsWith('ip ')
    ? '16: wlan0    inet 10.0.2.16/24 brd 10.0.2.255 scope global wlan0'
    : sources.map((source) => `tcp6  0  0 ::ffff:${source}:52750  ::ffff:10.0.2.2:8002  ESTABLISHED`).join('\n'));
  verifyWifiRoute(guest('10.0.2.16'));
  assert.throws(() => verifyWifiRoute(guest('10.0.2.15')), /not on wlan0/);
  assert.throws(() => verifyWifiRoute(guest('10.0.2.16', '10.0.2.15')), /not on wlan0/);
  assert.throws(() => verifyWifiRoute(guest()), /no connection/);
});
