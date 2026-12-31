import { describe, expect, it } from 'vitest';
import { UnreadableMessage, codeOf, gunzip, gzip, newSecret, open, parseCode, roomOf, seal} from './cipher';

const text = (s: string) => new TextEncoder().encode(s);

describe('seal and open', () => {
  it('reads back what was sealed, for short and long messages', async () => {
    const secret = newSecret();
    for (const message of [new Uint8Array(0), text('Csendes „reggel” ✓'), new Uint8Array(300_000).fill(7)]) {
      expect(await open(secret, await seal(secret, message))).toEqual(message);
    }
  });

  it('seals the same message differently each time', async () => {
    const secret = newSecret();
    const a = await seal(secret, text('same'));
    const b = await seal(secret, text('same'));
    expect(a).not.toEqual(b);
  });

  it('does not open with another code', async () => {
    const sealed = await seal(newSecret(), text('secret'));
    await expect(open(newSecret(), sealed)).rejects.toBeInstanceOf(UnreadableMessage);
  });

  it('refuses a message that was changed', async () => {
    const secret = newSecret();
    const sealed = await seal(secret, text('a message'));
    const damaged = sealed.slice();
    const at = damaged.length >> 1;
    damaged[at] = (damaged[at] ?? 0) ^ 0x01;
    await expect(open(secret, damaged)).rejects.toBeInstanceOf(UnreadableMessage);
  });

  it('refuses a truncated or too short message', async () => {
    const secret = newSecret();
    const sealed = await seal(secret, text('a message'));
    await expect(open(secret, sealed.slice(0, sealed.length - 1))).rejects.toBeInstanceOf(UnreadableMessage);
    await expect(open(secret, new Uint8Array(10))).rejects.toBeInstanceOf(UnreadableMessage);
  });

  it('gunzip refuses data that is not gzip', async () => {
    await expect(gunzip(text('not gzip at all'))).rejects.toThrow();
  });

  it('gzip and gunzip are inverse', async () => {
    const data = text('ismétlődő '.repeat(100));
    expect(await gunzip(await gzip(data))).toEqual(data);
  });
});

describe('the room and the code', () => {
  it('the room depends on the secret', async () => {
    const secret = newSecret();
    expect(await roomOf(secret)).toBe(await roomOf(secret));
    expect(await roomOf(secret)).not.toBe(await roomOf(newSecret()));
  });

  it('a code reads back as the same secret', () => {
    const secret = newSecret();
    expect(parseCode(codeOf(secret))).toEqual(secret);
    expect(codeOf(secret)).toMatch(/^tawa-sync:1:[A-Za-z0-9_-]{43}$/);
  });

  it('a code broken into lines or with spaces is read', () => {
    const secret = newSecret();
    const code = codeOf(secret);
    expect(parseCode(`  ${code.slice(0, 20)}\n${code.slice(20)}  `)).toEqual(secret);
  });

  it('a code with padding is read', () => {
    const secret = newSecret();
    expect(parseCode(codeOf(secret) + '=')).toEqual(secret);
  });

  it('other texts are not codes', () => {
    const code = codeOf(newSecret());
    expect(parseCode('')).toBeNull();
    expect(parseCode('hello')).toBeNull();
    expect(parseCode(code.replace('tawa-sync:1:', 'tawa-sync:2:'))).toBeNull();
    expect(parseCode(code.slice(0, -1))).toBeNull();
    expect(parseCode(code + 'A')).toBeNull();
    expect(parseCode(code.slice(0, -1) + '+')).toBeNull();
    expect(parseCode(code.slice(0, -1) + '!')).toBeNull();
  });
});
