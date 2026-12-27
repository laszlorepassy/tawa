// Sound and notifications, and window.proba.state, from which the tests read what happened.
(() => {
  const state = { gongs: 0, gongPeak: 0, notification: 'none' };
  const fail = (error) => { state.error = String(error?.message ?? error); };
  addEventListener('error', (e) => fail(e.error ?? e.message));
  addEventListener('unhandledrejection', (e) => fail(e.reason));

  let audio, analyser, sound;

  async function gong() {
    try {
      // Made at the first press: before that the browser does not let the page play anything.
      if (!audio) {
        audio = new AudioContext();
        analyser = audio.createAnalyser();
        analyser.connect(audio.destination);
      }
      await audio.resume();
      sound ??= fetch('gong.wav').then((r) => r.arrayBuffer()).then((b) => audio.decodeAudioData(b));
      const source = audio.createBufferSource();
      source.buffer = await sound;
      source.connect(analyser);
      source.start();
      state.gongs++;
      const samples = new Float32Array(analyser.fftSize);
      const measure = setInterval(() => {
        analyser.getFloatTimeDomainData(samples);
        state.gongPeak = Math.max(state.gongPeak, ...samples.map(Math.abs));
      }, 20);
      source.onended = () => clearInterval(measure);
    } catch (error) { fail(error); }
  }

  async function notifyIn(seconds) {
    try {
      // Asked right at the press: Firefox and Safari allow it only then.
      const permission = await Notification.requestPermission();
      state.notification = permission;
      if (permission !== 'granted') return;
      await navigator.serviceWorker.register('sw.js');
      const worker = await navigator.serviceWorker.ready;
      setTimeout(async () => {
        try {
          await worker.showNotification('Tawa próba', { body: 'Itt az ideje a gyakorlásnak.', tag: 'proba' });
          state.notification = `shown:${(await worker.getNotifications({ tag: 'proba' })).length}`;
        } catch (error) { fail(error); }
      }, seconds * 1000);
    } catch (error) { fail(error); }
  }

  window.proba = { state, gong, notifyIn, report: (name, json) => { state[name] = JSON.parse(json); } };
})();
