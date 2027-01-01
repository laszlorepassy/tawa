// What the log tells of a direct connection that did not open: the kinds of address offered, never the addresses.
import { describe, expect, it } from 'vitest';
import { candidatesOf, checksOf } from './rtc';

describe('candidatesOf', () => {
  it('counts the plain and the hidden addresses', () => {
    const sdp = [
      'v=0',
      'a=candidate:1 1 udp 2113937151 1f2e3d4c-aaaa.local 51000 typ host',
      'a=candidate:2 1 udp 2113939711 192.168.1.20 51001 typ host',
      'a=candidate:3 1 udp 2113932031 9a8b7c6d-bbbb.local 51002 typ host',
    ].join('\r\n');
    expect(candidatesOf(sdp)).toBe('1 ip, 2 name');
    expect(candidatesOf(sdp)).not.toContain('192.168');
  });

  it('says when there is none', () => {
    expect(candidatesOf('v=0\r\n')).toBe('none');
    expect(candidatesOf('')).toBe('none');
  });
});

describe('checksOf', () => {
  it('adds up the test packets of the candidate pairs only', () => {
    const stats = [
      { type: 'remote-candidate', id: 'r4', protocol: 'udp', address: '192.168.1.20' },
      { type: 'remote-candidate', id: 'r6', protocol: 'udp', address: 'fe80::1' },
      { type: 'candidate-pair', remoteCandidateId: 'r4', requestsSent: 5, responsesReceived: 1, requestsReceived: 2 },
      { type: 'candidate-pair', remoteCandidateId: 'r6', requestsSent: 3 },
      { type: 'transport', requestsSent: 100 },
    ];
    expect(checksOf(stats)).toBe('sent 8, answered 1, received 2 [udp v4 5/1/2, udp v6 3/0/0]');
    expect(checksOf([])).toBe('sent 0, answered 0, received 0');
  });
});
