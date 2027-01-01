<p align="center">
  <img src="docs/icon.png" width="128" alt="The icon of Tawa: a golden dorje on dark blue">
</p>

<h1 align="center">Tawa</h1>

<p align="center">
  <strong>A helper for daily meditation: reminders, a sitting timer and a mala counter.</strong><br>
  A web app: it runs in any browser, can be installed, and works offline. Free, open source, without ads or an account.
</p>

<p align="center">
  <strong><a href="https://repassylaszlo.hu/en/tawa/">Website</a></strong>
  · <strong><a href="README.hu.md">Magyarul</a></strong>
  · <a href="#open">Open</a>
  · <a href="docs/guide.md">User guide</a>
  · <a href="#features">Features</a>
  · <a href="#privacy">Privacy</a>
  · <a href="#feedback">Feedback</a>
  · <a href="docs/development.md">For developers</a>
</p>

## Open

**[Install Tawa](https://repassylaszlo.hu/en/tawa/)** with the big green button: nothing to download. It installs from the browser (on an iPhone: *Share*, then *Add to Home Screen*); then it has its own icon and window, works without a network and updates itself.

Coming from the earlier Android, Windows or Linux app? Export your data there, and import it here.

Tawa reminds you at the times you choose, times your sitting with a chime, and keeps a simple record of what you did. It suits short sittings spread through the day, one longer sitting, practices counted in malas, or a set of movements that you only tick off. It was originally made for Dzogchen practitioners, but anyone can use it for meditation, Buddhist or not.

A reminder is an opportunity, not a duty. You set a daily goal that can be lower than the number of reminders, a time you let pass is not counted as a failure, and once the goal is met the rest of that day's reminders stay silent.

## Features

- **Reminders** at your own times, several a day if you like, answered with *Yes*, *No* or *Later*. With the app closed they come by web push, if you turn that on.
- **Sitting timer** from 1 to 180 minutes, with singing bowl sounds, an optional gong during the sitting, and an optional opening prayer and dedication of merit.
- **Mala counter:** count by tapping with daily and total goals, such as for Ngöndro.
- **History** by day, week and month, with charts, notes and Markdown export.
- **Sync** between your devices, encrypted end to end: scan or paste a code once. Devices on the same network send the data directly. No account.
- **Backup** to a file, and a weekly one.
- English and Hungarian, light and dark.

Everything in detail: [**User guide**](docs/guide.md).

## Privacy

- No account, ads or analytics. Your records stay on your device, unless you export or share a file or turn on sync.
- Sync is encrypted end to end: the relay cannot read the records. It keeps the latest state, encrypted, for your other devices. Keep the code to yourself.
- Backup files are not encrypted, and the weekly backup is on from the start.

More in the guide: [privacy](docs/guide.md#privacy).

## Feedback

Found a bug, or have an idea? [Open an issue](https://github.com/laszlorepassy/tawa/issues/new/choose), in English or Hungarian. The app leads there too, from its about page. You need a free GitHub account, and what you write is public, so leave out anything personal.

If you like Tawa, you can [buy me a cookie](https://paypal.me/repassyl) 🍪.

## For developers

TypeScript, Svelte and SQLite in the browser. With Node.js, in `web-ts`: `npm install`, then `npm run dev`. Testing and publishing: [docs/development.md](docs/development.md). The earlier Kotlin apps are on the [`archive` branch](https://github.com/laszlorepassy/tawa/tree/archive).

## Licence

Tawa is free software under the [GNU General Public License](LICENSE), version 3 or later: anyone may use, change and share it, and what is made from it has to stay just as free, with its source code open. [Third-party notices](THIRD_PARTY_NOTICES.md) lists what it is built on. The ring of the timer follows that of [Zazen](https://github.com/tupini07/zazen) by Andrea. What came from Constanza and Zazen stays under the MIT licence.
