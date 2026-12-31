// What a cancelled block leaves behind: withTimeoutOrNull waits for the block's end, a channel does not give a value to a
// receiver that was cancelled, and a socket that opens after it was given up on is closed at once.
import { afterEach, describe, expect, test, vi } from 'vitest';
import { Channel, cancelled, isCancelled, withTimeoutOrNull } from './async';
import { webSocketTransport } from './app-sync';
import { Relay, type RelayHandlers, type RelayPeer, type RelayTransport } from './relay';
import { TIMING } from './async';

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('withTimeoutOrNull', () => {
  test('after the time is up the block is told to stop, and its end is waited for', async () => {
    let finished = false;
    const result = await withTimeoutOrNull(5, (signal) =>
      new Promise<string>((resolve) => {
        signal.addEventListener('abort', () =>
          setTimeout(() => {
            finished = true;
            resolve('late');
          }, 30),
        );
      }),
    );
    expect(result).toBeNull();
    expect(finished).toBe(true);
  });

  test('a block that ends in time gives its value', async () => {
    expect(await withTimeoutOrNull(1_000, async () => 'in time')).toBe('in time');
  });

  test('a failure that is not a cancellation is thrown', async () => {
    await expect(withTimeoutOrNull(1_000, async () => { throw new Error('broken'); })).rejects.toThrow('broken');
  });
});

describe('Channel after a cancelled receiver', () => {
  test('a receiver that timed out does not take the next value; that value waits for the next receiver', async () => {
    const channel = new Channel<number>();
    expect(await withTimeoutOrNull(5, (signal) => channel.receive(signal))).toBeNull();
    channel.send(7);
    expect(await channel.receive()).toBe(7);
  });

  test('a value goes to the receiver that is still waiting, not to one that was cancelled', async () => {
    const channel = new Channel<number>();
    const controller = new AbortController();
    const cancelledReceiver = channel.receive(controller.signal);
    const waiting = channel.receive();
    controller.abort();
    channel.send(1);
    await expect(cancelledReceiver).rejects.toSatisfy(isCancelled);
    await expect(waiting).resolves.toBe(1);
  });
});

/** A WebSocket stand-in: the test opens it, or not, when it likes. */
class FakeSocket {
  static instances: FakeSocket[] = [];
  binaryType = '';
  sent: unknown[] = [];
  closed: [number, string][] = [];
  onopen: ((event: unknown) => void) | null = null;
  onclose: ((event: unknown) => void) | null = null;
  onmessage: ((event: unknown) => void) | null = null;
  constructor(readonly url: string) {
    FakeSocket.instances.push(this);
  }
  send(data: unknown): void {
    this.sent.push(data);
  }
  close(code = 1000, reason = ''): void {
    this.closed.push([code, reason]);
  }
  open(): void {
    this.onopen?.({});
  }
}

const handlers: RelayHandlers = { text() {}, binary() {}, closed() {} };

describe('the WebSocket of the relay', () => {
  test('a socket that opens after it was given up on is closed at once, and nothing is sent on it', async () => {
    vi.stubGlobal('WebSocket', FakeSocket);
    FakeSocket.instances = [];
    const controller = new AbortController();
    const attempt = webSocketTransport('wss://relay.example/room/x/dev', handlers, controller.signal);
    const [socket] = FakeSocket.instances;
    controller.abort();
    await expect(attempt).rejects.toSatisfy(isCancelled);
    socket!.open();
    expect(socket!.closed).toEqual([[1000, '']]);
    expect(socket!.sent).toEqual([]);
  });

  test('a socket asked for after the abort is not made', async () => {
    vi.stubGlobal('WebSocket', FakeSocket);
    FakeSocket.instances = [];
    const controller = new AbortController();
    controller.abort();
    await expect(webSocketTransport('wss://relay.example/room/x/dev', handlers, controller.signal)).rejects.toSatisfy(isCancelled);
    expect(FakeSocket.instances).toHaveLength(0);
  });

  test('a socket that opens in time is kept open', async () => {
    vi.stubGlobal('WebSocket', FakeSocket);
    FakeSocket.instances = [];
    const attempt = webSocketTransport('wss://relay.example/room/x/dev', handlers, new AbortController().signal);
    FakeSocket.instances[0]!.open();
    const peer = await attempt;
    peer.sendText('keep-alive');
    expect(FakeSocket.instances[0]!.closed).toEqual([]);
    expect(FakeSocket.instances[0]!.sent).toEqual(['keep-alive']);
  });
});

describe('Relay.connect after it was given up on', () => {
  test('a transport that opens late, after the abort, has its peer closed and the connection is cancelled', async () => {
    let letIn!: (peer: RelayPeer) => void;
    const closed: [number, string][] = [];
    const transport: RelayTransport = () => new Promise<RelayPeer>((resolve) => (letIn = resolve));
    const relay = new Relay({ url: 'wss://relay.example' }, transport, TIMING);
    const controller = new AbortController();
    const attempt = relay.connect(new Uint8Array(32), 'dev', async () => 'never', controller.signal);
    await vi.waitFor(() => expect(letIn).toBeDefined());
    controller.abort();
    letIn({ sendText() {}, sendBinary() {}, close: (code, reason) => closed.push([code, reason]) });
    await expect(attempt).rejects.toSatisfy(isCancelled);
    expect(closed).toEqual([[1000, '']]);
  });

  test('cancelled() is recognised as a cancellation', () => {
    expect(isCancelled(cancelled())).toBe(true);
  });
});
