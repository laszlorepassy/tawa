// Port of SyncCipher.kt and Gzip.kt. The wire format must match the released apps:
// the secret is 32 random bytes; the AES-256-GCM key and the room come from HMAC-SHA256 of the secret;
// a sealed message is nonce (12 bytes) || ciphertext || tag (16 bytes); the plaintext is gzip.

/** Bytes whose buffer is an ArrayBuffer, as the Web Crypto API wants. */
export type Bytes = Uint8Array<ArrayBuffer>;

const SECRET_BYTES = 32;
const NONCE_BYTES = 12;
const TAG_BYTES = 16;
const CODE_PREFIX = 'tawa-sync:1:';

/** Raised when a message is not made with this secret, or is damaged. Nothing of it is taken over then. */
export class UnreadableMessage extends Error {
  constructor(cause?: unknown) {
    super('The message cannot be read with this code', { cause });
    this.name = 'UnreadableMessage';
  }
}

export const newSecret = (): Bytes => crypto.getRandomValues(new Uint8Array(SECRET_BYTES));

export const toHex = (bytes: ArrayBuffer | Bytes): string =>
  Array.from(new Uint8Array(bytes), (b) => b.toString(16).padStart(2, '0')).join('');

const toBase64Url = (bytes: Bytes): string =>
  btoa(String.fromCharCode(...bytes)).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '');

/** The text of the QR code. */
export const codeOf = (secret: Bytes): string => CODE_PREFIX + toBase64Url(secret);

/** `null` if [text] is not the text of a Tawa QR code. A mail or a chat may have broken it into lines. */
export const parseCode = (text: string): Bytes | null => {
  const code = text.replace(/\s/g, '');
  if (!code.startsWith(CODE_PREFIX)) return null;
  const body = code.slice(CODE_PREFIX.length).replace(/=+$/, '');
  if (!/^[A-Za-z0-9_-]*$/.test(body) || body.length % 4 === 1) return null;
  const std = body.replace(/-/g, '+').replace(/_/g, '/');
  const bytes = Uint8Array.from(atob(std + '='.repeat((4 - (std.length % 4)) % 4)), (c) => c.charCodeAt(0));
  return bytes.length === SECRET_BYTES ? bytes : null;
};

const derive = async (secret: Bytes, purpose: string): Promise<Bytes> => {
  const key = await crypto.subtle.importKey('raw', secret, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
  return new Uint8Array(await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(`tawa-sync ${purpose}`)));
};

/** Where the devices meet on the relay, which cannot work the secret out from it. */
export const roomOf = async (secret: Bytes): Promise<string> => toHex(await derive(secret, 'room'));

const aesKey = async (secret: Bytes): Promise<CryptoKey> =>
  crypto.subtle.importKey('raw', await derive(secret, 'key'), 'AES-GCM', false, ['encrypt', 'decrypt']);

const pipe = async (bytes: Bytes, stream: TransformStream<BufferSource, Uint8Array>): Promise<Bytes> =>
  new Uint8Array(await new Response(new Blob([bytes]).stream().pipeThrough(stream)).arrayBuffer());

/** gzip, as the browser packs it. */
export const gzip = (bytes: Bytes): Promise<Bytes> => pipe(bytes, new CompressionStream('gzip'));

/** Unpacks gzip; throws if it is damaged. */
export const gunzip = (bytes: Bytes): Promise<Bytes> => pipe(bytes, new DecompressionStream('gzip'));

/** Encrypts [message], so that the relay can neither read nor change it. */
export const seal = async (secret: Bytes, message: Bytes): Promise<Bytes> => {
  const packed = await gzip(message);
  const nonce = crypto.getRandomValues(new Uint8Array(NONCE_BYTES));
  const key = await aesKey(secret);
  const body = new Uint8Array(
    await crypto.subtle.encrypt({ name: 'AES-GCM', iv: nonce, tagLength: TAG_BYTES * 8 }, key, packed),
  );
  const out = new Uint8Array(NONCE_BYTES + body.length);
  out.set(nonce);
  out.set(body, NONCE_BYTES);
  return out;
};

/** Throws [UnreadableMessage] if [sealed] was not made with this secret, or is damaged. */
export const open = async (secret: Bytes, sealed: Bytes): Promise<Bytes> => {
  let packed: Bytes;
  try {
    if (sealed.length < NONCE_BYTES + TAG_BYTES) throw new Error('too short');
    const key = await aesKey(secret);
    const iv = sealed.slice(0, NONCE_BYTES);
    packed = new Uint8Array(
      await crypto.subtle.decrypt({ name: 'AES-GCM', iv, tagLength: TAG_BYTES * 8 }, key, sealed.slice(NONCE_BYTES)),
    );
  } catch (failure) {
    throw new UnreadableMessage(failure);
  }
  try {
    return await gunzip(packed);
  } catch (failure) {
    throw new UnreadableMessage(failure);
  }
};
