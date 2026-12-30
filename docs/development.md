# Tawa: for developers

[Back to the README](../README.md) · [Magyarul](development.hu.md)

Kotlin, Compose Multiplatform and Room. The code is in `shared` (the screens, the logic and the database of both apps), `domain` (the model), `app` (Android), `desktop` (Windows and Linux) and `relay` (the server of the sync).

## Building

You need only Docker: on Linux itself, or on Windows Docker Desktop, with Git for Windows. Everything else is in the containers. In the project folder:

```sh
./dev.sh build
```

This and every command below is for Linux; on Windows it is `.\dev` instead of `./dev.sh`, for example `.\dev build`.

It makes all three apps: `out/tawa.apk`, the signed release (`out/tawa-debug.apk` while there is no release key), `out/windows/Tawa-setup.exe` (see [The Windows app](#the-windows-app)) and `out/linux/Tawa.AppImage` (see [The Linux app](#the-linux-app)). Other Gradle tasks can be given as arguments. The version name is the day of the build.

The first run downloads the JDK, the Android SDK (accepting its licence terms) and the dependencies; this is a few GB and takes several minutes. The Gradle cache stays in the `tawa-gradle` Docker volume.

## The Windows app

```sh
./dev.sh windows
```

This makes two things in `out/windows`: the folder `Tawa`, which runs from anywhere with its `Tawa.exe`, and the installer `Tawa-setup.exe`. It needs no Windows: the Docker image has NSIS for the installer and a Windows JDK, from which `jlink` takes the Java runtime and which also contains the exe. Then the Kotlin tools in `tools` (run by `scripts/tool.sh`) put the icon and the version into the exe.

To try a build without touching your own data, set `TAWA_DATA_DIR` to an empty folder before starting `Tawa.exe`. Such a run cannot be set to start with Windows. Errors are written to `errors.log` in the data folder.

## The Linux app

```sh
./dev.sh linux
```

This makes `out/linux/Tawa.AppImage`. It is the desktop app with the drawing library for Linux, a Java runtime that `jlink` takes from the JDK of the Docker image, and the [AppImage runtime](https://github.com/AppImage/type2-runtime), which is downloaded in a fixed version with its checksum. `docker/linux` has the steps. `TAWA_DATA_DIR` works as on Windows.

## The sync relay

The devices meet in a small Cloudflare Worker. Its address is `tawa.syncRelay` in `gradle.properties`, set to the author's relay. If you publish your own version of Tawa, please [put up your own](../relay/README.md); the free plan is enough. While the address is empty, the builds have no sync and do not show it under *More*.

## Signing

```sh
./dev.sh key
```

Run once, it asks for a password and makes the key in the `.tawa-signing` folder of your user profile, outside the repository. **Back this folder up:** without it no update can be installed over the app. The builds read it from there; the password is never on a command line or in a log. `TAWA_SIGNING` can name another folder.

A build signed with another key, for example your own, cannot replace the released one: save a backup, then uninstall the old one, along with its data.

## Publishing

```sh
./dev.sh publish --dry-run
./dev.sh publish
```

The first only checks whether everything is ready, and shows what the second would do.

The version is the date of the day, or the one you give: `./dev.sh publish 2026-12-25`. The apps offer only what is newer than they are: a later date, or on the same date a later build. For this the time of the build is in the apps, and in the last line of the notes of the release.

This needs the release key and the `gh` CLI, signed in on the PC (on Windows, the one of Windows); its token only goes through a pipe into the container. It refuses to run with uncommitted changes, pushes the current branch, builds the release, the Windows installer and the AppImage, and builds the web app, and runs the unit tests. Then it uploads them to the `latest` release as `tawa-<date>.apk`, `Tawa-setup-<date>.exe` and `Tawa-x86_64.AppImage`, in place of the earlier ones. The name of the last one is always the same, so that a new file can take the place of the old one. As the other names change with every release, it then puts the new ones into the download links of the READMEs, and commits and pushes the READMEs. It also moves the `latest` tag to the commit they were built from, so the source archives of the release are the source of these files. Last, it puts the web app on Cloudflare, so one command releases all four: Android, Windows, Linux and the web. For this it needs Node.js and `npx wrangler@4 login` done on the PC, and checks both before it builds.

The download counts of the earlier files are lost when they are replaced, so it first adds them to `download-counts.csv`, a file that stays on your PC. If it cannot, it publishes nothing.

The GitHub Actions workflow is a backup for the APK only, started by hand. It leaves the tag alone, and the notes of the release then name the commit of the APK. It needs two repository secrets: `RELEASE_KEYSTORE_BASE64` (`release.jks` in base64) and `RELEASE_KEYSTORE_PASSWORD`.

## The chime

`./dev.sh chime` synthesizes the five sounds of the sitting into `app/src/main/res/raw`; `chime.wav` is the small singing bowl, which the reminders on a computer use too. No recording is used.

## Testing

The unit tests:

```sh
./dev.sh build :app:testDebugUnitTest :shared:desktopTest :shared:testAndroidHostTest :domain:jvmTest :desktop:test
```

Those of `:desktop` also go through the screens of the desktop app and leave pictures of them in `out/desktopScreens`.

The instrumented tests run on an Android 17 emulator in Docker (needs `/dev/kvm`, Docker Desktop with the Docker VMM engine has none):

```sh
./dev.sh test --quick
./dev.sh test
./dev.sh test --screens
```

Where there is no `/dev/kvm`, an emulator of Windows runs them: build the two APKs with `.\dev build :app:assembleDebug :app:assembleDebugAndroidTest`, install `out/tawa-debug.apk` and `out/tawa-test.apk` with `adb install -t`, then `adb shell am instrument -w -e notAnnotation hu.repassylaszlo.tawa.core.ui.ScreensOnly hu.repassylaszlo.tawa.test/androidx.test.runner.AndroidJUnitRunner`.

- `--quick` (about 5 minutes): the main path through the app, backup, reminders and timer recording. For everyday changes.
- Without an option (about 8 minutes): everything. Before publishing a change of the database, the backup, the reminders, the timer or the layout of a screen.
- `--screens`: no tests, only screenshots of the main screens with sample data, in `out/screens`. Those in the README are copies of four of them, kept in `docs/screenshots`; `timer.png` there is `running-timer.png`.

The report is `out/androidTest/report/index.html`. The first run downloads the emulator and the system image (about 1.2 GB); they stay in the `tawa-sdk` Docker volume. Publishing does not run these tests.
