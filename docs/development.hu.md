# Tawa: fejlesztőknek

[Vissza a README-hez](../README.hu.md) · [In English](development.md)

Kotlin, Compose Multiplatform és Room. A kód részei: `shared` (a képernyők, a logika és mindkét app adatbázisa), `domain` (a modell), `app` (Android), `desktop` (Windows és Linux) és `relay` (a szinkronizálás kiszolgálója).

## Fordítás

Csak Docker kell hozzá: Linuxon közvetlenül, Windowson Docker Desktoppal és a Git for Windowsszal. Minden más a konténerekben van. A projekt mappájában:

```sh
./dev.sh build
```

Ez és az összes alábbi parancs linuxos; Windowson `./dev.sh` helyett `.\dev` kell, például `.\dev build`.

Mindhárom appot elkészíti: `out/tawa.apk`, az aláírt kiadás (kiadási kulcs híján `out/tawa-debug.apk`), `out/windows/Tawa-setup.exe` (lásd [A windowsos app](#a-windowsos-app)) és `out/linux/Tawa.AppImage` (lásd [A linuxos app](#a-linuxos-app)). Argumentumként más Gradle-feladatok is megadhatók. A verzió neve a fordítás napja.

Az első futás letölti a JDK-t, az Android SDK-t (a licencfeltételeit is elfogadja) és a függőségeket; ez néhány GB, és több percig tart. A Gradle gyorsítótára a `tawa-gradle` Docker-kötetben marad.

## A windowsos app

```sh
./dev.sh windows
```

Két dolgot készít az `out/windows` mappába: a `Tawa` mappát, amely bárhonnan fut a benne lévő `Tawa.exe` fájllal, és a `Tawa-setup.exe` telepítőt. Windows nem kell hozzá: a Docker-képben megvan az NSIS a telepítőhöz és egy windowsos JDK, amelyből a `jlink` kiveszi a Java-futtatókörnyezetet, és amelyben az exe is benne van. Az ikont és a verzióadatokat ezután a `tools` mappa Kotlin-programja teszi bele az exébe (a `scripts/tool.sh` indítja).

Ha a saját adataid érintése nélkül próbálnál ki egy fordítást, a `Tawa.exe` indítása előtt állítsd a `TAWA_DATA_DIR` változót egy üres mappára. Az így indított app nem állítható be a Windowszal való indulásra. A hibák az adatmappa `errors.log` fájljába kerülnek.

## A linuxos app

```sh
./dev.sh linux
```

Az `out/linux/Tawa.AppImage` fájlt készíti el. Ez az asztali app a linuxos rajzkönyvtárral, egy Java-futtatókörnyezettel, amelyet a `jlink` a Docker-kép JDK-jából vesz ki, és az [AppImage-futtatóval](https://github.com/AppImage/type2-runtime), amely rögzített verzióban, ellenőrzőösszeggel töltődik le. A lépések a `docker/linux` mappában vannak. A `TAWA_DATA_DIR` ugyanúgy működik, mint Windowson.

## A szinkronizálás közvetítője

Az eszközök egy kis Cloudflare Workeren találkoznak. A címe a `gradle.properties` fájlban a `tawa.syncRelay`, amely a szerző közvetítőjére mutat. Ha saját változatot adsz ki a Tawából, kérlek, [indíts sajátot](../relay/README.md); az ingyenes csomag elég hozzá. Amíg a cím üres, a lefordított appokban nincs szinkronizálás, és a *További* oldal sem mutatja.

## Aláírás

```sh
./dev.sh key
```

Egyszer kell futtatni: jelszót kér, és elkészíti a kulcsot a felhasználói profilod `.tawa-signing` mappájába, a tárolón kívülre. **Erről a mappáról készíts biztonsági mentést:** nélküle nem telepíthető frissítés az appra. A fordítások innen olvassák; a jelszó sosem kerül parancssorba vagy naplóba. A `TAWA_SIGNING` változóval más mappa is megadható.

Más kulccsal aláírt változat, például amit magad fordítasz, nem települ rá a kiadottra: készíts biztonsági mentést, majd távolítsd el a régit, amivel az adatai is törlődnek.

## Kiadás

```sh
./dev.sh publish --dry-run
./dev.sh publish
```

Az első csak ellenőrzi, hogy minden készen áll-e, és megmutatja, mit tenne a második.

A verzió a mai dátum, vagy amit megadsz: `./dev.sh publish 2026-12-25`. Az appok csak a náluk újabbat ajánlják fel: a későbbi dátumot, vagy azonos dátumnál a később készült kiadást. Ehhez a készítés ideje benne van az appokban és a kiadás leírásának utolsó sorában.

Kell hozzá a kiadási kulcs és a számítógépen (Windowson a windowsos) bejelentkezett `gh` CLI; a tokenje csak egy csövön át jut a konténerbe. Nem véglegesített módosításokkal nem indul el; feltölti az aktuális ágat, elkészíti a kiadást, a windowsos telepítőt, az AppImage-et és a webappot, és lefuttatja az egységteszteket. Ezután a `latest` kiadásba tölti őket `tawa-<dátum>.apk`, `Tawa-setup-<dátum>.exe` és `Tawa-x86_64.AppImage` néven, a korábbiak helyére. Az utolsó neve mindig ugyanaz, hogy az új fájl a régi helyére kerülhessen. Mivel a többi név minden kiadásnál változik, utána beírja az újakat a README-k letöltési linkjeibe, majd commitolja és pusholja a README-ket. A `latest` címkét is áthelyezi arra a commitra, amelyből a fájlok készültek, így a kiadás forráscsomagjai ezeknek a fájloknak a forrását adják. Végül a webappot is közzéteszi a Cloudflare-en, így egyetlen parancs mind a négyet kiadja: Android, Windows, Linux és web. Ehhez Node.js és a gépen elvégzett `npx wrangler@4 login` kell; mindkettőt a fordítás előtt ellenőrzi.

A korábbi fájlok letöltésszáma a cserével elveszne, ezért előbb feljegyzi a `download-counts.csv` fájlba, amely csak a gépeden marad. Ha ez nem sikerül, semmit nem tesz közzé.

A GitHub Actions munkafolyamat csak tartalék az APK-hoz, kézzel indítható. A címkét nem mozdítja, és a kiadás leírása ilyenkor megnevezi az APK commitját. Két titkos értéket kell hozzá megadni a tárolóban: `RELEASE_KEYSTORE_BASE64` (a `release.jks` base64 kódolással) és `RELEASE_KEYSTORE_PASSWORD`.

## A hangjelzés

A `./dev.sh chime` szintetizálja az ülés öt hangját az `app/src/main/res/raw` mappába; a `chime.wav` a kis hangtál, a számítógépen az emlékeztetők is ezt használják. Felvétel nincs bennük.

## Tesztelés

Az egységtesztek:

```sh
./dev.sh build :app:testDebugUnitTest :shared:desktopTest :shared:testAndroidHostTest :domain:jvmTest :desktop:test
```

A `:desktop` tesztjei végigmennek az asztali app képernyőin is, és képeket hagynak róluk az `out/desktopScreens` mappában.

Az eszközön futó tesztek Android 17-es emulátoron mennek, Dockerben (`/dev/kvm` kell hozzá, a Docker VMM motorral futó Docker Desktopban nincs ilyen):

```sh
./dev.sh test --quick
./dev.sh test
./dev.sh test --screens
```

Ahol nincs `/dev/kvm`, egy windowsos emulátoron futtathatók: a két APK a `.\dev build :app:assembleDebug :app:assembleDebugAndroidTest` paranccsal készül, az `out/tawa-debug.apk` és az `out/tawa-test.apk` az `adb install -t` paranccsal telepíthető, majd: `adb shell am instrument -w -e notAnnotation hu.repassylaszlo.tawa.core.ui.ScreensOnly hu.repassylaszlo.tawa.test/androidx.test.runner.AndroidJUnitRunner`.

- `--quick` (nagyjából 5 perc): az app fő útvonala, a biztonsági mentés, az emlékeztetők és az időmérő rögzítése. A mindennapi módosításokhoz.
- Kapcsoló nélkül (nagyjából 8 perc): minden. Az adatbázis, a biztonsági mentés, az emlékeztetők, az időmérő vagy egy képernyő elrendezésének módosítása után, a kiadás előtt.
- `--screens`: tesztek nélkül, csak képernyőképek a fő képernyőkről mintaadatokkal, az `out/screens` mappába. A README képei ezek közül négynek a másolatai a `docs/screenshots` mappában; a `timer.png` ott a `running-timer.png`.

A jelentés az `out/androidTest/report/index.html`. Az első futás letölti az emulátort és a rendszerképet (nagyjából 1,2 GB); ezek a `tawa-sdk` Docker-kötetben maradnak. A kiadás ezeket a teszteket nem futtatja.
