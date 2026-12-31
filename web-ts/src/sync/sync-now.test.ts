// "Sync now" while the sync of the page is running: the next exchange starts at once, not at the next check.
import { expect, test } from 'vitest';
import { codeOf, newSecret } from './cipher';
import { newDeviceName } from './pairing-store';
import { createDevice, newClock, TEST_TIMING } from './testing/device';
import { FakeRelay } from './testing/fake-relay';

test('once() during run() starts an exchange at once and tells how it went', async () => {
  const relay = new FakeRelay();
  const name = newDeviceName();
  const device = await createDevice(name, relay, newClock(), { ...TEST_TIMING, checkEvery: 60_000 });
  device.pairings.save({ code: codeOf(newSecret()), device: name, isConfirmed: true });
  const controller = new AbortController();
  const running = device.sync.run(controller.signal);
  await new Promise((resolve) => setTimeout(resolve, 800));
  const reached = () => device.log.entries().filter((e) => e.kind === 'SERVER_REACHED').length;
  const before = reached();

  const first = await device.sync.once();
  expect(first).toBe('DONE');
  expect(reached()).toBe(before + 1);
  // And again, out of the pause that followed.
  expect(await device.sync.once()).toBe('DONE');
  expect(reached()).toBe(before + 2);

  controller.abort();
  await running;
  expect(await device.sync.once()).toBe('DONE');
});
