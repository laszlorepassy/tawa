@file:OptIn(ExperimentalWasmJsInterop::class)

package hu.repassylaszlo.tawa.web

import hu.repassylaszlo.tawa.reminding.GongSound
import hu.repassylaszlo.tawa.reminding.SoundPreview
import kotlin.js.ExperimentalWasmJsInterop

/**
 * The gong of the sitting, from the same recordings as the other apps (copied in by the build). The browser lets a
 * sound play only after a tap or a key press, so the first one enables it; until then, and where the browser has no
 * Web Audio, the gong stays silent and nothing fails.
 */
class BrowserGong : SoundPreview {
    init {
        installGong()
    }

    override fun play(sound: GongSound) = playGong("${sound.file}.wav")

    override fun stop() = stopGong()
}

/** Once per page: the shared player, and the taps that enable it. */
private fun installGong(): Unit = js(
    """(() => {
        if (window.tawaGong) return;
        const gong = {
            context: null,
            buffers: new Map(),
            current: null,
            turn: 0,
            audio() {
                if (!this.context) {
                    const AudioContextClass = window.AudioContext || window.webkitAudioContext;
                    if (!AudioContextClass) return null;
                    try { this.context = new AudioContextClass(); } catch (e) { return null; }
                }
                return this.context;
            },
            unlock() {
                const ctx = this.audio();
                if (ctx && ctx.state !== 'running') ctx.resume().catch(() => {});
            },
            load(file) {
                if (!this.buffers.has(file)) {
                    const ctx = this.audio();
                    const loaded = fetch(file)
                        .then(response => response.arrayBuffer())
                        .then(bytes => ctx.decodeAudioData(bytes));
                    loaded.catch(() => this.buffers.delete(file));
                    this.buffers.set(file, loaded);
                }
                return this.buffers.get(file);
            },
            play(file) {
                this.stop();
                const ctx = this.audio();
                if (!ctx) return;
                const turn = this.turn;
                const asked = Date.now();
                const start = buffer => {
                    const source = ctx.createBufferSource();
                    source.buffer = buffer;
                    source.connect(ctx.destination);
                    source.onended = () => { if (this.current === source) this.current = null; };
                    this.current = source;
                    source.start();
                };
                // The context may still be suspended when the sound is asked for (a preview, a sitting's signal): it is
                // resumed here too. A sound that comes only after a later tap is dropped: it would be late.
                this.unlock();
                this.load(file).then(buffer => {
                    // Silent unless the browser lets the sound on; a newer sound or a stop cancels it.
                    if (turn !== this.turn) return;
                    if (ctx.state === 'running') return start(buffer);
                    ctx.resume().then(() => {
                        if (turn === this.turn && Date.now() - asked < 3000) start(buffer);
                    }).catch(() => {});
                }).catch(() => {});
            },
            stop() {
                this.turn++;
                if (this.current) {
                    try { this.current.stop(); } catch (e) { /* already stopped */ }
                    this.current = null;
                }
            },
        };
        for (const type of ['pointerdown', 'keydown']) {
            document.addEventListener(type, () => gong.unlock(), { capture: true, passive: true });
        }
        window.tawaGong = gong;
    })()""",
)

private fun playGong(file: String): Unit = js("window.tawaGong.play(file)")

private fun stopGong(): Unit = js("window.tawaGong.stop()")
