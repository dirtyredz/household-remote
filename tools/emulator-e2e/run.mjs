// End-to-end connection checks: a headless Android emulator driving the app against fake-tv.mjs.
// Usage: node tools/emulator-e2e/run.mjs --apk <remote debug apk> --sdk <sdk with emulator and image>
//        --work <scratch dir> [--cases all|sleep] [--openssl <path>] [--test-gradle "<command>"] [--gpu <mode>]
// On exit the AVD and TV key/cert this run created in --work are removed; logs stay.
// Only 10.0.2.2 (this host) is ever added as a TV; Discover runs only with Wi-Fi off.
import { execFileSync, spawn, spawnSync } from 'node:child_process';
import { appendFileSync, existsSync, mkdirSync, openSync, rmSync, writeFileSync } from 'node:fs';
import net from 'node:net';
import os from 'node:os';
import path from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { parseArgs } from 'node:util';
import { FakeTv } from './fake-tv.mjs';
import { alive, guardAdb, verifyGuest, verifyWifiRoute } from './guest.mjs';

const { values: args } = parseArgs({
  options: {
    apk: { type: 'string' },
    sdk: { type: 'string' },
    work: { type: 'string' },
    cases: { type: 'string', default: 'all' },
    openssl: { type: 'string', default: 'C:\\Program Files\\Git\\usr\\bin\\openssl.exe' },
    'test-gradle': { type: 'string' },
    gpu: { type: 'string', default: 'swiftshader_indirect' },
  },
});
if (!args.apk || !args.sdk || !args.work) throw new Error('--apk, --sdk and --work are required');

const work = path.resolve(args.work);
mkdirSync(work, { recursive: true });
const logFile = path.join(work, `run-${Date.now()}.log`);
const log = (line) => {
  const text = `${new Date().toISOString()} ${line}`;
  console.log(text);
  appendFileSync(logFile, `${text}\n`);
};

const APP = 'com.dirtyredz.householdremote.remote.debug';
const ACTIVITY = `${APP}/com.dirtyredz.householdremote.ui.MainActivity`;
const SERIAL = 'emulator-5580';
const adbPath = path.join(args.sdk, 'platform-tools', 'adb.exe');
const env = { ...process.env, ANDROID_HOME: args.sdk, ANDROID_SDK_ROOT: args.sdk, ANDROID_AVD_HOME: path.join(work, 'avd') };
// Every guest command goes through here, and only while the emulator we spawned is alive.
const adb = guardAdb(() => emulator, (...rest) =>
  execFileSync(adbPath, ['-s', SERIAL, ...rest], { env, encoding: 'utf8', timeout: 120_000, maxBuffer: 1 << 24 }));
const AVD = `e2e-${process.pid}-${Date.now()}`; // unique per run, read back to verify the guest
const shell = (command) => adb('shell', command);
const scratch = []; // heavy or secret paths inside --work that this run created
const claim = (...files) => scratch.push(...files.filter((file) => !existsSync(file)));

function createAvd() {
  const avd = path.join(env.ANDROID_AVD_HOME, 'e2e.avd');
  const image = ['default', 'google_apis']
    .map((tag) => ({ tag, dir: path.join(args.sdk, 'system-images', 'android-36', tag, 'x86_64') }))
    .find((candidate) => existsSync(candidate.dir));
  if (!image) throw new Error('no android-36 x86_64 system image in the SDK');
  claim(avd, path.join(env.ANDROID_AVD_HOME, `${AVD}.ini`));
  mkdirSync(avd, { recursive: true });
  writeFileSync(path.join(env.ANDROID_AVD_HOME, `${AVD}.ini`), `path=${avd}\ntarget=android-36\n`);
  writeFileSync(path.join(avd, 'config.ini'), [
    'abi.type=x86_64', 'hw.cpu.arch=x86_64', 'hw.cpu.ncore=2', 'hw.ramSize=3072',
    'hw.lcd.width=1080', 'hw.lcd.height=2400', 'hw.lcd.density=420', 'hw.keyboard=yes',
    'disk.dataPartition.size=4G', `tag.id=${image.tag}`,
    `image.sysdir.1=system-images/android-36/${image.tag}/x86_64/`, '',
  ].join('\n'));
}

async function until(what, seconds, probe) {
  const end = Date.now() + seconds * 1000;
  let last;
  while (Date.now() < end) {
    try {
      const found = await probe();
      if (found) return found;
    } catch (error) {
      last = error;
    }
    await sleep(1000);
  }
  throw new Error(`timed out after ${seconds}s waiting for ${what}${last ? `: ${last.message}` : ''}`);
}

/** Every node on screen. A "System UI isn't responding" dialog is answered with Wait first. */
function screen() {
  const nodes = dump();
  const wait = nodes.some((n) => /System UI isn.*responding/.test(n.text)) && nodes.find(match('Wait'));
  if (!wait) return nodes;
  log('System UI is not responding: tapping Wait');
  shell(`input tap ${wait.x} ${wait.y}`);
  return [];
}

function dump() {
  const xml = adb('exec-out', 'uiautomator', 'dump', '/dev/tty');
  return [...xml.matchAll(/<node [^>]*>/g)].map(([node]) => {
    const attribute = (name) => node.match(new RegExp(` ${name}="([^"]*)"`))?.[1] ?? '';
    const [x1, y1, x2, y2] = attribute('bounds').match(/\d+/g).map(Number);
    return { text: attribute('text'), description: attribute('content-desc'), x: (x1 + x2) >> 1, y: (y1 + y2) >> 1 };
  });
}

const match = (label) => (node) => [node.text, node.description].some((value) =>
  label instanceof RegExp ? label.test(value) : value === label);
const visible = (label, seconds = 20) => until(`"${label}"`, seconds, () => screen().find(match(label)));
async function tap(label, seconds) {
  const node = await visible(label, seconds);
  shell(`input tap ${node.x} ${node.y}`);
  await sleep(700);
}

const results = [];
async function check(name, body) {
  log(`CASE ${name}`);
  try {
    const detail = (await body()) ?? '';
    results.push(`PASS ${name} ${detail}`);
  } catch (error) {
    results.push(`FAIL ${name} ${error.message}`);
    try {
      log(`screen: ${screen().flatMap((n) => [n.text, n.description]).filter(Boolean).join(' | ')}`);
    } catch { /* the dump itself may be the failure */ }
  }
  log(results.at(-1));
}

claim(path.join(work, 'tv-key.pem'), path.join(work, 'tv-cert.pem'));
const tv = new FakeTv({ dir: work, openssl: args.openssl, log });

async function reconnected(since, seconds) {
  await until('one new responsive remote channel', seconds,
    async () => tv.connections.length > since && (await tv.responsive(2000)) === 1);
  await visible('Connected', 15);
  verifyWifiRoute(shell);
}

const shows = (label) => (nodes) => nodes.some(match(label));

/** Setup only: taps [label] until [done] holds, so a tap swallowed by the system is sent again. */
async function step(label, done, seconds = 90) {
  const end = Date.now() + seconds * 1000;
  let taps = 0;
  while (Date.now() < end) {
    let node;
    try {
      const nodes = screen();
      if (done(nodes)) return;
      node = nodes.find(match(label));
    } catch { /* the dump can fail while the screen is changing */ }
    if (node) {
      if (taps++) log(`retrying the tap on ${label}`);
      shell(`input tap ${node.x} ${node.y}`);
      await sleep(3000);
    }
    await sleep(1000);
  }
  throw new Error(`setup: tapping ${label} had no effect in ${seconds}s`);
}

async function addAndPair() {
  const address = 'TV LAN IPv4 address';
  await step(/^Selected TV:/, shows(address));
  await until('the typed address', 60, () => {
    const nodes = screen();
    if (shows('10.0.2.2')(nodes)) return true;
    const field = nodes.find(match(address));
    if (field) {
      shell(`input tap ${field.x} ${field.y}`);
      shell(`input keyevent 123 ${'67 '.repeat(20)}`); // clear a partial earlier attempt
      shell('input text 10.0.2.2');
    }
    return false;
  });
  if (shell('dumpsys input_method').includes('mInputShown=true')) shell('input keyevent 4'); // close the soft keyboard
  await sleep(700);
  await step('Add TV', shows(/Fake TV/));
  await until('the sheet to close', 30, () => {
    const nodes = screen();
    if (shows('More options')(nodes) && !shows('Add TV')(nodes)) return true;
    if (shows('Add TV')(nodes)) shell('input keyevent 4');
    return false;
  });
  await step('More options', shows('Pair / re-pair'));
  await step('Pair / re-pair', shows('Pair this TV'));
  await step('Pair this TV', () => tv.connections.length > 0);
  await reconnected(0, 40);
  const before = tv.keys.length;
  await step('Up', () => tv.keys.length > before);
}

async function dropCase(mode) {
  const since = tv.connections.length;
  const keys = tv.keys.length;
  const started = Date.now();
  tv.drop(mode);
  await reconnected(since, 30);
  if (tv.keys.length !== keys) throw new Error('a key was replayed');
  return `(reconnected in ${((tv.connections.at(-1) - started) / 1000).toFixed(1)}s, no replay)`;
}

async function backgroundCase() {
  const since = tv.connections.length;
  const keys = tv.keys.length;
  shell('input keyevent 3');
  await until('the channel to close', 15, () => tv.connected === 0);
  await sleep(45_000);
  if (tv.connections.length !== since) throw new Error('connected while in the background');
  shell(`am start -n ${ACTIVITY}`);
  await reconnected(since, 30);
  if (tv.keys.length !== keys) throw new Error('a key was replayed');
  return '(no attempts in 45s background; reconnected on return)';
}

async function wifiCase() {
  const keys = tv.keys.length;
  shell('svc wifi disable');
  try {
    await visible('No Wi-Fi', 30);
    const since = tv.connections.length;
    await tap('Up');
    await tap(/^Selected TV:/);
    await tap('Discover');
    await visible('Phone not on Wi-Fi', 10);
    // A restart clears the sheet's message, so Add TV has to report the cause itself.
    shell(`am force-stop ${APP}`);
    shell(`am start -n ${ACTIVITY}`);
    await visible('No Wi-Fi', 30);
    await tap(/^Selected TV:/);
    await tap('TV LAN IPv4 address');
    shell('input text 10.0.2.2');
    shell('input keyevent 4');
    await sleep(700);
    await tap('Add TV');
    await visible('Phone not on Wi-Fi', 10);
    shell('input keyevent 4');
    await sleep(40_000);
    if (tv.connections.length !== since) throw new Error('connected while off Wi-Fi');
    shell('svc wifi enable');
    await reconnected(since, 60);
    if (tv.keys.length !== keys) throw new Error('a key was sent or replayed');
    return '(header "No Wi-Fi", Discover and Add TV say "Phone not on Wi-Fi", reconnected)';
  } finally {
    shell('svc wifi enable');
  }
}

// Passive: nothing touches the app during or after the outage, so any build can be measured.
async function sleepCase({ passive }) {
  const keys = tv.keys.length;
  await tv.sleep();
  const asleepAt = Date.now();
  if (!passive) {
    await visible('Reconnecting…', 30);
    await tap('Up'); // one held key: it expires long before the TV returns
    await visible('Unavailable', 90);
  }
  await sleep(Math.max(0, asleepAt + 100_000 - Date.now()));
  const since = tv.connections.length;
  const wokeAt = Date.now();
  await tv.wake();
  const asleep = ((wokeAt - asleepAt) / 1000).toFixed(0);
  try {
    await until('the app to show Connected', 60, () => tv.connections.length > since && screen().some(match('Connected')));
  } catch {
    const header = screen().some(match('Unavailable')) ? 'Unavailable' : 'not Unavailable';
    throw new Error(`asleep ${asleep}s; not Connected within 60s of waking, header ${header}`);
  }
  const took = (Date.now() - wokeAt) / 1000;
  await sleep(3000);
  if (tv.keys.length !== keys) throw new Error('a key was sent or replayed');
  if (took > 40) throw new Error(`Connected after ${took.toFixed(1)}s, over 40s`);
  return `(asleep ${asleep}s; Connected ${took.toFixed(1)}s after waking, no tap, no replay)`;
}

function portFree(port) {
  return new Promise((resolve) => {
    const server = net.createServer()
      .once('error', () => resolve(false))
      .once('listening', () => server.close(() => resolve(true)))
      .listen(port, '127.0.0.1');
  });
}

let emulator; // set the moment it is spawned, so a failed boot is cleaned up too
const running = () => alive(emulator);
let verified = false;

/** Kills the spawned process tree only; the adb server is shared and stays up. */
function killEmulator() {
  if (process.platform === 'win32') spawnSync('taskkill', ['/pid', String(emulator.pid), '/t', '/f'], { stdio: 'ignore' });
  else emulator.kill('SIGKILL');
}

async function boot() {
  createAvd();
  execFileSync(adbPath, ['start-server'], { env, stdio: 'ignore' });
  const devices = execFileSync(adbPath, ['devices'], { env, encoding: 'utf8' });
  if (devices.includes(SERIAL) || !(await portFree(5580)) || !(await portFree(5581))) {
    throw new Error(`${SERIAL} is already in use; refusing to run`);
  }
  const output = openSync(path.join(work, 'emulator.log'), 'a');
  emulator = spawn(path.join(args.sdk, 'emulator', 'emulator.exe'), ['-avd', AVD, '-port', '5580',
    '-no-window', '-no-audio', '-no-boot-anim', '-no-snapshot', '-wipe-data', '-gpu', args.gpu],
  { env, stdio: ['ignore', output, output] });
  emulator.on('error', (error) => log(`emulator failed to start: ${error.message}`));
  if (emulator.pid === undefined) throw new Error('the emulator did not start');
  os.setPriority(emulator.pid, os.constants.priority.PRIORITY_BELOW_NORMAL);
  // Stop probing the serial as soon as our process is gone: a later answer is someone else's.
  await until('the emulator to boot', 600, () => !running() || shell('getprop sys.boot_completed').trim() === '1');
  if (!running()) throw new Error('the emulator exited during boot; see emulator.log');
  verifyGuest(adb, AVD);
  verified = true;
  await until('Wi-Fi to connect', 180, () => shell('cmd wifi status').includes('Wifi is connected to'));
  await sleep(45_000); // first-boot transitions swallow taps
  shell('input keyevent 82');
  await until('the screen to settle', 120, () => screen().length > 0);
}

function removeScratch() {
  for (const file of scratch) {
    try {
      rmSync(file, { recursive: true, force: true, maxRetries: 10, retryDelay: 1000 });
    } catch (error) {
      log(`could not remove ${file}: ${error.message}`);
    }
  }
}

let failed = false;
try {
  await tv.wake();
  await boot();
  log('emulator booted');
  adb('install', '-r', path.resolve(args.apk));
  shell(`am start -n ${ACTIVITY}`);
  await check('connect (add by IP, pair, key)', addAndPair);
  if (args.cases === 'all') {
    await check('graceful drop', () => dropCase('graceful'));
    await check('abrupt drop', () => dropCase('abrupt'));
    await check('background/foreground', backgroundCase);
    await check('Wi-Fi off/on', wifiCase);
  }
  await check('TV asleep over 90s then wakes', () => sleepCase({ passive: args.cases === 'sleep' }));
  log(`keys received by the fake TV: ${tv.keys.join(' ') || 'none'}`);
  if (args['test-gradle']) {
    await check('connected Compose tests', () => {
      if (!running()) throw new Error('our emulator has exited');
      const run = spawnSync(args['test-gradle'], { shell: true, env: { ...env, ANDROID_SERIAL: SERIAL }, encoding: 'utf8', maxBuffer: 1 << 26, timeout: 900_000 });
      writeFileSync(path.join(work, 'compose-tests.log'), `${run.stdout}\n${run.stderr}`);
      if (run.status !== 0) throw new Error(`exit ${run.status}; see compose-tests.log`);
    });
  }
} catch (error) {
  failed = true;
  log(`setup failed: ${error.message}`);
} finally {
  if (running()) {
    try {
      if (verified) adb('emu', 'kill');
      else killEmulator();
    } catch { killEmulator(); }
    await until('the emulator to exit', 60, () => !running()).catch(killEmulator);
    log('emulator stopped');
  }
  await tv.sleep();
  if (!running()) removeScratch();
}
failed ||= results.length === 0 || results.some((line) => line.startsWith('FAIL'));
for (const line of results) log(line);
log(failed ? 'FAILED' : 'OK');
process.exit(failed ? 1 : 0);
