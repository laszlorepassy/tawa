# Terv: a Tawa webes változata

Készült: 2026-12-26. Állapot (2026-12-27): a 0. lépés kész, az 1a félkész; részletek az „Átadás” részben. Egy ágens végzi, egymás utáni lépésekben.

**Cél:** telepíthető webapp (PWA), elsősorban iPhone-ra, a meglévő közös Kotlin-kódból, Mac és éves díj nélkül. A munka a `web-app-v1` git ágon készül, egyelőre csak helyi változatokkal. Ha minden rendben, ezt az ágat olvasztjuk a `main` ágba, és csak utána jön a kiadás.

**Kiindulás:** a `shared` és a `domain` ma csak Androidra és asztali gépre fordul. Mindkettő JVM, ezért a közös kód Java-eszközöket is használ (93 fájl). Webre így nem fordul le; ezeket kell kicserélni. A képernyők és a logika nagy része marad.

**Ellenőrizve:** a Room 3-nak, az `sqlite-web`-nek, a DataStore-nak (preferences is), a `kotlinx-datetime`-nak, a Ktornak, a `cryptography-kotlin`-nak, a `qrose`-nak, a Material 3-nak és a lifecycle-viewmodelnek van `wasm-js` kiadása. **Nincs ellenőrizve:** fordítás, a könyvtárak együttműködése, működés iPhone-on. A pontos verziókat a 0. és az 1. lépésben kell kiválasztani, lehetőleg stabil kiadásokból.

## Átadás a következő ágensnek (2026-12-27)

László kérésére itt áll meg a munka. **Olvasd el ezt a részt, az „Alapelv”-et és a „Munkaszabályok”-at, aztán folytasd az „1a: ami még hátravan” listával, sorrendben.** Minden csak helyben van kommitolva, push nem volt.

László kérései: webes appot kért, a konkrét gondokat (iPhone-os próba, a Chrome szövegbeillesztési hibája) későbbre hagyta. A gépies részmunkát olcsó ágens (Haiku) végezze, ha pontos utasítás és teszt van hozzá. Magyarul válaszolj neki.

### Mi van kész

- **0. lépés:** próbaoldal a `web-proba/` mappában. Bevált minta a 3. lépéshez: Gradle-beállítás, SQLite-worker, böngészős teszt (`test/test.mjs`).
- **1a, `domain`:** többplatformos, webre is fordul.
- **1a, titkosítási minták:** `SyncSampleTest`; a régi kóddal zöld volt. **Az átírás után változatlan mintákkal kell zöldnek lennie.**
- **1a, dátumok és nyelv:** a `shared` `commonMain` nem használ `java.time`-ot és `Locale`-t.
  - `core/ui/text/AppLocale.kt`: a dátum- és számkiírás, rendezés közös felülete `expect` függvényekkel. A Java-megvalósítás a `jvmCommonMain`-ben van, a webes (`Intl`) a 3. lépésben készül.
  - `core/ui/platform/Storable.kt`: a `java.io.Serializable` közös megfelelője.
  - A `shared/build.gradle.kts`-ben létrejött a `jvmCommonMain` (Android és asztali gép közös Java-kódja).
  - A `detekt.yml` tiltja a közvetlen `Clock.System.now` és `TimeZone.currentSystemDefault` hívást: a `TimeProvider` kell helyettük.

### Az állapot a megálláskor

Az utolsó kód-commit: „Dates, names and numbers of the common code without Java, and domain for more platforms”. Nincs félbehagyott, kommitolatlan kód.

| Ellenőrzés | Eredmény |
|---|---|
| `shared` tesztek (asztali és androidos egységteszt) | 237, mind zöld |
| `:desktop:test` | 169, mind zöld |
| `:app:testDebugUnitTest` | 140, mind zöld |
| `:app:compileDebugAndroidTestKotlin` | lefordul; az emulátoros tesztek **nem futottak** |
| `detektMain` | **jelzéssel áll le** a `shared`, a `desktop` és az `app` modulban |
| Az appok elindítása, webes fordítás a `shared`-re | nem volt |

- **detekt:** a megmaradt jelzések olyan kódra szólnak, amelyet ez a munka láthatóan nem érintett (pl. `XEmbedClicks`, `TrayMenu`, `AndroidInstaller`, `SittingRecorder`, `LatestRelease`). A `main` ágon nem futott le összehasonlításul, ezért ezt érdemes megnézni. A `TodayViewModel` 11 függvénye és a `StatisticsScreen`, `SittingMinutesDialog` jelzése is ide tartozik.
- **A `main` egy committal előrébb jár** (`387feaa`): a `GuideTest.kt` már ott van, követett fájlként. Amikor a `main`-t átveszed ebbe az ágba, a `GuideTest.kt` dátumkezelését is át kell írni `kotlinx-datetime`-ra (minta: `ScreensTest.kt`, `TestApp.kt`).
- A `TodayViewModel`-ben lehet egy elavult megjegyzés a `LocalDate.EPOCH`-ról és az API 34-ről; törölhető.

### 1a: ami még hátravan

A fájlok a `shared/src/commonMain/kotlin/hu/repassylaszlo/tawa/` mappában vannak. Tervezett új könyvtárak (még nincsenek hozzáadva, az együttműködésük nincs kipróbálva): Ktor 3.6.3 (a coroutines-t 1.11.0-ra emeli), `dev.whyoleg.cryptography:cryptography-core` 0.6.0, `io.github.alexzhirkevich:qrose` 1.3.1.

1. **Titkosítás:** `sync/SyncCipher.kt`, `sync/Fingerprint.kt` → `cryptography-kotlin`; gzip külön Java- és webes megvalósítással. `room`, `seal`, `open` és a `fingerprint()` `suspend` lesz, a hívókkal együtt (`Conversation`, `Relay`, `Sync`, tesztek). A formátum nem változhat:
   - kód: `tawa-sync:1:` + 32 bájt base64url, kitöltés nélkül;
   - levezetés: HMAC-SHA256, kulcs a titok, üzenet `tawa-sync room`, illetve `tawa-sync key`; a szobanév ennek hexa alakja;
   - üzenet: 12 bájt nonce + AES-256-GCM (128 bites címke), benne a gzippel tömörített szöveg.
   - A tesztek ma `GeneralSecurityException`-t várnak hibás üzenetnél; ehhez közös kivétel kell.
2. **`sync/Relay.kt`:** OkHttp → Ktor. Maradjon: `/room/<szoba>/<eszköz>` cím, `here`/`gone` szöveges és bináris üzenetek, 45 mp-es ping (weben nincs), szabályos lezárás legfeljebb 3 mp várakozással, `IOException` helyett közös hiba, amelyet a `Sync` és az `Invitation` is elkap. Tesztje: `desktop/src/test/…/SyncRelayTest`.
3. **`sync/SyncDialogs.kt`:** ZXing → qrose. A `ScreensTest` ZXinggel olvassa vissza a képet; ez tesztfüggőségnek maradhat.
4. **`portability/BackupFolder.kt`:** a `DiskBackupFolder` a közös Java-részbe, a közös kódban felület marad (`BackupPlaces.own` és a `SafetyCopies` is ezt használja). Megőrzendő: előbb `.part` fájlba ír, utána nevez át.
5. **`PickedFile.read`/`write` → `suspend`:** megvalósítja `ContentFile` (Android), `DiskFile` (asztali), `CopyFile` (`SafetyCopies.kt`), `TextFile` (`UndoImportTest`); használja a `MarkdownExport`, a `DataPortabilityViewModel` és a `DataPortabilityScreen`.
6. **Apróságok:** `String.format` (`Fingerprint`, `CustomColorDialog`, `PracticeColorPicker`, `Countdown`), `Dispatchers.IO` (`SittingRecorder`, `AutoBackup`), `AtomicLong` (`SittingTimer`), `@Synchronized` (`SittingStore`), `@Volatile` (`Sync`), `getResourceAsStream` (`LicencesScreen`), `floorDiv` (`FormerCounts`), `UUID` (`PairingStore`: kötőjelek nélkül; `Journal`), `java.io.IOException` (`Sync`, `Relay`, `Invitation`).
7. **`update/`** → `jvmCommonMain`; előbb nézd meg, mi hivatkozik rá a közös kódból. **[kész]** A `GitHubRelease` és az `UpdateDownload` a `jvmCommonMain`-be került; a közös `UpdateStorage` felület és a `UpdateInstaller.install` szöveges úton (`String`) kapja a fájlt.
8. **`javax.inject`** kivétele: **[kész]** A `commonMain`-ből nincs `javax.inject` (sem `@Inject`, sem `@Singleton`, sem `@Qualifier`); az összeállítást az `AppGraph` végzi, Androidon az `AppGraphModule` adja a Hilt-nek. Az `app`-ban a Hilt és a `javax.inject` maradt, mert az activityk és a workerek még ezt használják.
9. Ellenőrzés: ne maradjon `java.`, `javax.`, `okhttp3` vagy `com.google.zxing` a `commonMain`-ben.

**Állapot (2026-12-27):** grep szerint a `shared/src/commonMain` és a `domain/src/commonMain` nem importál `java.*`/`javax.*` típust. A maradék találatok: a `kotlin.concurrent.Volatile` (közös típus) és az `androidx.datastore.core.IOException` (`MalaLog.kt`), ezek nem cserélendők. A `portability/BackupFolder.kt` és a `reminding/SittingDone.kt` `java.io.IOException`-hivatkozása már nincs meg, a régi jegyzet ezen a ponton elavult. Ebben a körben a 9. pont (a `java.*` ellenőrzés) volt a feladat; az 1–8. pontok nem változtak, a táblázat többi sora (Ktor, `cryptography-kotlin`, qrose, gzip) nyitva maradt, a `[ ]` jelölés ezért változatlan.

Amire figyelni kell:

- A tárolt időszövegek és a `setupKey` a Java `Instant.toString()` alakjára épülnek (0, 3, 6 vagy 9 tizedesjegy). A Kotliné várhatóan ugyanilyen, de **nincs teszttel igazolva**: kell rá egy.
- A `malaTime` alakja pontosan `<dátum>T00:00:00Z` marad.
- A `rememberSaveable` a kotlinx `LocalDate`-et és `YearMonth`-ot is menti; Androidon futás közben nincs kipróbálva.
- A fordító figyelmeztetése is hiba. A kotlinx-datetime-ban `day` kell a `dayOfMonth` helyett.

### Fordítás és teszt ezen a gépen

Windowson nincs Java; minden a WSL Debianban, Dockerben fut. Git Bashből (cseréld a célokat):

```sh
MSYS_NO_PATHCONV=1 wsl -d Debian -u root -- sh /mnt/c/Users/laszl/Documents/src/tawa/web-proba/gradle.sh :shared:desktopTest --tests '*SyncSampleTest'
```

- A szkript csak a változott fájlokat másolja át a `tawa-webwork` nevű konténerbe, és kiírja a fordítási hibákat. A teljes napló: `docker exec tawa-webwork cat /tmp/g.log` (WSL-ben). A `tawa-web-proba` képfájlt a `web-proba/build.sh` készíti.
- Az összes mostani ellenőrzés egy futásban: `:shared:desktopTest :desktop:test :app:testDebugUnitTest :shared:testAndroidHostTest :app:compileDebugAndroidTestKotlin detektMain --continue`
- Egyszerre egy Gradle fusson. Ha a WSL munka közben leáll, a konténer is; a következő futás újraindítja.
- A `tawa-webwork` konténer most le van állítva; a szkript elindítja. A munka végén a konténer és a kötet is törlendő. A `tawa-gradle` és a `tawa-android` kötet a rendes buildé is, azok maradnak.

## Alapelv: ami közös lehet, az közös

Ma a kb. 24 000 sorból kb. 18 300 közös (76%). A cél, hogy a `web` modulban csak az maradjon, amit a böngésző valóban másképp csinál.

**Hová kerül egy kód?** Az első megfelelő helyre:

1. **Közös** (`commonMain`): minden képernyő, szabály, adatkezelés és az app összeállítása.
2. **Közös Java-rész** (új `jvmCommonMain`): ami Androidon és asztali gépen azonos, de Java kell hozzá.
3. **Platformrész** (`androidMain`, `desktopMain`, `wasmJsMain`, `app`, `desktop`, `web`): csak vékony átkötés a rendszerhez, saját szabályok nélkül.

- Előbb olyan könyvtárat választunk, amely mindhárom platformon megy, és csak ennek hiányában írunk platformonkénti változatot.
- Csak azt emeljük közösbe, amit legalább két platform használ.
- Platformonként marad: Androidon az ébresztések, értesítések, háttérmunkák, Ne zavarjanak; asztali gépen a tálcaikon, automatikus indulás, felugró ablak, telepítő; weben a service worker és a telepítés.

## Munkaszabályok

- **Minden a `web-app-v1` ágon készül**, a `main` ághoz a merge-ig nem nyúlunk. Munka előtt ellenőrizni kell, hogy ez az ág aktív-e.
- **Csak helyi változatok:** a webes app a saját gépen, böngészőben fut. Fejlesztés közben nincs push, közzététel és kiadás.
- **Először a web.** Munka közben elég, ha a webes változat lefordul, és az érintett webes és közös tesztek zöldek; nem kell minden tesztet lefuttatni. Az androidos és az asztali appot a 6. lépésben nézzük össze a webbel. Ami csak azokat érinti (pl. az 1b és az 1c androidos és asztali pontjai, a régi adatbázisok próbája), addig ráér, de a merge előtt el kell készülnie.
- Két dolog nem várhat a végére: a titkosítás mintaadatait az átírás **előtt** kell rögzíteni, a tárolt kulcsok és táblák szerkezete pedig nem változhat.
- A „Kész, ha” feltételekből munka közben a webre vonatkozók számítanak, a többi a 6. lépésben.
- Lépésenként legalább egy commit.
- Egyszerre egy Gradle-build fut (13,8 GB RAM). A teljes tesztsor a 6. lépésben fut.
- A `main` változásai rendszeresen átkerülnek a `web-app-v1` ágba.
- Push, közzététel és merge csak László jóváhagyásával.
- A commitokba nem kerül `Co-Authored-By` sor.
- A `GuideTest.kt` nem ehhez a munkához tartozik; 2026-12-26 óta a `main` ágon van, onnan kerül át.

## 0. Helyi próba

- [x] Külön kis próbaoldal, a Tawa kódjának módosítása nélkül: Kotlin/Wasm és Compose, magyar szövegbevitel, görgetés, gong gombnyomásra, Room 3 adatbázis.
- [x] Helyi próba Chrome-ban és Firefoxban.
- [x] Értesítés nyitott lapnál, helyben (`localhost`).

**Kész, ha** a gépelés, a hang és az adatmentés mindkét böngészőben megbízható. **Ha nem, itt megállunk**, és újra döntünk.

**Vállalt kockázat:** iPhone-on ez még nem bizonyít semmit. Az iPhone-os próbához HTTPS-cím, vagyis közzététel kell, ezért a 6. lépésbe került. László külön kérésére előbb is elvégezhető ezzel a kis próbaoldallal.

**Eredmény (2026-12-27), a próbaoldal a `web-proba/` mappában:**

- Chrome-ban és Firefoxban, automatikus teszttel, minden pont működik billentyűzetről: ékezetes gépelés és javítás, görgetés, gong (mért hangjel, füllel még nem ellenőrizve), értesítés; az adat az újratöltés és a böngésző újraindítása után is megmarad.
- **Nyitott kockázat:** Chrome-ban a billentyűesemény nélkül érkező szöveg (ilyen lehet a képernyő-billentyűzet, a diktálás, az emojiválasztó) kurzormozgatás vagy törlés után néha rossz helyre kerül. Ez a Compose szövegmezőjének hibája lehet; valódi telefonon még nincs kipróbálva. A teszt figyelmeztetésként írja ki. Emiatt érdemes az iPhone-os próbát előrehozni.
- A `WebWorkerSQLiteDriver`-hez saját worker kell (`web-proba/worker/worker.js`). Az `opfs-sahpool` tárolót használja: nem kell hozzá külön HTTP-fejléc, de egyszerre csak egy lap nyithatja meg az adatbázist (lásd Web Locks, 3. lépés).
- Méret tömörítés nélkül: kb. 13 MB.

## 1. Java-függések cseréje

Az androidos és az asztali app működése nem változhat.

| Most | Helyette |
|---|---|
| `java.time` | `kotlinx-datetime`, `kotlin.time.Instant`; a dátumok kiírása platformonként |
| `Locale`, `Collator`, `NumberFormat` | egyetlen kis közös felület; egy Java- és egy webes (`Intl`) megvalósítás |
| `String.format` | közös Kotlin-kód |
| `javax.inject` (47 fájl) | nem kell: az összeállítást a közös `AppGraph` végzi (1b) |
| OkHttp (`sync/Relay.kt`) | Ktor |
| `javax.crypto`, `java.security` (`sync/SyncCipher.kt`, `Fingerprint.kt`) | `cryptography-kotlin` közös kódból |
| gzip | egy Java- és egy webes (`CompressionStream`) megvalósítás |
| ZXing (`sync/SyncDialogs.kt`) | közös QR-rajzoló (pl. `qrose`) |
| `java.io.File` (`portability/BackupFolder.kt`) | tárolófelület, platformonkénti megvalósítással |
| `Dispatchers.IO`, `AtomicLong`, `UUID`, `getResourceAsStream` | közös vagy platformonkénti megfelelő |

- [x] A `domain` modul többplatformos lesz.
- [x] **Előbb** rögzített mintaadatok a mostani titkosításból (kód, szobanév, titkosított üzenet), és csak utána az átírás (`SyncSampleTest`). A régi és az új appoknak érteniük kell egymást.
- [x] `java.time`, `Locale`, `Collator`, `NumberFormat` kiváltása a `shared` közös kódjában.
- [ ] A táblázat többi sora (lásd „Átadás”).
- [x] A böngésző titkosítása aszinkron, ezért a `SyncSecret` `room`, `seal` és `open` tagja `suspend` lesz, a hívóikkal együtt.
- [x] A `PickedFile.read` és `write` is `suspend` lesz.
- [x] Az `update` csomag a közös Java-részbe kerül, webre nem fordul.

### 1b. További közös részek

- [ ] **Összeállítás:** az asztali `AppGraph.kt` platformfüggetlen része közös `AppGraph` lesz; a platformok csak a saját részeiket adják át neki. Az asztali és a webes app közvetlenül ezt használja. Androidon a Hilt marad az activityk és a háttérmunkák miatt, de a közös objektumokat ettől az `AppGraph`-tól kapja.
  - **Részben kész (2026-12-27):** a közös `AppGraph` a `shared/…/core/di/AppGraph.kt`-ben van, a platformrészeket az `AppParts` felületen kapja. Az asztali `DesktopParts` (`desktop/…/DesktopParts.kt`) adja a fájlokat, a hangot, a felugró ablakokat, a jelzéseket és a desktop-beállításokat; a `DesktopReminders` (`Reminders.kt`) a figyelő ciklust és a válaszokat. Az asztali app és a teszt-app ezt használja. Ellenőrizve: `:desktop:test` 169/169, `:shared:testAndroidHostTest` 119/119, `SyncSampleTest` 4/4, `:app:compileDebugKotlin` lefordul.
  - **Nyitva:** (1) Android: a közös objektumokat (`AppGraphModule`) és a ViewModeleket már az `AppGraph` adja; a platformrészeket (`AndroidAppParts`) és az Android-osztályokat (activityk, workerek) még a Hilt. (2) A `ReminderLoop`, `ReminderAnswers`, `PopupNotices`, `LoopAlarms` közösek lettek (az „Emlékeztetők” pont), a `DesktopReminders` csak bekötés. (3) A `DesktopSettings`, `DesktopTextSource`, `Autostart`, `Gong` és a `updateInstaller` még a desktopon van; a `DesktopSittingSignals` közösbe került (Jelzések pont) (Beállítások, Szövegek, Jelzések pontok). (4) **Kész (2026-12-27):** a `DatabaseModule` DAO-szolgáltatói és a `DataStoreModule` `SettingsBackup`-szolgáltatója törölve (grep: senki nem kérte őket; commit `bfaa348`). Az adatbázis- és a beállítás-DataStore-szolgáltató maradt. (5) A `shared` teljes `desktopTest`-je és az `:app:testDebugUnitTest` a ViewModel-lépés után lefutott (lásd a ViewModelek pontot).
- [ ] **Beállítások:** a `DesktopSettings` nyelv- és témaválasztása, valamint a hozzá tartozó sorok a `WindowsSettings.kt`-ből közösbe kerülnek. A tárolt kulcsok (`windows_language`, `windows_theme`) neve nem változik, hogy a mostani beállítások és mentések megmaradjanak. Az első olvasás `runBlocking` helyett `suspend`.
  - **Félkész (2026-12-27):** a `ThemeChoice`, a nyelv- és témakulcsok, az olvasásuk és a mentési kulcsok közösek (`core/ui/AppChoices.kt`, teszt: `AppChoicesTest`, commonTest). A `DesktopSettings` ezt használja; a `paused` és a `reminderGong` asztali marad.
  - **Félkész, 2. kör (2026-12-27):** a `ThemeRow` (sor és választó) közös (`core/ui/ThemeRow.kt`), a téma szövegei a közös `strings.xml`-ben vannak (`settings_theme`, `settings_theme_system`, `settings_theme_light`, `settings_theme_dark`); a nyelv- és témaírás a közös `AppChoicesStore`-ban van, a `DesktopSettings` ezt hívja. A `WindowsSettings.kt` már csak a saját sorait tartalmazza. Ellenőrizve: `:shared:desktopTest` (AppChoicesTest 3/3), `:desktop:test --tests '*Settings*'`, `:app:compileDebugKotlin`.
  - **Nyitva (1b-C2 jegyzet):** (a) a `DesktopSettings.choices` még `runBlocking`-gal olvas a konstruktorában. Nem `suspend`-re javítható, mert a hívói nem suspend-ek: `runDesktop` és a `DesktopParts` konstruálása, a `DesktopTextSource.current()` (Compose-ban szinkron hívás), és a tesztek. A `runBlocking` így csak a belépési ponton maradhat, ha egyszer közös `open()` függvény lesz belőle. Újraellenőrizve (2026-12-27): a hívók változatlanul nem suspend-ek, ezért nem javítottam; nagy átalakítás nélkül nem megy. (b) A `paused` és a `reminderGong` asztali marad.
- [x] **Az app kerete:** a `WindowContent` közös része `AppFrame` (`shared/…/core/ui/AppFrame.kt`): az `AppViewModels`, a `LocalUriHandler`, a `LocalViewModelFactory`, a `BackHandlers` és a `LocalMessageBar` átadása, és a `TawaApp` a közös `AppSettings`-szel. A `BackHandlers` osztály és a `LocalBackHandlers`, `LocalMessageBar` `commonMain`-ben van; a téma (`ChosenTheme`, `theme/ChosenTheme.kt`) is közös, a rendszer sötét beállítását az asztali oldal adja (Linuxon a `LinuxTheme`). Platformon maradt: az Esc-gomb bekötése a `Window`-hoz (`onKeyEvent`), az ablakkezelés, és az asztali `BackHandler` megvalósítása. Ellenőrizve: `:desktop:test --tests '*Screens*'` és `:app:compileDebugKotlin`.
- [x] **Szövegek:** a két `strings.xml`-ből fordításkor Kotlin-kód készül a `commonDirectory`-ba (`TextNames.kt` és az új `TextValues.kt`, magyar a hiányzó angol szövegekre esik vissza). A `ValueTexts` közös osztály a szövegeket adja; a `formatText` a `String.format`-ot a `jvmCommonMain`-ben hívja (`expect`/`actual`). A `XmlTexts` és a `copyDesktopResources` a `strings.xml`-t már nem másolja a jarba. Az Android szöveg-azonosítói (`TextIds.kt`) és a kulcsnevek változatlanok. Ellenőrizve: `ValueTextsTest` 3/3 (`:shared:desktopTest`, `:shared:testAndroidHostTest`).
- [x] **Emlékeztetők:** a `Reminders.kt` platformfüggetlen része (`LoopAlarms`, `ReminderLoop`, `ReminderAnswers`, `PopupNotices`, `Notice`) közösbe került: `shared/…/reminding/ReminderLoop.kt`. Az asztali és a webes app ugyanazt a figyelő ciklust használja, csak a megjelenítés más. A `DesktopReminders` az asztali bekötés maradt. Ellenőrizve: `:desktop:test --tests '*Reminder*'` (ReminderLoopTest 11/11), `:app:compileDebugKotlin` lefordul.
- [x] **Jelzések futó appnál:** a `DesktopSittingSignals` közösbe került `OpenAppSittingSignals` néven (`shared/…/reminding/OpenAppSittingSignals.kt`); a `Gong`-ot és a `keepAwake`-et a platform adja át. Az `AndroidSittingSignals` marad, mert ébresztésekkel zárolt telefonon is szól. Ellenőrizve: `:desktop:test --tests '*Sitting*'`, `:shared:desktopTest --tests '*SyncSampleTest'`, `:shared:testAndroidHostTest` (119/119).
- [x] **ViewModelek:** a közös `AppGraph` hozza létre őket mindenhol. Androidon megszűnt a `ViewModelModule` és a `HiltViewModelFactory`; az `AppGraphModule` (app) adja a Hiltnek a `ViewModelProvider.Factory`-t, az `AppGraph` pedig a ViewModeleket. (2026-12-27: `:shared:desktopTest` 124/124, `:shared:testAndroidHostTest` 119/119, `:desktop:test` 169/169, `:app:testDebugUnitTest` 140/140, `:app:compileDebugKotlin` lefordul.)
  - Megjegyzés: a közös osztályokat az `AppGraph` egyszer hozza létre, így Androidon is egy példány van belőlük (korábban a nem `@Singleton` osztályokból Hilt minden injektáláshoz újat adott). Ezt eszközön még nem próbáltuk.
- [x] **Értesítési engedély:** a *Ma* képernyő üzenetsávja és a bevezető gombja (`TodayBanners`, `OnboardingPermissionAction`) közös megjelenést kap; platformonként csak az engedély lekérdezése és kérése más. A pontos ébresztés engedélye Androidon marad. Az asztali appban továbbra sem jelenik meg egyik sem. Előbb át kell nézni, pontosan mennyi vihető át.
  - **Kész (2026-12-27):** a `TodayPermissionBanners`, a `NotificationPermissionBanner`, az `OnboardingPermissionAction` és az `OnboardingAskButton` a `commonMain`-ben van. Platformonként csak két `@Composable` függvény marad (`reminding/NotificationPermissionRequest.kt`): `rememberNotificationPermissionRequest` (az Android-engedélykérés) és `rememberNotificationSettingsOpener` (az értesítési beállítások). Az `ExactAlarmBanner` és az `OnboardingExactAlarmAction` Androidon marad; az asztali oldal üres. Az asztali appban a közös sáv nem jelenik meg, mert az engedély `NOT_APPLICABLE`, az ébresztési engedély pedig mindig igaz. Ellenőrizve: `:shared:desktopTest --tests '*SyncSampleTest'` (4/4), `:shared:testAndroidHostTest` (teljes, zöld), `:desktop:test --tests '*Screens*' --tests '*Reminder*'` (25/25), `:app:compileDebugKotlin` lefordul. Nincs új Compose-teszt a közös UI-ra: a `commonTest` nem tartalmaz Compose UI-tesztet.
- [ ] **Asztali szövegek:** a `WindowsTexts.kt`-ből a webnek is kellő szövegek (pl. a téma választása) a két közös `strings.xml`-be kerülnek. A csak asztali szövegek (tálcaikon, automatikus indulás) maradnak.
  - **Részben kész (2026-12-27):** a téma szövegei (`theme`, `themeLight`, `themeDark`) átkerültek a közös `strings.xml`-be; az `OwnTexts.themeSystem` a Windows-os (`Mint a Windowsé`) és Linux-os szöveg maradt. **Nyitva:** a többi `OwnTexts` mező (`reminderGong`, `sittingGong`, `sittingGongSupporting`, `pause`, `pauseSwitch`, `pausedTooltip`, `close`) még asztali; nincs felmérve, melyik kell a webnek. A tálcaszöveg és az automatikus indulás marad. Állapot (2026-12-27): ebben a körben nem változott; a felmérés a webes oldal bekötésekor esedékes.
- [ ] **Tesztek:** a `desktop/src/test` közös működést vizsgáló tesztjei `commonTest`-be kerülnek, és a webes célplatform bekapcsolása után ott is futnak.
  - **Nyitva (1b-D jegyzet, 2026-12-27):** egyetlen `desktop/src/test` teszt sem került át, mert mindegyik a desktop `TestApp`-et, a `SyncDevices` alaposztályt (amely `TestApp`-et használ), `TemporaryFolder`-t, `java.*`, AWT vagy `javax.sound` elemeket, Compose desktop UI-tesztet, mockwebserver-t vagy OkHttp-t használ. A közös működést vizsgáló tesztek, amelyek a `TestApp`-re épülnek (`ReminderLoopTest`, `SlotSittingsTest`, `OpenPracticeTest`, `PracticeOrderTest`, `SyncTest`, `UntimedSyncTest`), a commonTest-es teszt-app elkészülte után vihetők át; addig a nevük és tartalmuk változatlan marad a desktop tesztkészletben. **Állapot (2026-12-27): nyitva, nem vittünk át egyetlen tesztet sem.** A `:desktop:test` 169/169 zöld (a két ViewModel-takarítási hiba javítva, commit `949e801`).

Az 1b és az 1c pontjai külön commitok, hogy hiba esetén egyenként visszavonhatók legyenek.

**Kész, ha** a teljes tesztsor zöld, a régi beállítások megmaradnak, és a mintaadatokat a régi és az új kód egyformán kezeli.

### 1c. Gomb nélküli értesítés, közös kérdés

Az emlékeztetőre mindenhol ugyanaz a közös képernyőelem kérdez rá: *Igen* (időre végzett gyakorlatnál *Kezdem*), *Nem*, *Később*.

- [x] **Közös kérdés** a `shared` modulban, a közös `ReminderAnswers`-szel. (`reminding/ReminderQuestion.kt`: `ReminderQuestion`, `ReminderAnswerRow`, `ReminderQuestionDialog`; teszt: `ReminderQuestionTest` 6/6 a `commonTest`-ben.) *Igen*: a közös időmérő indul, a közös málakérdés jön, vagy feljegyzi, hogy megvolt. *Nem*: elengedi az időpontot. *Később*: nyitva hagyja az *Emlékeztetők* képernyőn.
- [x] **Android:** az értesítésen csak a gyakorlat neve van, gombok nélkül. Koppintásra a `MainActivity` nyílik meg az adott időpont kérdésével. A *Később* leveszi az értesítést; az elhúzás ugyanúgy nyitva hagyja az időpontot.
- [x] Ha az időpontra közben máshol válaszoltak, vagy a gyakorlatot törölték, nincs kérdés, csak az *Emlékeztetők* képernyő. Több nyitott értesítésnél mindig a megkoppintott kérdése jelenik meg.
- [x] Androidon megszűnik: `TimerActivity`, `MalaCountActivity`, `ActionReceiver`, `AnswerWorker` (kb. 350 sor). Az első három az `AndroidManifest.xml`-ből is kikerül. Az `ActionIntentContract` időpont-azonosítói maradnak, mert az `AlarmScheduler` és a `ReminderFire…` osztályok használják őket.
- [x] Frissítés után egy régi, még kint lévő gombos értesítés nem okozhat hibát. (A megnyitáskor a `NotificationPoster.refreshOldNotifications` a gombos értesítéseket gomb nélkül posztolja újra; nincs eszközön próbálva.)
- [x] A válasz utáni rövid szinkron megmarad (a `MainActivity` bezáráskor már ma is elindítja).
- [x] **Asztali gép:** a jobb alsó felugró ablak marad, mert a válaszig kint van, de a közös kérdést mutatja a saját gombsora helyett.
- [ ] **Web, nyitott appnál:** a megadott időben megjelenik a közös kérdés, és az app megpróbál rendszerértesítést is küldeni a gyakorlat nevével, a service workeren át. Koppintásra az adott időpont kérdése jön elő. Az engedélyt csak akkor kéri, amikor a felhasználó bekapcsolja az értesítéseket. Engedély nélkül vagy hibánál a kérdés akkor is megjelenik.
- [ ] **Web, bezárt vagy háttérben felfüggesztett appnál:** nincs értesítés. Megnyitáskor és az appba visszatérve a figyelő ciklus újraszámol, és a közös kérdés jelenik meg a már esedékes, megválaszolatlan mai időpontokra, egymás után; a *Később* után ugyanarra aznap nem kérdez rá újra magától. A beállításnál rövid szöveg mondja el, hogy az app csak nyitva tud szólni.
- [x] Az érintett androidos és asztali tesztek átírása; a kérdés tesztjei `commonTest`-be kerülnek. (Az androidos műszeres tesztek csak lefordultak, eszközön nem futottak; a `CoreFlowE2ETest` sitting-végi ellenőrzése még nincs átírva, ezt a `TODO` jelöli.)

**1c állapot (2026-12-27):** az asztali és közös részek kész, a webes pontok (nyitott és bezárt app) a 3. lépésben vannak, ezért nyitva. Ellenőrizve: `:shared:desktopTest --tests '*SyncSampleTest' --tests '*ReminderQuestionTest'` (4 + 6 zöld), `:shared:testAndroidHostTest` (128, mind zöld), `:desktop:test --tests '*Reminder*' --tests '*Screens*'` (ReminderLoopTest 11, ScreensTest 12, UpdateScreensTest 2, mind zöld), `:app:compileDebugKotlin`, `:app:compileDebugUnitTestKotlin`, `:app:compileDebugAndroidTestKotlin` (mind lefordul). **Nincs eszközön próbálva:** zárolt telefon, értesítés megjelenése, koppintás, a régi gombos értesítés, az elhúzás. A `Kész, ha` feltétele a 6. lépésig nincs igazolva.

Ezzel Androidon a *Nem* egy koppintással több, és a válaszhoz mindig meg kell nyitni az appot.

**Kész, ha** mindhárom gyakorlatfajtánál, zárolt telefonról és nyitott appnál is a megfelelő kérdés jelenik meg, és a válasz helyesen rögzül.

## 2. Room 3

- [x] Átállás Room 2.8.4-ről (`androidx.room3`); a táblák szerkezete nem változik, új migráció nem kell.
  - Room 3.0.3 a Google Mavenről jön (`dl.google.com/dl/android/maven2`), nem a Maven Centralról: a `repo1.maven.org/maven2/androidx/room3/` 404-et ad, ez így várható. Kotlin 2.4.10 és KSP 2.3.11 mellett lefordul (a `web-proba` is ezt használja).
  - Változott: `gradle/libs.versions.toml` (`room3`, `androidx-room3-*`, `room3` plugin), a `shared`, `app` és gyökér Gradle-fájl, a `room3 { schemaDirectory }`. A `room-ktx` megszűnt (a Room 3-ban nincs külön `room3-ktx`).
  - A `shared/schemas/*.json` fájlok nem változtak: az exportált séma és az identitáshash (`844cc760…`) azonos a régivel.
  - Az `inTransaction` egyetlen közös függvénye miatt a `Transaction.android.kt` és a `Transaction.desktop.kt` törölve.
- [x] Az `inTransaction` egyetlen közös függvény lesz (`commonMain/…/core/data/Transaction.kt`, `useWriterConnection` + `immediateTransaction`); platformonként csak az adatbázis megnyitása marad.
  - **Viselkedésváltozás Androidon:** ott eddig `withTransaction` volt, most `immediateTransaction` (az írászár már a tranzakció elején foglalódik). Asztali gépen nincs változás.
  - A `withTransaction` a Room 3-ban nincs meg, ezért az androidos teszt-előkészítő (`PracticeRepositoryTestFixture`) már az `inTransaction`-t használja.
- [x] Teszt mind a négy adatbázis-verzióról (1–4): `shared/src/desktopTest/…/core/data/DesktopDatabaseTest.kt`. Az 1–3-as tesztek már a régi kódban is megvoltak (a sémát a `shared/schemas` JSON-jából építik, a migrációk lefutnak). Ehhez került a 4-es verzió adatteszt és a „friss adatbázis identitáshasha = a 4-es séma exportált hasha” teszt. **Csak asztali gépen futott le**, és nincs külön teszt, amely a régi adatbázis-fájlt olvassa; a `MigrationTest` (`app/src/androidTest`) nem futott.
- [ ] Próba valódi androidos és windowsos adatbázis **másolatával**. **Nincs elvégezve:** ezt a gépen nem lehet megcsinálni, sem emulátor, sem valódi telefon vagy Windows-os régi `tawa.db` nélkül. Amíg ez nincs, nem állítható, hogy a régi felhasználói adatbázisok megnyílnak.

**Kész, ha** minden régi adatbázis adatvesztés nélkül megnyílik. **Ez a legkockázatosabb lépés a mostani felhasználóknak.** Az asztali részt a fenti tesztek fedik; az Android és a valódi másolatok ellenőrzése nyitva.

## 3. Webes célplatform

- [x] `wasmJs` a `shared` és a `domain` modulban (**3a kész**: mindkettő lefordul); új, vékony `web` modul, amely a közös `AppGraph`-ot és keretet indítja el (**3b kész**, csak fordítva; lásd lent).
- [ ] A `Platform.kt` és a többi `expect` webes megvalósítása (**3a**: minden `expect`-nek van `wasmJsMain` megvalósítása, de a legtöbb még csak `notYetOnWeb` hibát ad; lásd lent).
- [x] Adatbázis: `WebWorkerSQLiteDriver`, OPFS. Beállítások: DataStore, tartós tárhellyel. Tartós tárhely kérése (`navigator.storage.persist`). (**3b**: fordul; böngészőben még nem próbálták.)
- [x] Egyszerre csak egy lap használhatja az adatokat (Web Locks); a második lap ezt kiírja. (**3b**: fordul; böngészőben még nem próbálták.)
- [x] Az időmérő valós órából számol, hogy háttérből visszatérve is pontos legyen. A futó ülés adatai is megmaradnak (`SittingDisk`). (**3c**: fordul; böngészőben nem próbálták; lásd a 3c állapotot.)
- [x] Gong a meglévő hangfájlokból; az első érintés engedélyezi a hangot. (**3c**: fordul; hangot még nem hallottak.)
- [ ] Ébren tartott képernyő, fájlmentés és -megnyitás, megosztás, vágólap. (**3c**: mind megvan, kivéve a mappaválasztás mentéshez: a `BackupPlaces` még `NoBackupPlaces`; lásd a 3c állapotot.)

**3a állapot (2026-12-27):** a `shared` `wasmJs` célra lefordul (`:shared:compileKotlinWasmJs` 0 hiba; `:domain:compileKotlinWasmJs` zöld). A `shared/build.gradle.kts`-ben a `wasmJs { browser() }`, a `kspWasmJs` és a `wasmJsMain` (`ktor-client-js`) került be; a `gradle/libs.versions.toml`-ben a `ktor-client-js`. Verziók változatlanok (Kotlin 2.4.10, Compose 1.12.0, Room 3.0.3).
- A közös kódban a JVM-only részek kiestek: `MutableMap.merge` → `addTo` (`core/MutableMaps.kt`; `ExtraScan`, `MalaCounts`); `toSortedMap` → rendezés kulcs szerint (`PracticePeriod.kt`, ugyanaz a sorrend); `Dispatchers.IO` → `ioDispatcher` (`core/IoDispatcher.kt`: JVM `Dispatchers.IO`, a `jvmCommonMain`-ben; web `Dispatchers.Default`, `wasmJsMain`-ben). Az Androidon és asztalon ez nem változik.
- **Valódi web-megvalósítás már van:** `Lock` (egy szál), `elapsedMillis` (falióra, mint asztalon), `Storable`, `formatText` (a szövegekben csak `%n$s` és `%n$d` van), `currentTexts` (`LocalTexts`, mint asztalon), a relay-motor (`Js`), és az üres pontos-ébresztési elemek (mint asztalon: `OnboardingExactAlarmAction`, `ExactAlarmNotice`, `ExactAlarmBanner`), `VolumeButtons` (nincs hangerőgomb-számlálás a weben), `hasVolumeButtons = false`.
- **Még csak `notYetOnWeb` (`core/NotYetOnWeb.kt`) hibát dob, a hiba neve megmondja, mi hiányzik:** `BackHandler`, `KeepScreenOn` (3b), `is24HourClock`, `appVersion`, `rememberMessageBar`, `rememberTextSharing`, `rememberTextCopying`, a három fájlválasztó (3b/3c), `installedBuild`, `bundledText` (licencszöveg, 3b), az `AppLocale` hat függvénye (`Intl`, 3c), a `gzip`/`gunzip` (`CompressionStream`, 3c; a szinkronhoz kell, 5), `rememberNotificationPermissionRequest` és `rememberNotificationSettingsOpener` (3c, az értesítések bekapcsolásakor).
- **Nincs még:** a `commonTest` `kotlin("test-junit")` függősége JVM-only, így `:shared:wasmJsTest` nem fordul (a webes tesztek a 3b-ben jönnek, előbb ezt kell kicserélni). A `WebWorkerSQLiteDriver` (`sqlite-web`) és az adatbázis-megnyitás a 3b-ben elkészült (`shared/…/core/data/WebDatabase.kt`); a webes DataStore is (lásd a 3b állapotot).

**3b állapot (2026-12-27):** a `web` modul (`web/build.gradle.kts`; a `settings.gradle.kts`-ben csak az `include(":web")` került be) a közös `AppGraph`-ot építi `WebParts`-szal, és az `AppFrame`-et rakja a `ComposeViewport`-ba. A `:web:compileKotlinWasmJs` és a `:shared:compileKotlinWasmJs` lefordul. **Csak fordítva, böngészőben nem próbálva:**
- Adatbázis: `AppDatabase.open(worker)` (`shared/…/core/data/WebDatabase.kt`), `WebWorkerSQLiteDriver`, a worker a `web/worker/` npm-csomag (`tawa-worker`, `opfs-sahpool`). A fájl neve (`tawa.db`), a séma és a migrációk változatlanok.
- Egy lap: `web/…/DataLock.kt`, Web Lock `tawa-data`. A második lap a `web_other_tab` szöveget mutatja (`strings.xml`, magyarul és angolul). Lock nélküli (nem biztonságos) lapon beengedi.
- Beállítások: DataStore, a kulcsok neve változatlan (`windows_language`, `windows_theme`). Tárolás a `localStorage`-ban JSON-ként (`web/…/BrowserPreferences.kt`), mert a DataStore böngészős fájlrendszere nincs. A `navigator.storage.persist()` indulásnál kérődik, eredményét nem várja meg.
- Nyelv és téma: `WebSettings` (a közös `AppChoices`), a szövegek `WebTexts`.

**Még hátravan a 3b után (szándékosan nem készült el):**
- **Futó ülés:** a `SittingDisk` memóriában van (`MemorySittingDisk`), újratöltéskor elvész. → a 3. lista 4. pontja (`SittingDisk`).
- **Gong:** csendes (`SilentSound`), az ülés jelzése nem szól. → 3d.
- **Beállítások képernyő:** üres (`AppSettings.screen = {}`), nincs nyelv- és témaválasztó sor. → 3c.
- **Emlékeztető-ciklus:** a `graph.tick()` és a figyelő ciklus nem fut, így az 1c webes pontjai (nyitott és bezárt app) nincsenek kész. Az értesítési engedély `NOT_APPLICABLE`, a sávok nem jelennek meg. → 1c, 3c.
- **Mentés:** `NoBackupPlaces` (nem ír, nem olvas). → fájlmentés (3c).
- **Frissítés:** `LatestRelease` nincs, `NoInstaller`. → 4.
- **Szinkron:** `sync.run()` nincs hívva. → 5.
- **Megmaradt stubok** (`notYetOnWeb`, változatlanok): `BackHandler`, `KeepScreenOn`, `is24HourClock`, `appVersion`, `rememberMessageBar`, `rememberTextSharing`, `rememberTextCopying`, a három fájlválasztó, `installedBuild`, `bundledText`, az `AppLocale` hat függvénye, `gzip`/`gunzip`, a két értesítési függvény. A képernyők megjelenítésekor ezek hibát dobhatnak, ezért a teljes app a böngészőben még nem használható (3c, 3d).
- **Nincs ellenőrizve:** a `tawa-worker` webpack-csomagolása (`wasmJsBrowserDistribution` nem futott), a második lap üzenete, az adatmegmaradás és a `localStorage`-os DataStore futás közben, a tárhely-kérés.

**3c állapot (2026-12-27):** a webes megvalósítások elkészültek, a `:shared:compileKotlinWasmJs` és a `:web:compileKotlinWasmJs` 0 hibával lefordul, a `:web:wasmJsProcessResources` a hangfájlokat is kimásolja. **Csak fordítva és JVM-tesztekkel ellenőrizve, böngészőben nem próbálva.**
- **Időmérő:** a `elapsedMillis` már a falióra volt (asztali módon). Az ülés adata a `LocalStorageSittingDisk`-ben van (`localStorage`, kulcs `tawa.sitting-<név>`), így újratöltés után megmarad. **Nincs ellenőrizve:** háttérfülön a figyelő ciklus lassulhat, így a vége jelzése később szólhat.
- **Gong:** `web/…/BrowserGong.kt`, Web Audio API. A hangfájlokat a `web/build.gradle.kts` másolja az `app/src/main/res/raw` mappából. Az első koppintás vagy billentyű engedélyezi a hangot; addig, vagy ha a böngészőben nincs Web Audio, csendes marad. **Nincs hallva.**
- **Ébren tartás:** `KeepScreenOn` a Screen Wake Lock API-val (`shared/…/BrowserScreen.wasmJs.kt`), a visszatéréskor újrakéri. Az ülés közbeni `keepAwake` (`WebParts`) üres: az időmérő képernyő a `KeepScreenOn`-nal tartja ébren. **Nincs ellenőrizve.**
- **Fájlok, megosztás, vágólap:** mentés letöltésként (`Blob`-link, a böngésző dönti el a helyet), megnyitás `input type=file`-lal, megosztás a `navigator.share`-rel, ha nincs, vágólapra másolás; vágólap a `navigator.clipboard`-dal, az üzenet csak sikeres másolás után. A `rememberMessageBar` a közös `LocalMessageBar`. **Nincs ellenőrizve böngészőben.**
- **Mappaválasztás:** `showDirectoryPicker` (csak Chrome-ban van), a mappa neve lesz a cím. A `BackupPlaces` még `NoBackupPlaces`: az automatikus mentés így nem ír mappába. Ez a fájlmentés hátralévő része (IndexedDB-ben kellene a mappa-hivatkozást tartani).

**Még nem készült el (szándékosan, nem a 3c-hez tartozik):** `BackHandler`, `is24HourClock`, `appVersion`, `installedBuild`, `bundledText`, az `AppLocale` hat függvénye (`Intl`), a `gzip`/`gunzip` (5), a két értesítési függvény (3c-ben, de a 3c listáján nem szerepelt), a `BackupPlaces`, a beállítások képernyő és a gong a 3d-hez.

**3d állapot (2026-12-27):** a böngészős megvalósítások megvannak, a `:web:wasmJsBrowserDistribution` lefordul (0 hiba).
- **Kicserélt stubok:** `BackHandler` (üres: a böngésző vissza gombja kilép az oldalról; a history API később), `is24HourClock` (Intl `hourCycle`), `appVersion` (üres), `installedBuild` (`null`, mint a forrásból futó appnál; a verziót a 4. lépés adja), `bundledText` (szinkron XHR a `tawa/` fájlokra, amelyeket a `web/build.gradle.kts` másol), az `AppLocale` hat függvénye (Intl), `gzip`/`gunzip` (CompressionStream/DecompressionStream), a két értesítési függvény (üres, mint asztalon). A `NotYetOnWeb.kt` törölve.
- **Build-javítások:** (1) a `commonTest` JUnit/mockk-függőségei akadályozták a wasm npm-telepítést: hat tesztfájl a `jvmCommonTest`-be került, a `commonTest` csak `kotlin("test")`-et használ; a JVM-tesztek változatlanok (desktop `SyncSampleTest` 4/4, Android host 128/128 zöld). (2) A `settings.gradle.kts` `repositoriesMode`-ja `FAIL_ON_PROJECT_REPOS` → `PREFER_PROJECT`, mert a Kotlin Node-letöltője projektszintű tárolót ad hozzá; más modul nem deklarál tárolót. Ezt a változást érdemes átnézni.
- **Böngészős indulás (3d javítás, 2026-12-27):** a hiba oka: a `DataStoreFactory.create(storage, …)` wasm-on `NotImplementedError`-t dob (a Storage-alapú változat nincs megvalósítva), így az egyedi `localStorage`-Storage sem segített. A `BrowserPreferences.kt` most saját `DataStore<Preferences>`-t valósít meg: a beállítások memóriában vannak, és a `localStorage` `tawa.settings` kulcsába íródnak ugyanazzal a JSON-alakkal, ugyanazokkal a kulcsnevekkel. A `browserPreferences()` már nem kap `scope`-ot (`Main.kt`). Ellenőrzés: `:web:wasmJsBrowserDistribution` (a fejlesztői és a termelési build külön-külön fordult le; egy hívásban a `wasmJsProductionExecutableCompileSync` implicit-függőség hibát ad, ezért külön kell futtatni). Böngészőben (Chromium, helyi statikus szerver) a lap elindul, a kezdőképernyő szövege megjelenik („Először is vedd fel a gyakorlataidat!”), a konzolban hiba nincs, és a `tawa.settings` kulcs a várt formában létrejött. **Még nincs ellenőrizve:** a beállítások újratöltés utáni megmaradása, a nyelv- és témaváltás, az adatbázis és a gong.
- **Még nyitva:** (a `BackHandler` history API-val és a beállítás-képernyő kész, lásd 4. állapot 2) a `BackupPlaces` (`NoBackupPlaces`), a `wasmJsTest` futtatása; a szinkron, a frissítés és a mentés stubjai (`LatestRelease`, `NoInstaller`, `NoUpdateStorage`) a 4. és 5. lépésben.

**3e állapot (2026-12-27, időmérő jelzései):**
- **Jelzés és hang:** a weben a jelzés-sor üres volt (`SignalSettings(chosen = { null }, rows = {})`), ezért csak az intervallum-gong látszott. Most `webSignal()` (`web/…/WebSignals.kt`) adja ugyanazokat a sorokat, mint a telefon: „Kezdő és záró jelzés”, „Kezdő hang”, „Záró hang”. A kulcsok ugyanazok (`SetupChoices.signal`, `startSound`, `endSound`). A sor közös (`shared/…/SittingSignalRow.kt`); az Android-os `PhoneSittingSettings.kt` saját, azonos példánya változatlan. A `ChimeSignals` a jelzés szerint szól, a böngészőben nincs rezgés, ezért a „Rezgés” választás néma.
- **Gong:** a hangfájlnevek egyeznek a `GongSound.file` értékekkel, a fájlok 200-as válasszal jönnek és Chrome dekódolja őket. A hangválasztó párbeszéd hiánya volt az oka. A `play` most a hang felébresztését is megkísérli, mielőtt eldönti, hogy szól-e (3 másodpercen belül).
- **Chrome-ban ellenőrizve (headless, friss profil):** a párbeszédben a „Gong” választás betölti a `gong.wav`-ot, a hang fut (`running`), a kezdő jelzés a `chime.wav`-ot. **Nincs ellenőrizve:** Safari, iPhone, a záró jel és a rezgés.

**Kész, ha** a gyakorlatok, az időmérő, a malaszámláló, a statisztika és a mentés Chrome-ban és Firefoxban működik.

## 4. Telepíthető app

- [x] Manifest, ikonok, teljes képernyő, kijelzőkivágás kezelése. (**4. állapot**: kész, iPhone-on nincs kipróbálva.)
- [x] Service worker: internet nélkül is indul; új verziónál frissítést ajánl. (**4. állapot**: Chrome-ban ellenőrizve, repülőgép módot nem.)
- [x] Telepítési útmutató iPhone-ra (Megosztás → Főképernyőhöz adás), **még az első adatbevitel előtt**: a Safari törölheti a nem telepített oldal adatait. (**4. állapot**: szöveg kész, telepítést nem próbálták.)
- [x] Időnként figyelmeztetés kézi mentésre. (**4. állapot**: 14 nap.)
- [x] Az értesítések be- és kikapcsolása látszik, a pontos ébresztések beállításai nem. (**4. állapot**: csak olvasható sor a beállításokban; **4. állapot 2:** a beállítás-képernyő megvan, a többi sorral együtt.)
- [x] Rejtve: Ne zavarjanak, hangerőgombos számlálás, automatikus mentés, saját frissítő. (**4. állapot**: nincs megvalósítva, és a weben nem látszik.)

**Kész, ha** telepítve, repülőgép módban is elindul, és frissítéskor megmaradnak az adatok. **Nincs ellenőrizve:** a telepítés és a repülőgép mód valódi eszközön, az adatmegmaradás frissítés után.

**4. állapot (2026-12-27):** a telepíthető réteg elkészült. A webes fordítás és a Chrome-os ellenőrzés zöld; iPhone-on és valódi eszközön nincs kipróbálva.
- **Manifest és ikonok:** `web/site/manifest.webmanifest` („Tawa”, `standalone`, színek: a `window_background` és az indítóikon háttere). Az ikonok (`web/site/icons/`: 192, 512, 180 px) a meglévő indítóikonból (`app/src/main/res/drawable/ic_launcher_foreground.xml`) készültek, nem helyőrzők. Az iOS-meta címkék, a `viewport-fit=cover` és az `env(safe-area-inset-*)` margó az `index.html`-ben van; a kijelzőkivágást a böngésző ebből kezeli.
- **Service worker:** `web/site/sw.js` sablon; a `web/build.gradle.kts` `siteWithServiceWorker` feladata a `web/build/site` mappába teszi a build fájljait, az ikonokat és a sablonból a `sw.js`-t. A gyorsítótár neve `tawa-<hash>`, a fájlok tartalmából; új build új gyorsítótár. Az új verzió várakozik; csak az `index.html` ajánlatának „Frissítés” gombjára aktiválódik, utána a lap egyszer újratölt. Nem kerül a gyorsítótárba a `.map` fájl.
- **Telepítési útmutató:** `web/…/WebNotices.kt`, a szöveg a `strings.xml`-ben (`web_install_text`, magyarul és angolul). Látszik, amíg az oldal nincs telepítve (`display-mode: standalone` és iOS-nél `navigator.standalone` nem igaz), és amíg a „Rendben” gombbal el nem rejtik (`tawa.install-guide-dismissed`).
- **Telepítési útmutató csak iPhone/iPod-on:** a `WebNotices.kt` `isIphone()` ellenőrzése a `navigator.userAgent`-ből dönt; asztali és Android böngészőben nem jelenik meg.
- **Mentési figyelmeztetés, N = 14 nap:** a közös kódban nincs „utolsó mentés” érték (az automatikus mentés 3c előtt nincs a weben), ezért a webes minimum: a letöltött mentés ideje a `tawa.last-backup` kulcsban (`shared/…/BrowserFiles.wasmJs.kt`). A figyelmeztetés akkor jelenik meg, ha az utolsó mentés, az első ellenőrzés vagy az utolsó elrejtés óta legalább 14 nap telt el (`tawa.backup-reminder`). Az első ellenőrzés indítja a számlálót, így új felhasználót nem zavar azonnal. A mentés képernyő a weben még nincs a beállításokban, ezért a figyelmeztetésnek nincs közvetlen gombja. (**4. állapot 2:** most van „Mentés” gomb.)
- **Értesítés-állapot:** a `WebSettingsScreen` egy sor: „Értesítések: kikapcsolva”. Nincs értesítés-kapcsoló a weben (3c és 3d nem kötötte be).
- **Rejtett elemek, ellenőrizve olvasással:** Ne zavarjanak (`SignalSettings.doNotDisturb` = `null`, így nem jelenik meg); hangerőgomb (`hasVolumeButtons = false`, a mantra-képernyő a koppintásos szöveget mutatja); automatikus mentés (`AutoBackupRow` csak a mentés képernyőn van, az a weben még nincs elérhető); saját frissítő (`LatestRelease { null }`, nincs frissítés-sáv).
- **Érintett közös kód:** a hat új szöveg a `shared/src/androidMain/res/values*/strings.xml`-ben (a `Str` enumot generálja); a `BrowserFiles.wasmJs.kt` írja a `tawa.last-backup` kulcsot. Kulcsok, adatbázis és Android/asztali viselkedés nem változott.
- **Ellenőrzés, ami lefutott:** `web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest --tests '*SyncSampleTest' :shared:testAndroidHostTest :app:compileDebugKotlin --continue`: BUILD SUCCESSFUL; a `SyncSampleTest` 4/4, az Android host tesztek 128/128 zöldek (friss eredmény). Chrome (headless): a service worker aktív, 22 fájl a gyorsítótárban; a szerver leállítása után újratöltés, az app elindul; új verziónál az ajánlat megjelenik, a frissítés után egy újratöltés; 15 napos szimulációnál a mentési figyelmeztetés megjelenik.
- **Ellenőrzés, ami nincs meg:** iPhone-on telepítés, repülőgép mód valódi eszközön, adatmegmaradás frissítés után, a beállítás-képernyő megjelenése böngészőben (csak fordítva), értesítés (a weben nincs). A beépített böngészőpanel nem engedi a service worker regisztrálását, ezért a teszt Chrome-mal, headless módban történt, ideiglenes szkriptekkel (nincs a repóban).
- **Nyitva a 4. után (a 4. állapot 2 után):** a mappaválasztás a mentéshez (3c, lásd lent), az értesítések valódi bekapcsolása a weben (1c, 3c), és a 6. lépés iPhone-os próbája.

**4. állapot 2 (2026-12-27):** a nem blokkoló nyitott pontok közül a következők készültek el.
- [x] **Beállítás-képernyő** (`web/…/WebNotices.kt`, `WebSettingsScreen`): a közös `SettingsScreen`, `GeneralSectionContent` (nyelv), `ThemeRow` (téma, a közös `AppChoicesStore`-ral), a mentés sora és az értesítés-állapot sora. A mentés sora a közös `BackupRoute`-ot nyitja meg, de nem útvonalként, hanem a web-app fölött (`WebApp`, `BackupOverlay`). A rejtett elemek (Ne zavarjanak, hangerő, automatikus mentés, saját frissítő) nincsenek a képernyőn. A `shared` `DataPortabilitySection` és `BackupRoute` kapott egy `showsAutoBackup` paramétert (alapértelmezés `true`, így Androidon és asztalon nem változik); a web `false`-szal hívja, mert a heti mappás mentés nincs a weben.
- [ ] **Mentés mappába:** nincs kész (lásd lent).
- [x] **Vissza gomb** (`shared/…/wasmJsMain/…/BrowserBack.wasmJs.kt`): a böngésző Vissza gombja a legutoljára megnyitott képernyőt zárja be, a `history.pushState` és a `popstate` segítségével. A képernyő saját gombjával zárva a saját előzményt eltávolítja. A `shared` `BackHandler` wasm-megvalósítása már nem üres.
- [x] **Mentés-emlékeztető gombja** (`WebNotices`): a sáv „Mentés” gombja megnyitja a mentés képernyőt, és a képernyő bezárása után újraszámol (mentés után a sáv eltűnik).
- **Ellenőrzés:** `web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest --tests '*SyncSampleTest' :shared:testAndroidHostTest :app:compileDebugKotlin --continue`: BUILD SUCCESSFUL, 0 hiba; `SyncSampleTest` 4/4, `testAndroidHostTest` 128/128 (friss eredmény). Chrome (headless, friss profil, helyi statikus szerver, a `web/build/site` másolata): nyelv angolra váltása és a felület angolul; téma sötétre; a beállításban a sorok (Nyelv, Megjelenés, Mentés és visszatöltés, értesítés-sor) látszanak; a mentés képernyő: „Export data” van, a „Weekly backup” nincs; a mentés letöltése működik (a fájl érvényes `tawa.backup` JSON, `tawa.last-backup` beíródik); a böngésző Vissza két lépésben zárja be a mentés képernyőt, majd a beállítást; a sáv „Mentés” gombja megnyitja a mentést, a böngésző Vissza zárja, a letöltés után és a vissza nyíllal bezárva a sáv eltűnik.
- **Nincs ellenőrizve:** iPhone, valódi eszköz, Firefox, a mentés képernyő bejövő importja böngészőben, és az, hogy egy régi (korábbi buildű) service worker után a frissítés hibátlan-e.
- **Nyitva (mappás mentés, 3c, BackupPlaces):** a Chrome `showDirectoryPicker`-rel választott mappába írás nincs kész, és nem is egyszerű: a `BackupFolder` és az `OwnBackupFolder` írása és olvasása szinkron felület (`write`, `read`, `names`), a böngésző könyvtár-hozzáférése (File System Access) viszont aszinkron, és a mappa-hivatkozást IndexedDB-ben kellene megőrizni. Ehhez a `BackupFolder` felületet `suspend`-essé kellene tenni, ami az androidos és az asztali kódot is érinti; ezért nem készült el. A letöltés marad az egyetlen mentési mód a weben, a heti mentés a weben ki van kapcsolva (nem látszik).
- **Nyitva (3d):** a `wasmJsTest` futtatása, valamint a bejelentkezés nélküli értesítés (1c, 3c) a weben.

## 5. Szinkron

- [x] Ktor WebSocket a böngészőben. A `relay/relay.js` módosítás nélkül működik a helyi `wrangler dev` futtatásával (**5. állapot**: a fő relay címét nem próbálták).
- [x] A böngésző nem tud WebSocket-pinget küldeni: megszakadáskor újracsatlakozás, szükség esetén rövid szöveges üzenet, amelyet a kiszolgáló figyelmen kívül hagy. (**5. állapot**: a szöveges üzenet 45 másodpercenként megy; az ötperces idő alatti kapcsolatot nem figyelték.)
- [x] Szinkron megnyitáskor és amíg az app elöl van. (**5. állapot**: elrejtve nem szinkronizál, elöl lévőként újracsatlakozik.)
- [x] Párosítás a kód beírásával; kamerás beolvasás az első kiadásban nincs. (**5. állapot**: a kódot gépelve adtuk meg, a beillesztést nem próbálták.)
- [ ] Teszt: web–Android és web–Windows, mindkét irányban, régebbi kiadású appal is. (**Nincs ellenőrizve**: nincs ilyen eszköz a gépen.)

**Kész, ha** a változások mindkét irányban, ismétlődés és adatvesztés nélkül átmennek. **Nincs ellenőrizve:** web–Android és web–Windows, régebbi kiadású appal együtt.

**5. állapot (2026-12-27):** a böngészős szinkron elkészült és két böngészőlapon ki lett próbálva (helyi relay, headless Chrome). A közös kódban és az asztali/Android viselkedésben nincs változás (JVM-en a pinget továbbra is a Ktor küldi).
- **Változások:** `shared/…/sync/Relay.kt` (a ping és a szöveges életben tartás a `sendsWebSocketPings` szerint; böngészőben nincs ping, 45 mp-enként `keep-alive` szöveg), `RelayEngineJvm.kt` (`true`), `RelayEngineWasm.kt` (`false`), `Sync.kt` (a `run()` megszakadásakor az állapot `OFFLINE`), `web/…/WebSync.kt` (a szinkron csak akkor fut, amikor az oldal elöl van: `visibilitychange`), `web/…/Main.kt` (ezt indítja az adatbázis megnyitása után).
- **Ami látszik:** a szinkron-képernyőn mindhárom állapot megjelenik (kapcsolódva, „most nem érhető el más eszköz”, „nincs kapcsolat”). A QR-kód a `qrose`-zal megjelenik a weben.
- **Kipróbálva (helyi relay: `wrangler dev`, a `relay.js` módosítás nélkül; a build a `-Ptawa.syncRelay=ws://localhost:8787` paraméterrel):** párosítás a kóddal két böngészőlapon; gyakorlat létrehozása mindkét irányban élő kapcsolatban, újratöltés nélkül; elrejtett lapon írt adat a lap megjelenésekor megérkezik; a relay újraindítása után a szinkron újracsatlakozik és a gyakorlat átmegy.
- **Nincs ellenőrizve:** web–Android, web–Windows; az éles relay (`tawa-sync.repassylaszlo.hu`); elrejtett lapon, hogy tényleg nem érkezik-e adat (csak a megjelenéskor látszott); a 45 másodperces szöveges életben tartás hatása hosszú kapcsolaton; a kód beillesztése (Chrome-ban a beillesztés gondja ismert); iPhone.
- **Még nyitva:** a kamerás beolvasás (nincs a weben, az első kiadásban sincs); a szinkron-képernyő az iPhone-os próbában; a 6. lépés teljes tesztsora.

## Windows-hiány felmérés (2026-12-27)

Az asztali app (`desktop/`) funkcióit vetettük össze a webes appal. A teljes lista a `gap-list.md` jegyzet (nem a repóban); itt a lényeg.

- **Megvan a weben, azonosan:** nyelv, téma, az időmérő kezdő és záró jelzése, a hang és a hangminták, a mentés letöltése és visszatöltése, a figyelmeztetés 14 nap után, a szinkron, az ülés újraindítás utáni folytatása, a mantra-számlálás, a Vissza gomb.
- **Pótolva ebben a körben:**
  - **Esc** a legfelső képernyőt zárja, mint az asztalon (`Main.kt`, a gyökér fókuszálható).
  - **Emlékeztetők nyitott lapnál:** a közös figyelő ciklus 10 másodpercenként fut, a megadott időben a közös kérdés jön (Igen, Nem, Később; malaszámlálás is). Ez az 1c webes „nyitott appnál” pontja, de rendszerértesítés nélkül (lásd lent). A kérdés középen jelenik meg, nem a jobb alsó sarokban (`WebReminders.kt`).
  - **Emlékeztető hangja** és **szüneteltetés** kapcsoló a Mai képernyő három pontjában, és a szünetet jelző sáv (`windows_reminder_gong`, `windows_reminders_paused`, ugyanazok a kulcsnevek, mint az asztalon).
  - **Import visszavonható:** az import előtti másolat a böngésző helyi tárolójába kerül (`BrowserSafetyCopies.kt`). Eddig a weben az import minden olyan esetben elakadt, ahol már volt adat, mert nem volt hova menteni.
- **Még hiányzik, és miért:**
  - ~~**Heti automatikus mentés mappába**~~: a második körben megvan (lásd lent). ~~**Az importnál a mappába írt másolat**~~: a második körben megvan, a weben (lásd lent).
  - **Rendszerértesítés** zárt vagy háttérbe tett lapnál: a böngésző értesítési engedélye és a service worker kell hozzá; ez az 1c két pontja, most nem készült el.
  - **Emlékeztető zárt lapnál:** nincs (László döntése, 2026-12-26).
  - **Tálca, automatikus indulás, frissítő telepítő, kilépés sor, fullscreen-észlelés, fájl útvonalak:** böngészőben nem lehetséges.
- **Ellenőrzés:** `web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest --tests '*SyncSampleTest' :shared:testAndroidHostTest :desktop:compileKotlin :desktop:test --tests '*Screens*' --tests '*Settings*' --tests '*Reminder*' --continue`: BUILD SUCCESSFUL; `shared` 132 teszt (SyncSampleTest 4 és az Android host 128), `desktop` 30 teszt a szűrőre, hiba nélkül. A webnek nincs egységtesztje. Chrome (headless, friss profil, helyi statikus szerver): az app betöltődik, a konzolban és az oldalon hiba nincs. **Nincs ellenőrizve böngészőben:** az emlékeztető-kérdés megjelenése, a szüneteltetés és a hang kapcsoló, az Esc a megnyitott képernyőn, az import visszavonása; iPhone-on egyik sem.

**Második kör (2026-12-27, a `web-app-v1` ágon):**

- **Heti automatikus mentés mappába (kész, Chrome és Edge):** a mappaválasztó (File System Access) a mappa-hivatkozást IndexedDB-ben tartja (`shared/…/BrowserBackupFolders.wasmJs.kt`); a mappa címe ennek a kulcsa. A heti mentés csak nyitott, előtérbe hozott lapnál fut, és indításkor is, ha eltelt egy hét. A „Heti mentés” sor csak ott látszik, ahol van mappaválasztó (`browserCanPickFolder()`). A `BackupFolder` és a `BackupPlaces` műveletei `suspend`-ek; Androidon és asztalon a törzsük ugyanaz (`1305641`).
  - **Korlát:** új munkamenetben a böngésző újra kérheti az engedélyt a mappához. Ha nem adja meg, a mentés hibásnak jelenik meg, és a mappát újra ki kell választani (a választás mindig gesztusra indul).
  - **Korlát:** a mentés nem fut, amíg a lap nincs előtérben.
- **Importmásolat a mappába (kész, Chrome és Edge; szándékos eltérés):** az importelőtti másolat a weben a választott heti-mentési mappába is bekerül, mint dátumozott fájl (`BackupFolder`-ként a `SafetyCopies.keep`-ben; a mappa a `BrowserBackupPlaces`-ben a `importCopyInChosenFolder` kapcsolóval). A böngésző tárolójába (`BrowserSafetyCopies.kt`) is megy, így az import a szokásos módon visszavonható az appból. Ha nincs választott mappa, vagy nem lehet bele írni (például új munkamenetben nincs engedély), csak a böngésző tárolójába megy. Az asztalon és Androidon nem változott: ott az importelőtti másolat az app saját mappájába kerül (`DesktopBackupPlaces.own`: `before-import`, illetve az app saját tárolója), és a heti mentés mappájába nem.
  - **Korlát (a harmadik körben részben megoldva):** a régi, `tawa-backup-…` nevű másolatokat az app nem listázza és nem törli (a nevük a heti mentésekével azonos); az új másolatok a lenti listában kezelhetők. Visszavonáshoz az app továbbra is a böngésző tárolóját használja.
- **Ébren tartás az egész ülés alatt (kész):** `WakeWhileSitting` (`WebSignals.kt`) a Screen Wake Lock-kal tartja ébren a képernyőt, amíg az ülés fut; a végén és a megállításnál engedi el. Az időmérő képernyő saját zárja változatlan (`12879ac`).
- **Háttérben járó jelzések (kész):** az emlékeztető-ciklus 10 másodperces várakozása is, az ülés vége és a közbülső gongok is Worker-időzítőn futnak (`WorkerTimer.kt`), mert a háttérben lévő lap saját időzítőit a böngésző lassítja, a workerét nem. A `SittingTimer` egy várakozási hookot kapott (`pause`, az `AppGraph`-on át); az alapértelmezés a szokásos coroutine-késleltetés, így az asztal és az Android viselkedése nem változott. A web a `sleepInBackground`-ot adja át.
  - **Nincs ellenőrizve:** rejtett lapon a záró gong ténylegesen mikor szól (a headless próba nem tud háttérbe tett lapot időzíteni).
- **Második lap: az első lap előtérbe hozása (best-effort, `776e9e7`):** a második lap a `tawa-raise` `BroadcastChannel`-en kér, az első lap `window.focus()`-t hív. A böngésző megtagadhatja; ilyenkor a második lap a szokásos értesítést mutatja.
- **Esc a böngészős képernyőkön (javítás, `492030f`, és a `84cae5a`):** a böngészős Vissza a képernyők history-bejegyzéseit használja, nem a `BackHandlers` listát. Az Esc most a legfelső ilyen képernyőt zárja. A `84cae5a` két hibát javított:
  - az Esc a gyökér-doboz billentyűkezelőjén múlt, ami csak akkor kapta meg, ha a fókusz benne volt (a gombra koppintás után nem volt ott); most egy ablak-szintű `keydown`-figyelő kezeli;
  - az „Új gyakorlat” képernyő bezárása (X) után a böngésző `about:blank`-re ugrott: a képernyő nyitása és az előző bezárása egy időben változtatta az előzményeket (a `history.back()` és a `pushState` egymásra futott). Most egyszerre csak egy előzmény-lépés megy; a bezárás pontosan egy bejegyzést vesz le. Az „Új gyakorlat”, a gyakorlat szerkesztése, a beállítások, a mentés, a szinkron és a többi „Több” alatti képernyő egy-egy bejegyzést használ, a bezárásuk is egy lépés.
- **Nem lehetséges (böngészőben):** tálca, automatikus indulás, frissítő telepítő, kilépés sor, fullscreen-észlelés, fájl útvonalak, OS-értesítés, zárt lapnál emlékeztető (László döntése, 2026-12-26).
- **Nem ellenőrizve:** az automatikus heti mentés tényleges írása Chrome-ban (nincs mappaválasztó a headless futásban), az importmásolat írása a mappába (ugyanaz a korlát), az időmérő háttérben futása, a Wake Lock a valóságban, iPhone és Safari (nincs mappaválasztó: a sor ott rejtve marad).
- **Ellenőrzés (második kör, a három javítással):** `MSYS_NO_PATHCONV=1 wsl -d Debian -u root -- sh /mnt/c/Users/laszl/Documents/src/tawa/web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest :shared:testAndroidHostTest :desktop:test :app:testDebugUnitTest :app:compileDebugKotlin --continue`: BUILD SUCCESSFUL (a második futás; az első futásban a `desktop:test` egy elakadt tesztmunkás miatt hibázott, ezt László leállította). Tesztek: `shared` desktopTest 135 (0 hiba), `shared` testAndroidHostTest 128 (0), `desktop` test 169 (0), `app` testDebugUnitTest 140 (0). Chrome (headless, friss profil, helyi statikus szerver): az „Új gyakorlat” képernyőt Esc és X is bezárja, vissza a listára, az URL végig a helyi oldal, nincs `about:blank`, konzolhiba nincs; a „Több” alatti Mentés, Szinkron és Beállítások képernyő Esc-re és a vissza-nyílra a „Több” oldalra megy.
- **Harmadik javítás, Előre gomb a böngészőben (`BrowserBack.wasmJs.kt`):** minden böngészős képernyő előzménybejegyzése állapotában azonosítót kap, és a web nyomon követi, melyik bejegyzésen áll a böngésző (a Vissza és az Előre is így jut el a bejegyzésig). Vissza a képernyőket a bejegyzésig zárja. Előre olyan bejegyzésre, amelynek a képernyője már bezárult, nem nyit meg képernyőt (a `BackHandler`-nek nincs visszanyitó hookja), és nem lép vissza sem: a lap képernyő nélkül marad, az előzmények pedig a nyitott képernyőkkel egyeznek. (Az első próbában a visszalépés volt, de a lap ilyenkor az app alap-bejegyzésére került, és a következő Vissza kilépett volna az appból.) Az URL végig a helyi oldal marad, `about:blank` nincs. Androidon és asztalon nem változott.
- **Harmadik javítás, importmásolatok a mappában (`SafetyCopies.kt`, `BrowserBackupFolders.wasmJs.kt`, `DataPortabilityScreen.kt`):** az importmásolat a mappában `tawa-before-import-yyyyMMdd-HHmmss.json` nevet kap, hogy ne lehessen összetéveszteni a heti mentésekkel (`tawa-backup-…`). A Mentés képernyő listázza a legfrissebb 10 ilyen másolatot (fájlnév és dátum, legújabb elöl), mindegyik mellett törlés, megerősítő kérdéssel. Új másolat írásakor a mappában csak ilyen nevű fájlok közül törlődik a 10-nél régebbi. A törlés és a kiválasztás csak az app nevére illeszkedő fájlokat érinti (`isChosenCopy`, `chosenCopiesToRemove`, egységteszt: `ChosenCopiesTest`). A listázás a meglévő mappa-segédeken fut (`list` művelet, IndexedDB-s kezelő).
- **Nyitva maradt:** rejtett lapon a záró gong valós ideje; a mappaengedély új munkamenetben (a mentés hibát jelez, a mappát újra kell választani); a régi, `tawa-backup-…` nevű importmásolatok a mappában nem listázhatók és nem törölhetők; az Előre gomb nem nyit meg újra bezárt képernyőt (lásd fent); az importmásolat listázása és törlése böngészőben nincs kipróbálva, mert a headless Chrome-ban nincs mappaválasztó: csak a név- és a 10-es kiválasztás logikáját teszteltem.
- **Ellenőrzés (harmadik javítás):** Gradle, egy futás a három javítással: `MSYS_NO_PATHCONV=1 wsl -d Debian -u root -- sh /mnt/c/Users/laszl/Documents/src/tawa/web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest :shared:testAndroidHostTest :desktop:test :app:testDebugUnitTest :app:compileDebugKotlin --continue`, az első futás egy teszt-fordítási hibával (elavult `dayOfMonth`) megbukott, a javítás után újrafutott. Tesztek: `shared` desktopTest 139 (0 hiba, ebből 4 az új `ChosenCopiesTest`), `shared` testAndroidHostTest 132 (0), `desktop` test 169 (0), `app` testDebugUnitTest 140 (0). A Forward-javítás után csak a webes célt építettem újra (`:web:wasmJsBrowserDistribution :web:siteWithServiceWorker`), hogy a böngésző-próba az új kódot nézze. Chrome (headless, friss profil, helyi statikus szerver): Vissza, Előre, Vissza, Esc, és egymásra épülő „Több” + új gyakorlat, Vissza, Előre, Vissza, Esc: az URL végig a helyi oldal, `about:blank` nincs, konzolhiba nincs. Az első sorozatnál a képernyőképek igazolták, hogy a képernyő nyitva és Előre után nincs; a másodiknál csak a végső képernyőkép (a „Több” lap, képernyő nélkül) készült el, a közbülső lépéseket az előzmény-állapot (`history.state`) mutatta.
- **Ellenőrzés (2026-12-27, végső):** `MSYS_NO_PATHCONV=1 wsl -d Debian -u root -- sh /mnt/c/Users/laszl/Documents/src/tawa/web-proba/gradle.sh :web:compileKotlinWasmJs :web:wasmJsBrowserDistribution :web:siteWithServiceWorker :shared:compileKotlinWasmJs :shared:desktopTest :shared:testAndroidHostTest :desktop:test :app:testDebugUnitTest :app:compileDebugKotlin --continue`: BUILD SUCCESSFUL. Tesztek: `shared` desktopTest 135 (0 hiba), `shared` testAndroidHostTest 128 (0), `desktop` test 169 (0), `app` testDebugUnitTest 140 (0). Chrome (headless, friss profil, helyi statikus szerver): az app betöltődik, a címe „Tawa”, a `showDirectoryPicker`, a `navigator.wakeLock` és a `BroadcastChannel` létezik, konzolhiba nincs.

## 6. Ellenőrzés, merge, kiadás

- [ ] Teljes tesztsor: `./dev.sh build :app:testDebugUnitTest :shared:desktopTest :shared:testAndroidHostTest :domain:test :desktop:test` (a `:domain:test` neve az átalakítással változhat), és a webes tesztek.
- [ ] A teljes változás átnézése a `main` ághoz képest, külön arra is, maradt-e ismétlődő kód a platformrészekben.
- [ ] Az addig elhalasztott androidos és asztali pontok elkészítése, majd mindkét app összenézése a webbel.
- [ ] Próba Chrome-ban és Firefoxban.
- [ ] **iPhone-os próba** ideiglenes címen (a közzététel előtt László jóváhagyása kell), egy iPhone-os ismerőssel, a Főképernyőre telepítve (Safari 18.2 vagy újabb): ékezetek, javítás, görgetés, hang, az adat megmarad-e bezárás és újraindítás után.
- [ ] iPhone-os értesítés: megjelenik-e, ha az app elöl van, ha másik appra váltottak, és ha a telefon zárolva van? Ennek eredménye nem akadálya a merge-nek.
- [ ] README (angol, magyar; a „helyben megválaszolható emlékeztetők” leírása is változik), `THIRD_PARTY_NOTICES.md`, a webes build bekötése a `dev.sh`-ba.
- [ ] A `web-app-v1` merge-e a `main` ágba, **csak utána** kiadás a szokásos sorrendben.

**Merge csak akkor**, ha minden teszt zöld, a régi adatbázisok megnyílnak, és az iPhone-os próba sikerült.

## Nyitott döntés

- **Végleges cím.** Az adatok a webcímhez kötődnek, ezért később nem jó változtatni. Javaslat: `tawa.repassylaszlo.hu`, Cloudflare Pagesen; a próba külön, ideiglenes címet kap.

## Most nem készül el

- **Témaválasztás Androidon.** Továbbra is a telefon beállítását követi.
- **Emlékeztető bezárt webes appnál.** László döntése (2026-12-26): a webes app csak nyitva értesít, bezárva nem, sem naptárfájllal, sem kiszolgálóval.
