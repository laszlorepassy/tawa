// The attempts of the direct connections: a device that connects anew gets a new offer, a late answer is left alone, and
// a channel that did not open is offered again a few times.
import { describe, expect, it } from 'vitest';
import { TIMING, type Timing } from './async';
import { DirectLinks } from './direct';
import type { RtcMessage, SyncMessage } from './message';
import { FakeRtcNetwork } from './testing/fake-rtc';

const pause = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** The lower device of a pair, which offers; what it sends through the relay is kept. */
const offerer = (timing: Partial<Timing> = {}, network = new FakeRtcNetwork({ neverOpens: true })) => {
  const sent: RtcMessage[] = [];
  const failed: string[] = [];
  const links = new DirectLinks({
    rtc: network.factory,
    device: 'a',
    secret: new Uint8Array(32),
    timing: { ...TIMING, openLimit: 10_000, iceLimit: 10, retryDirect: 10_000, ...timing },
    log: { add: (kind: string) => void (kind === 'DIRECT_FAILED' && failed.push(kind)) } as never,
    opened: { send: async (m: SyncMessage) => void sent.push(m as RtcMessage), events: { send: () => {} } } as never,
  });
  const offers = () => sent.filter((m) => m.kind === 'offer');
  const ready = (attempt?: string) => links.onRelay({ type: 'rtc', from: 'b', kind: 'ready', attempt });
  return { links, sent, failed, offers, ready };
};

describe('the attempts of a direct connection', () => {
  it('offers anew to a device that has connected again, not to the same one twice', async () => {
    const a = offerer();
    await a.ready('one');
    await a.ready('one');
    expect(a.offers()).toHaveLength(1);
    await a.ready('two');
    expect(a.offers()).toHaveLength(2);
    expect(a.offers()[0]?.attempt).not.toBe(a.offers()[1]?.attempt);
    a.links.close();
  });

  it('keeps to one offer with a version that names no attempt', async () => {
    const a = offerer();
    await a.ready();
    await a.ready();
    expect(a.offers()).toHaveLength(1);
    a.links.close();
  });

  it('leaves the answer to a replaced offer alone', async () => {
    const a = offerer();
    await a.ready('one');
    const stale = a.offers()[0]?.attempt;
    await a.ready('two');
    await a.links.onRelay({ type: 'rtc', from: 'b', kind: 'answer', to: 'a', sdp: 'answer:nobody', attempt: stale });
    expect(a.failed).toHaveLength(0);
    a.links.close();
  });

  it('offers a channel that did not open twice more, then leaves it', async () => {
    const a = offerer({ openLimit: 20, retryDirect: 5 });
    await a.ready('one');
    await pause(200);
    expect(a.offers()).toHaveLength(3);
    expect(a.failed).toHaveLength(3);
    a.links.close();
  });

  it('offers nothing more once closed', async () => {
    const a = offerer({ openLimit: 20, retryDirect: 30 });
    await a.ready('one');
    await pause(30);
    a.links.close();
    await pause(80);
    expect(a.offers()).toHaveLength(1);
  });
});
