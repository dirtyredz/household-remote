// Fake Samsung TV for emulator runs: REST :8001 /api/v2/ and the WSS remote channel :8002.
// Loopback only (the emulator reaches it as 10.0.2.2); it never talks to a real TV.
import { execFileSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { existsSync, readFileSync } from 'node:fs';
import http from 'node:http';
import https from 'node:https';
import path from 'node:path';

export class FakeTv {
  /** Every remote-control key frame received, oldest first. */
  keys = [];
  /** Time of every accepted remote-channel connection. */
  connections = [];
  #servers = [];
  #sockets = new Set();
  #channels = new Set();
  #pings = 0;

  constructor({ dir, openssl, log }) {
    this.log = log;
    const key = path.join(dir, 'tv-key.pem');
    const cert = path.join(dir, 'tv-cert.pem');
    if (!existsSync(cert)) {
      execFileSync(openssl, ['req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-days', '2',
        '-subj', '/CN=fake-tv', '-keyout', key, '-out', cert], { stdio: 'ignore' });
    }
    this.tls = { key: readFileSync(key), cert: readFileSync(cert) };
  }

  /** Powers on: both ports accept connections. */
  async wake() {
    if (this.#servers.length) return;
    const rest = http.createServer((request, response) => {
      response.setHeader('content-type', 'application/json');
      response.end(JSON.stringify(request.url.startsWith('/api/v2/applications/')
        ? { running: false }
        : { device: { name: 'Fake TV', modelName: 'FAKE1', wifiMac: '02:00:00:00:00:01' } }));
    });
    const remote = https.createServer(this.tls);
    remote.on('upgrade', (request, socket) => this.#upgrade(request, socket));
    for (const [server, port] of [[rest, 8001], [remote, 8002]]) {
      server.on('connection', (socket) => {
        this.#sockets.add(socket);
        socket.on('close', () => this.#sockets.delete(socket));
      });
      await new Promise((resolve, reject) => {
        server.once('error', reject);
        server.listen(port, '127.0.0.1', resolve);
      });
      this.#servers.push(server);
    }
    this.log('fake TV awake');
  }

  /** Deep sleep: stops listening and resets every connection. */
  async sleep() {
    const closing = this.#servers.splice(0).map((server) => new Promise((resolve) => server.close(resolve)));
    this.drop('abrupt');
    for (const socket of this.#sockets) socket.destroy();
    await Promise.all(closing);
    this.log('fake TV asleep');
  }

  /** Drops the remote channel while the TV stays reachable. */
  drop(mode) {
    for (const channel of this.#channels) {
      if (mode === 'graceful') {
        channel.socket.end(frame(8, Buffer.from([0x03, 0xe8])));
      } else {
        channel.raw.resetAndDestroy();
      }
    }
    this.#channels.clear();
    this.log(`dropped remote channel (${mode})`);
  }

  get connected() {
    return this.#channels.size;
  }

  /** How many remote channels answer a ping in time; a half-open leftover does not. */
  async responsive(timeoutMs) {
    const answers = await Promise.all([...this.#channels].map((channel) => new Promise((resolve) => {
      const id = String(++this.#pings);
      const timer = setTimeout(() => resolve(false), timeoutMs);
      channel.pongs.set(id, () => {
        clearTimeout(timer);
        resolve(true);
      });
      channel.socket.write(frame(9, Buffer.from(id)));
    })));
    return answers.filter(Boolean).length;
  }

  #upgrade(request, socket) {
    const accept = createHash('sha1')
      .update(`${request.headers['sec-websocket-key']}258EAFA5-E914-47DA-95CA-C5AB0DC85B11`)
      .digest('base64');
    socket.write('HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n'
      + `Sec-WebSocket-Accept: ${accept}\r\n\r\n`);
    // The raw TCP socket under this TLS socket, for a real connection reset.
    const raw = [...this.#sockets].find((s) => s.remotePort === socket.remotePort && s.localPort === 8002);
    const channel = { socket, raw, pongs: new Map() };
    this.#channels.add(channel);
    socket.on('close', () => this.#channels.delete(channel));
    socket.on('error', () => this.#channels.delete(channel));
    let pending = Buffer.alloc(0);
    socket.on('data', (data) => {
      pending = Buffer.concat([pending, data]);
      for (let next = parse(pending); next; next = parse(pending)) {
        pending = pending.subarray(next.length);
        if (next.opcode === 9) socket.write(frame(10, next.payload));
        if (next.opcode === 10) channel.pongs.get(next.payload.toString())?.();
        if (next.opcode === 8) socket.end(frame(8, next.payload));
        if (next.opcode === 1) this.#message(next.payload.toString());
      }
    });
    this.connections.push(Date.now());
    this.log('remote channel connected (pairing accepted)');
    socket.write(frame(1, Buffer.from(JSON.stringify({ event: 'ms.channel.connect', data: { token: '12345678' } }))));
  }

  #message(text) {
    const key = JSON.parse(text).params?.DataOfCmd;
    this.keys.push(key);
    this.log(`received ${key}`);
  }
}

/** One unmasked, unfragmented server frame (payloads here are always under 64 KiB). */
function frame(opcode, payload) {
  const head = payload.length < 126
    ? Buffer.from([0x80 | opcode, payload.length])
    : Buffer.from([0x80 | opcode, 126, payload.length >> 8, payload.length & 0xff]);
  return Buffer.concat([head, payload]);
}

/** The first complete masked client frame in [buffer], or null. */
function parse(buffer) {
  if (buffer.length < 2) return null;
  let size = buffer[1] & 0x7f;
  let offset = 2;
  if (size === 126) {
    if (buffer.length < 4) return null;
    size = buffer.readUInt16BE(2);
    offset = 4;
  }
  const length = offset + 4 + size;
  if (buffer.length < length) return null;
  const mask = buffer.subarray(offset, offset + 4);
  const payload = Buffer.from(buffer.subarray(offset + 4, length));
  for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i % 4];
  return { opcode: buffer[0] & 0x0f, payload, length };
}
