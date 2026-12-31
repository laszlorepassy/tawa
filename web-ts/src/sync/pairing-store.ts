// Port of PairingStore.kt: the devices this one is in sync with, known by the secret they share. Not confirmed while the
// code only waits for the first of them. The device is the name of this one among them, new each time it joins.

export interface Pairing {
  code: string;
  isConfirmed: boolean;
  device: string;
}

/** A new name for this device among those of a code: 32 hex digits, as the relay requires. */
export const newDeviceName = (): string => crypto.randomUUID().replace(/-/g, '');

/** The keys the Kotlin app stores the pairing under. */
export const CODE_KEY = 'sync_code';
export const DEVICE_KEY = 'sync_device';
export const CONFIRMED_KEY = 'sync_confirmed';
/** Set while the changes that went directly to another device are not yet at the relay. */
export const RELAY_BEHIND_KEY = 'sync_relay_behind';

export interface PairingStorage {
  getString(key: string): string | null;
  getBoolean(key: string): boolean | null;
  setString(key: string, value: string | null): void;
  setBoolean(key: string, value: boolean | null): void;
}

export class PairingStore {
  private readonly listeners = new Set<() => void>();

  constructor(private readonly storage: PairingStorage) {}

  get(): Pairing | null {
    const code = this.storage.getString(CODE_KEY);
    const device = this.storage.getString(DEVICE_KEY);
    if (code === null || device === null) return null;
    return { code, device, isConfirmed: this.storage.getBoolean(CONFIRMED_KEY) ?? false };
  }

  save(pairing: Pairing): void {
    this.storage.setString(CODE_KEY, pairing.code);
    this.storage.setString(DEVICE_KEY, pairing.device);
    this.storage.setBoolean(CONFIRMED_KEY, pairing.isConfirmed);
    this.notify();
  }

  clear(): void {
    this.storage.setString(CODE_KEY, null);
    this.storage.setString(DEVICE_KEY, null);
    this.storage.setBoolean(CONFIRMED_KEY, null);
    this.storage.setBoolean(RELAY_BEHIND_KEY, null);
    this.notify();
  }

  /** Whether the relay lacks what was sent directly to the other devices, so that it is written there once. */
  isRelayBehind(): boolean {
    return this.storage.getBoolean(RELAY_BEHIND_KEY) === true;
  }

  setRelayBehind(behind: boolean): void {
    if (this.isRelayBehind() === behind) return;
    this.storage.setBoolean(RELAY_BEHIND_KEY, behind ? true : null);
  }

  /** Forgets a code nobody used. */
  dropUnconfirmed(): void {
    if (this.get()?.isConfirmed === false) this.clear();
  }

  subscribe(listener: () => void): () => void {
    this.listeners.add(listener);
    return () => this.listeners.delete(listener);
  }

  private notify(): void {
    for (const listener of this.listeners) listener();
  }
}
