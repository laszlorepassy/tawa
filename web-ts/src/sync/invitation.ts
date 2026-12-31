// Port of Invitation.kt: a device that shows its code to one that is in sync with others. The guest sends the code to
// the device that is there, and leaves once the device has said that it is gone.
import type { Bytes } from './cipher';
import { type Timing, isCancelled, withTimeoutOrNull } from './async';
import { newDeviceName } from './pairing-store';
import { type Relay, RelayConnection, RelayFailure, type SyncEvent } from './relay';
import type { SyncLog } from './sync-log';

const waitFor = async (opened: RelayConnection, type: SyncEvent['type']): Promise<void> => {
  for (;;) {
    const next = await opened.events.receive(opened.signal);
    if (next.type === type) return;
  }
};

/** Whether the device that shows the code of [guest] left to join those with [code]. If not, [log] says why. */
export const invite = async (relay: Relay, guest: Bytes, code: string, log: SyncLog, timing: Timing): Promise<boolean> => {
  try {
    const joined = await withTimeoutOrNull(timing.inviteLimit, (signal) =>
      relay.connect(
        guest,
        newDeviceName(),
        async (opened) => {
          await waitFor(opened, 'peerHere');
          await opened.send({ type: 'invite', code });
          await waitFor(opened, 'peerGone');
          return true;
        },
        signal,
      ),
    );
    if (joined === null) {
      log.add('NO_ANSWER');
      return false;
    }
    return joined;
  } catch (failure) {
    if (isCancelled(failure)) throw failure;
    if (failure instanceof RelayFailure) {
      log.addFailure(failure);
      return false;
    }
    throw failure;
  }
};
