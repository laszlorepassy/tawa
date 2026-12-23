# Tawa

**A quiet companion for daily meditation: reminders, a sitting timer and a mala counter, all kept on your own
device.**

Tawa was originally developed for Dzogchen practitioners. Anyone else can use it for meditation too, Buddhist or not.
It reminds you at the times you choose, times your sitting with a chime, and keeps a simple record of what you did. It
suits short sittings spread through the day, one longer sitting, or mantra practice counted in malas.

A reminder is an opportunity, not a duty. You set a daily goal that can be lower than the number of reminders, a time
you let pass is not counted as a failure, and once the goal is met the rest of that day's reminders stay silent.

<p align="center">
  <img src="docs/screenshots/reminders.png" width="24%" alt="Reminders: today's practices, their times and the progress towards each goal">
  <img src="docs/screenshots/timer.png" width="24%" alt="Timer: a five-minute sitting ready to start">
  <img src="docs/screenshots/statistics.png" width="24%" alt="Statistics: the sittings and malas of each day">
  <img src="docs/screenshots/mantras.png" width="24%" alt="Mantras: a coloured card for each mantra with its total and a button that adds a mala">
</p>
<p align="center"><em>Today's reminders, the timer, the daily record and the mantras, with sample data.</em></p>

## What it does

- **Reminders you can answer in place.** Each practice can have several times a day. *Yes* on the notification starts
  the countdown, or asks for the number of malas; *No* lets that time go.
- **A sitting timer.** From 1 to 90 minutes, 5 by default. Each practice has its length, and any of its reminders can
  have another. A singing bowl chime opens and closes the sitting; it can be a vibration instead, or both (*Settings*,
  *Start and end signal*). A sitting can be started at any time in *Timer*.
- **Do Not Disturb while you sit.** Optional and off by default. Alarms still get through, the end signal among them.
- **Mantra collections.** *Mantras* shows every collection as a coloured card with its total (1 mala = 108 mantras),
  today and the last 7 days. One tap adds a mala; the counting screen counts single mantras with a tap anywhere. New
  mantras are added here, without a reminder if you like, and this is where they get their colour and order, are
  deleted, or continue a count begun elsewhere.
- **A daily record.** Each day shows which practice you did, at which times, and for how many minutes or malas.
- **Ready-made practices.** Eight sittings a day from 06:00 to 22:00, of 10 minutes the first and the last and of 5 the
  others; the Avalokiteshvara mantra, another mantra, or the five Ngöndro practices. Only what you tick is created, and
  everything can be edited.
- **Markdown export.** Any range of days as tables, saved to a file or shared with another app.
- **Backup and restore.** Save everything to a file and load it again.
- **Light and dark, English and Hungarian.** The look follows the phone. So does the language: Hungarian on a Hungarian
  phone, English on any other, or as chosen in *Settings*.

The menu leads to *Reminders*, *Timer*, *Mantras*, *Statistics* and *Settings*. It opens with the button at the top
left, or with a swipe to the right. The app opens where you left it.

## On Windows

The Windows 11 app has the same screens. It keeps its own records and does not sync with the phone; *Export data* and
*Import data* (in *Settings*) carry everything over in a file, in either direction.

- It waits as an icon next to the clock, also after its window is closed. Clicking the icon opens it; the menu of the
  icon pauses the reminders or quits. Reminders only come while it runs, so *Settings* can start it with Windows.
- A reminder pops up in the bottom right corner with a chime and with *Yes*, *No* and *Later*. *Later* leaves it open
  on the *Reminders* screen.
- While something is shown full screen, on the projector for example, nothing pops up or chimes. Of the reminders
  missed then, or while the PC was asleep, only the latest comes.
- There is no vibration or Do Not Disturb. A sitting ends if you quit the app; closing the window does not matter.

`Tawa-setup.exe` installs it for the current user, without administrator rights. As it is not signed, Windows may warn
about it: *More info*, then *Run anyway*. A newer one installs over the old one and keeps your data, which is in
`%LOCALAPPDATA%\Tawa`. Uninstalling, in the Windows settings, asks whether to delete that too.

## Privacy

- Tawa has no internet permission, so it cannot send your data anywhere itself. It has no account, ads or analytics.
- Your practices and records stay on the phone. They leave it only in a file you export or share.
- Android's automatic cloud backup and the transfer to a new phone are switched off for the app. If you lose the phone
  or uninstall Tawa, the records are gone unless you saved a backup elsewhere (*Settings*, then *Export data*).

## Install

You need Android 12 or newer.

1. On the phone, open [the latest release](https://github.com/laszlorepassy/tawa/releases/tag/latest) and download
   `tawa-YYYY-MM-DD.apk`; the date is the day it was built, and also the app's version. The repository is private at
   present, so sign in to GitHub with an account that has access to it.
2. Open the file and allow installation from this source when Android asks.
3. Tick the practices you want, if any, then allow notifications and exact alarms.

A new version installs over the old one and keeps your data, as long as both are signed with the same key. Otherwise,
as with a debug build, the old one has to be uninstalled first, along with its data: save a backup before that.

## Android permissions

| Permission | What it is for |
| --- | --- |
| Notifications | Showing the reminders and the end of a sitting. Without it no reminder can reach you. |
| Exact alarms | Reminders and the end signal on time, with the phone locked too. Without it they may be a few minutes late. |
| Do Not Disturb access | Only for the optional setting above; asked for when you turn it on. |
| Vibration, start at boot | Granted by Android without asking: the vibration signal, and the reminders after a restart. |
| Foreground service, keeping the phone awake | Granted without asking: the end chime with the phone locked. A sitting shows its countdown as a notification for this. |

## Good to know

- The start and end signals follow the phone's alarm volume and alarm vibration, not the notification settings.
- A sitting started in *Timer* is recorded for the nearest open reminder time, or as an extra sitting. With
  several timed practices the app asks which one it was.
- A sitting stopped early keeps its whole minutes in the record, but does not count towards the goal. If you had
  already answered *Yes* on the notification, that time stays done.
- A *Yes* given without the timer has no known length, so no minutes are shown for it.
- Restoring a backup replaces everything in the app. It can be undone right afterwards, before you leave the screen.

## For developers

Kotlin, Compose Multiplatform and Room.

### Building

You need Windows, Python, WSL Debian and Docker inside it. In the project folder:

```sh
python build.py
```

It makes both installers: `out\tawa.apk`, the signed release (`out\tawa-debug.apk` while there is no release key), and
`out\windows\Tawa-setup.exe` (see [The Windows app](#the-windows-app)). `publish.py` uploads only the APK. Other Gradle
tasks can be given as arguments. The version name is the day of the build.

The first run downloads the JDK, the Android SDK (accepting its licence terms) and the dependencies; this is a few GB
and takes several minutes. The Gradle cache stays in the `tawa-gradle` Docker volume.

### The Windows app

```sh
python build_windows.py
```

This makes two things in `out\windows`: the folder `Tawa`, which runs from anywhere with its `Tawa.exe`, and the
installer `Tawa-setup.exe`. Nothing has to be installed on Windows for it: the Docker image has NSIS for the installer
and a Windows JDK, from which `jlink` takes the Java runtime and which also contains the exe. Python then puts the
icon into the exe.

To try a build without touching your own data, set `TAWA_DATA_DIR` to an empty folder before starting `Tawa.exe`. Such
a run cannot be set to start with Windows. Errors are written to `errors.log` in the data folder.

The code is in `shared` (the screens, the logic and the database of both apps), `app` (Android) and `desktop`
(Windows).

### Signing

```sh
python make_release_key.py
```

Run once, it asks for a password and makes the key in the `.tawa-signing` folder of your user profile, outside the
repository. **Back this folder up:** without it no update can be installed over the app. The builds read it from there;
the password is never on a command line or in a log. `TAWA_SIGNING` can name another folder.

### Publishing

```sh
python publish.py
```

This needs the release key and the `gh` CLI, signed in. It refuses to run with uncommitted changes, pushes the current
branch, builds the release, runs the unit tests and uploads the APK as `tawa-YYYY-MM-DD.apk` in place of the
earlier one, so a published build always has its source on GitHub.

The GitHub Actions workflow does the same as a backup, only when started by hand.
It needs two repository secrets:
`RELEASE_KEYSTORE_BASE64` (`release.jks` in base64) and `RELEASE_KEYSTORE_PASSWORD`.

### The chime

`python make_chime.py` synthesizes the chime, a small singing bowl, into `app/src/main/res/raw/chime.wav`. No recording
is used.

### Testing

The unit tests:

```sh
python build.py :app:testDebugUnitTest :shared:desktopTest :shared:testAndroidHostTest :domain:test :desktop:test
```

Those of `:desktop` also go through the screens of the Windows app and leave pictures of them in `out/desktopScreens`.

The instrumented tests run on an Android 17 emulator in Docker (needs `/dev/kvm` in WSL):

```sh
python test.py --quick
python test.py
python test.py --screens
```

- `--quick` (about 5 minutes): the main path through the app, backup, reminders and timer recording. For everyday changes.
- Without an option (about 8 minutes): everything. Before publishing a change of the database, the backup, the reminders,
  the timer or the layout of a screen.
- `--screens`: no tests, only screenshots of the main screens with sample data, in `out/screens`. The ones above are
  copies of four of them, kept in `docs/screenshots`.

The report is `out/androidTest/report/index.html`. The first run downloads the emulator and the system
image (about 1.2 GB); they stay in the `tawa-sdk` Docker volume. Publishing does not run these tests.

## Licence

[MIT](LICENSE)
