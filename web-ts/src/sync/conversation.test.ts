import { describe, expect, it } from 'vitest';
import { Channel, TIMING } from './async';
import { Conversation, type ConversationDeps } from './conversation';
import type { PairingStore } from './pairing-store';
import type { RelayConnection, SyncEvent } from './relay';
import type { SyncLog } from './sync-log';
import type { SyncTables } from './sync-tables';

/** The connection to a relay that answers as the test says: what it says is delivered by hand, and what is sent is kept. */
const relayConnection = () => {
  const events = new Channel<SyncEvent>();
  const sent: { message: { type: string }; kept: boolean }[] = [];
  const opened = {
    events,
    signal: new AbortController().signal,
    understand: async () => null,
    send: async (message: { type: string }, kept = false) => {
      sent.push({ message, kept });
    },
  } as unknown as RelayConnection;
  return { events, opened, sent, statesSent: () => sent.filter((s) => s.message.type === 'state') };
};

/** A device whose code is taken (confirmed), with something to tell: its state is not empty. */
const conversationWith = (opened: RelayConnection) => {
  const deps = {
    opened,
    device: 'device-a',
    tables: {
      read: async () => new Map(),
      receive: async (theirs: Map<string, unknown>) => theirs,
    } as unknown as SyncTables,
    pairings: {
      get: () => ({ code: 'code', device: 'device-a', isConfirmed: true }),
      save: () => {},
    } as unknown as PairingStore,
    status: () => 'WAITING',
    setStatus: () => {},
    log: { add: () => {} } as unknown as SyncLog,
    join: async () => {},
    // Short waits, so that the test does not wait for the relay as the app does.
    timing: { ...TIMING, peerWait: 30, answerWait: 30 },
  } as unknown as ConversationDeps;
  return new Conversation(deps);
};

describe('an exchange with a relay that is slow to say who is here', () => {
  it('tells nothing before the relay has said who is here, so that what it kept is not written over', async () => {
    const relay = relayConnection();
    const conversation = conversationWith(relay.opened);
    // The relay's "here" comes after the exchange has stopped waiting for it.
    const late = setTimeout(() => relay.events.send({ type: 'peerHere' }), 300);
    try {
      await conversation.exchangeOnce();
      expect(conversation.isJoined).toBe(false);
      expect(relay.statesSent()).toEqual([]);
    } finally {
      clearTimeout(late);
    }
  });

  it('still tells the relay once it has said who is here in time', async () => {
    const relay = relayConnection();
    const conversation = conversationWith(relay.opened);
    setTimeout(() => relay.events.send({ type: 'peerHere' }), 0);
    await conversation.exchangeOnce();
    expect(conversation.isJoined).toBe(true);
    expect(relay.statesSent().length).toBeGreaterThan(0);
  });
});
