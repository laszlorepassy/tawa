<p align="center">
  <img src="docs/icon.png" width="128" alt="The icon of Tawa: a golden dorje on dark blue">
</p>

<h1 align="center">Tawa</h1>

<p align="center">
  <strong>A helper for daily meditation: reminders, a sitting timer and a mala counter.</strong><br>
  One app for every device: phone, tablet and computer, installed from the browser, with no app store. Free, open source, without ads or an account.
</p>

<p align="center">
  <strong><a href="https://repassylaszlo.hu/en/tawa/">Website</a></strong>
  · <strong><a href="README.hu.md">Magyarul</a></strong>
  · <a href="#download">Download</a>
  · <a href="docs/guide.md">User guide</a>
  · <a href="#features">Features</a>
  · <a href="#privacy">Privacy</a>
  · <a href="#feedback">Feedback</a>
  · <a href="docs/development.md">For developers</a>
</p>

## Download

**One app for every device.** No installer file and no app store: open [**tawa.repassylaszlo.hu**](https://tawa.repassylaszlo.hu) and install it from your browser. It gets its own icon and window, works without internet, and updates itself.

<p align="center"><strong><a href="https://tawa.repassylaszlo.hu">▶ Install Tawa</a></strong></p>

| Device | How to install |
| --- | --- |
| **Android** | In Chrome: the *Install* button, or *Install app* in the menu. |
| **iPhone, iPad** | In Safari: *Share*, then *Add to Home Screen*. |
| **Windows, Linux, ChromeOS** | In Chrome or Edge: the *Install* button, or the install icon in the address bar. |
| **Mac** | In Safari: *File*, then *Add to Dock*; in Chrome: the *Install* button. |

Where a browser cannot install apps (desktop Firefox, for example), Tawa runs fully in the browser. Reminders come while the app is open; turn on *Reminders while closed* in the settings to get them while it is closed too, for up to 14 days after you last opened it.

### Moving from the old Android, Windows or Linux app?

Most people use the web version, so we are retiring the others. In the old app: *More › Backup and restore › Export data*. Then install Tawa as above, load the file in it, and uninstall the old app.

<p align="center">
  <img src="docs/screenshots/reminders.png" width="24%" alt="Reminders: today's practices, their times and the progress towards each goal">
  <img src="docs/screenshots/timer.png" width="24%" alt="Timer: a running sitting, with the time left in a ring that empties">
  <img src="docs/screenshots/mantras.png" width="24%" alt="The page of a practice counted in malas: a button that adds a mala, the counter, and in a sentence how many are done">
  <img src="docs/screenshots/statistics.png" width="24%" alt="History: what was done on each day">
</p>
<p align="center"><em>Today's reminders, a running sitting, a practice counted in malas and the daily record, with sample data.</em></p>

Tawa reminds you at the times you choose, times your sitting with a chime, and keeps a simple record of what you did. It suits short sittings spread through the day, one longer sitting, practices counted in malas, or a set of movements that you only tick off. It was originally made for Dzogchen practitioners, but anyone can use it for meditation, Buddhist or not.

**A reminder is an opportunity, not a duty.** You set a daily goal that can be lower than the number of reminders, a time you let pass is not counted as a failure, and once the goal is met the rest of that day's reminders stay silent.

## Features

- **Reminders** at your own times, several a day if you like, answered right on the notification: *Yes*, *No* or *Later*.
- **Sitting timer** from 1 to 180 minutes, with singing bowl sounds, an optional gong during the sitting, and an optional opening prayer and dedication of merit.
- **Mala counter:** count by tapping (or with the volume buttons of a phone), with daily and total goals, such as for Ngöndro.
- **History** by day, week and month, with charts, notes and Markdown export.
- **Sync** between your devices, encrypted end to end: scan or paste a code once. No account.
- **Backup** to a file, and by itself once a week.
- English and Hungarian, light and dark.

Everything in detail: [**User guide**](docs/guide.md).

## Privacy

- No account, ads or analytics. Your records stay on your device, unless you export or share a file or turn on sync.
- Sync is encrypted end to end: the relay cannot read the records. It keeps the latest state, encrypted, for your other devices. Keep the code to yourself.
- The apps ask GitHub whether there is a new version; this can be turned off.
- Backup files are not encrypted, and the weekly backup is on from the start.

More in the guide: [privacy](docs/guide.md#privacy) and [Android permissions](docs/guide.md#android-permissions).

## Feedback

Found a bug, or have an idea? [Open an issue](https://github.com/laszlorepassy/tawa/issues/new/choose), in English or Hungarian. The app leads there too: *About*, *Feedback or bug report*. You need a free GitHub account, and what you write is public, so leave out anything personal.

If you like Tawa, you can [buy me a cookie](https://paypal.me/repassyl) 🍪.

## For developers

Kotlin, Compose Multiplatform and Room. All you need to build is Docker: `./dev.sh build` (on Windows: `.\dev build`). Building, testing, signing and publishing: [docs/development.md](docs/development.md).

## Licence

Tawa is free software under the [GNU General Public License](LICENSE), version 3 or later: anyone may use, change and share it, and what is made from it has to stay just as free, with its source code open. [The notice](NOTICE.md) has an additional permission for Google's QR code scanner in the Android app.

It is built with [Kotlin](https://kotlinlang.org), [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), Jetpack Compose, Room, SQLite, Hilt, OkHttp, ZXing and others. The ring of the timer follows that of [Zazen](https://github.com/tupini07/zazen) by Andrea. [Third-party notices](THIRD_PARTY_NOTICES.md) lists them all with their licences. What came from Constanza and Zazen stays under the MIT licence. The QR code scanner of the Android app is Google's and not open source, and the Windows and Linux apps come with a Java runtime under the GPL 2 with the Classpath Exception.
