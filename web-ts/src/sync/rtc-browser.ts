// The browser's WebRTC, as rtc.ts describes it. No ICE servers: the candidates are those of this network only, so no
// service outside the devices is used. Where the browser has no RTCPeerConnection there is no factory (`null`).
import { type RtcChannel, type RtcFactory, type RtcPeer, type RtcStat, checksOf } from './rtc';

const wrapChannel = (channel: RTCDataChannel): RtcChannel => {
  channel.binaryType = 'arraybuffer';
  const wrapped: RtcChannel = {
    onopen: null,
    onclose: null,
    onmessage: null,
    send: (data) => channel.send(data),
    close: () => channel.close(),
  };
  channel.onopen = () => wrapped.onopen?.();
  channel.onclose = () => wrapped.onclose?.();
  channel.onmessage = (event: MessageEvent<unknown>) => {
    if (event.data instanceof ArrayBuffer) wrapped.onmessage?.(new Uint8Array(event.data));
  };
  return wrapped;
};

/** The browser, and what it says of the access to the local network: both may stop a direct connection. */
const browserTold = async (): Promise<string> => {
  const version = navigator.userAgent.match(/(Edg|Chrome|Firefox)\/\d+/g)?.at(-1) ?? 'unknown';
  const access = await navigator.permissions
    ?.query({ name: 'local-network-access' as PermissionName })
    .then((status) => status.state)
    .catch(() => 'unknown');
  return `browser: ${version}; local network: ${access ?? 'unknown'}`;
};

const wrapPeer = (pc: RTCPeerConnection): RtcPeer => {
  const peer: RtcPeer = {
    onchannel: null,
    createChannel: () => wrapChannel(pc.createDataChannel('tawa', { ordered: true })),
    offer: async () => {
      await pc.setLocalDescription(await pc.createOffer());
    },
    answer: async (offer) => {
      await pc.setRemoteDescription({ type: 'offer', sdp: offer });
      await pc.setLocalDescription(await pc.createAnswer());
    },
    accept: (answer) => pc.setRemoteDescription({ type: 'answer', sdp: answer }),
    gathered: () =>
      new Promise<void>((resolve) => {
        const done = () => {
          if (pc.iceGatheringState !== 'complete') return;
          pc.removeEventListener('icegatheringstatechange', done);
          resolve();
        };
        done();
        pc.addEventListener('icegatheringstatechange', done);
      }),
    localSdp: () => pc.localDescription?.sdp ?? '',
    remoteSdp: () => pc.remoteDescription?.sdp ?? '',
    state: () => pc.iceConnectionState,
    checks: async () => {
      const stats: RtcStat[] = [];
      (await pc.getStats()).forEach((stat) => stats.push(stat as RtcStat));
      return `${checksOf(stats)}; ${await browserTold()}`;
    },
    close: () => pc.close(),
  };
  pc.ondatachannel = (event) => peer.onchannel?.(wrapChannel(event.channel));
  return peer;
};

/** The factory of the browser, or `null` where it has no WebRTC. */
export const browserRtc = (): RtcFactory | null =>
  typeof RTCPeerConnection === 'function' ? () => wrapPeer(new RTCPeerConnection({ iceServers: [] })) : null;
