<p align="center">
  <img src="docs/icon.png" width="128" alt="A Tawa ikonja: arany dordzse sötétkék alapon">
</p>

<h1 align="center">Tawa</h1>

<p align="center">
  <strong>Segítő a napi meditációhoz: emlékeztetők, időmérő az ülésekhez és málászámláló.</strong><br>
  Mindenhol működik: bármely böngészőben, és appként Androidon, Windowson és Linuxon. Ingyenes, nyílt forráskódú, nincs benne reklám, és fiók sem kell hozzá.
</p>

<p align="center">
  <strong><a href="https://repassylaszlo.hu/tawa/">Weblap</a></strong>
  · <strong><a href="README.md">In English</a></strong>
  · <a href="#letöltés">Letöltés</a>
  · <a href="docs/guide.hu.md">Útmutató</a>
  · <a href="#mit-tud">Mit tud?</a>
  · <a href="#adatvédelem">Adatvédelem</a>
  · <a href="#visszajelzés">Visszajelzés</a>
  · <a href="docs/development.hu.md">Fejlesztőknek</a>
</p>

## Letöltés

| Hol? | Itt éred el | Indulás |
| --- | --- | --- |
| **Bármely böngészőben** (iPhone-on, Macen is) | [**tawa.repassylaszlo.hu**](https://tawa.repassylaszlo.hu) | Nem kell telepíteni. iPhone-on: *Megosztás*, majd *Főképernyőhöz adás*. |
| **Android** 12 vagy újabb | [**tawa-2026-12-30.apk**](https://github.com/laszlorepassy/tawa/releases/latest/download/tawa-2026-12-30.apk) | Nyisd meg a telefonon, és engedélyezd a telepítést. |
| **Windows** 11 | [**Tawa-setup-2026-12-30.exe**](https://github.com/laszlorepassy/tawa/releases/latest/download/Tawa-setup-2026-12-30.exe) | Futtasd; ha a Windows figyelmeztet: *További információ*, majd *Futtatás mindenképpen*. |
| **Linux**, 64 bites Intel vagy AMD | [**Tawa-x86_64.AppImage**](https://github.com/laszlorepassy/tawa/releases/latest/download/Tawa-x86_64.AppImage) | Engedélyezd a futtatását (`chmod +x Tawa-x86_64.AppImage`), majd kattints rá duplán. |

Az appok maguktól frissülnek. Böngészőben az emlékeztetők csak addig jönnek, amíg az oldal nyitva van.

<p align="center">
  <img src="docs/screenshots/reminders.png" width="24%" alt="Emlékeztetők: a mai gyakorlatok, az időpontjaik, és hogy mennyi van meg a napi célokból">
  <img src="docs/screenshots/timer.png" width="24%" alt="Időmérő: egy folyamatban lévő ülés, a hátralévő idő egy fogyó gyűrűben">
  <img src="docs/screenshots/mantras.png" width="24%" alt="Egy málában számolt gyakorlat oldala: egy gomb, amely egy málát ad hozzá, a számláló, és egy mondatban, mennyi van meg">
  <img src="docs/screenshots/statistics.png" width="24%" alt="Történet: mi volt meg az egyes napokon">
</p>
<p align="center"><em>A mai emlékeztetők, egy folyamatban lévő ülés, egy málában számolt gyakorlat és a napi bejegyzések, mintaadatokkal. A képek az angol felületet mutatják; az app magyarul is tud.</em></p>

A Tawa szól a választott időpontokban, hanggal kezdi és zárja az ülést, és egyszerűen feljegyzi, mit gyakoroltál. Használhatod a nap során elosztott rövid ülésekhez, egyetlen hosszabb üléshez, málában számolt gyakorlatokhoz vagy olyan gyakorlatsorhoz is, amelyet csak kipipálsz. Eredetileg dzogcsen gyakorlóknak készült, de bárki használhatja meditációhoz, akár buddhista, akár nem.

**Az emlékeztető lehetőség, nem kötelesség.** A napi cél lehet kevesebb, mint ahány emlékeztető van; az elmulasztott időpont nem számít kudarcnak, és ha a cél megvan, az aznapi többi emlékeztető már nem szól.

## Mit tud?

- **Emlékeztetők** a saját időpontjaidban, akár naponta többször, az értesítésen megválaszolva: *Igen*, *Nem* vagy *Később*.
- **Időmérő az ülésekhez** 1-től 180 percig, hangtálakkal, választható ülés közbeni gonggal, kezdőimával és érdemfelajánlással.
- **Málászámláló:** koppintással (telefonon a hangerőgombokkal is) számol, napi és teljes céllal, például ngöndróhoz.
- **Történet** napra, hétre és hónapra, grafikonokkal, megjegyzésekkel és Markdown-exporttal.
- **Szinkronizálás** az eszközeid között, végpontok között titkosítva: egyszer olvasol be vagy illesztesz be egy kódot. Fiók nem kell.
- **Biztonsági mentés** fájlba, hetente magától is.
- Magyarul és angolul, világos és sötét megjelenéssel.

Minden részletesen: [**Felhasználói útmutató**](docs/guide.hu.md).

## Adatvédelem

- Nincs fiók, reklám vagy adatgyűjtés. A bejegyzéseid az eszközödön maradnak, hacsak nem exportálsz vagy osztasz meg egy fájlt, vagy nem kapcsolod be a szinkronizálást.
- A szinkronizálás végpontok között titkosított: a közvetítő nem tudja elolvasni a bejegyzéseket. A legutóbbi állapotot titkosítva megőrzi a többi eszközödnek. A kódot ne add oda másnak.
- Az appok a GitHubtól kérdezik meg, van-e új változat; ez kikapcsolható.
- A mentésfájlok titkosítatlanok, és a heti mentés alapból be van kapcsolva.

Bővebben az útmutatóban: [adatvédelem](docs/guide.hu.md#adatvédelem) és [Android-engedélyek](docs/guide.hu.md#android-engedélyek).

## Visszajelzés

Hibát találtál, vagy van egy ötleted? [Írd meg itt](https://github.com/laszlorepassy/tawa/issues/new/choose), magyarul vagy angolul. Az appból is ide jutsz: *Névjegy*, *Visszajelzés vagy hibajelzés*. Ingyenes GitHub-fiók kell hozzá, és amit írsz, az nyilvános, ezért személyes dolgot ne írj bele.

Ha tetszik a Tawa, [meghívhatsz egy sütire](https://paypal.me/repassyl) 🍪.

## Fejlesztőknek

Kotlin, Compose Multiplatform és Room. A fordításhoz csak Docker kell: `./dev.sh build` (Windowson: `.\dev build`). Fordítás, tesztelés, aláírás és kiadás: [docs/development.hu.md](docs/development.hu.md).

## Licenc

A Tawa szabad szoftver a [GNU General Public License](LICENSE) 3-as vagy későbbi változata alatt: bárki használhatja, módosíthatja és továbbadhatja, és ami belőle készül, annak ugyanilyen szabadnak kell maradnia, nyílt forráskóddal. A [közlemény](NOTICE.md) külön engedélyt is ad az androidos app Google-féle QR-kód-olvasójához. A licenc és a közlemény angol nyelvű.

Az app többek között ezekre épül: [Kotlin](https://kotlinlang.org), [Compose Multiplatform](https://www.jetbrains.com/compose-multiplatform/), Jetpack Compose, Room, SQLite, Hilt, OkHttp, ZXing. Az időmérő gyűrűje Andrea [Zazen](https://github.com/tupini07/zazen) nevű appjáét követi. A [harmadik felek közleményei](THIRD_PARTY_NOTICES.md) mindet felsorolják a licencükkel együtt. Ami a Constanzából és a Zazenből származik, az MIT licenc alatt marad. Az androidos app QR-kód-olvasója a Google-é, és nem nyílt forráskódú; a windowsos és a linuxos apphoz tartozó Java-futtatókörnyezet licence GPL 2, Classpath-kivétellel.
