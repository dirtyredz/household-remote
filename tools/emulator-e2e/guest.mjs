// Guards for talking to the guest behind a fixed emulator serial: once our emulator process is gone,
// another emulator can take that serial, so nothing more may be sent to it.

/** Asks the OS, not only the child object: its exit fields lag during back-to-back synchronous calls. */
export function alive(child) {
  if (child?.pid === undefined || child.exitCode !== null || child.signalCode !== null) return false;
  try {
    process.kill(child.pid, 0);
    return true;
  } catch {
    return false;
  }
}

/** Wraps [exec] so it runs only while the process returned by [child] is alive. */
export const guardAdb = (child, exec) => (...args) => {
  if (!alive(child())) throw new Error('our emulator has exited; sending nothing to its serial');
  return exec(...args);
};

/** Throws unless the guest behind the serial reports this run's AVD name. */
export function verifyGuest(adb, avdName) {
  const name = adb('emu', 'avd', 'name').split(/\r?\n/)[0].trim();
  if (name !== avdName) throw new Error(`the guest is AVD "${name}", not ours (${avdName})`);
}

/** Throws unless the guest reaches the fake TV's remote channel from its wlan0 address only. */
export function verifyWifiRoute(shell) {
  const wifi = shell('ip -4 -o addr show wlan0').match(/inet ([\d.]+)\//)?.[1];
  const sources = [...shell('netstat -tn').matchAll(/([\d.]+):\d+\s+(?:::ffff:)?10\.0\.2\.2:8002\s+ESTABLISHED/g)]
    .map((found) => found[1]);
  if (!wifi || !sources.length || sources.some((source) => source !== wifi)) {
    throw new Error(`remote channel not on wlan0 (${wifi ?? 'no address'}): from ${sources.join(', ') || 'no connection'}`);
  }
}
