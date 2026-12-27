# Tawa – teendők

## Következő kiadás

- [x] **Rendszerértesítés az új változatról: nem készül el** (2026-12-24, László döntése). Elég, hogy az app a megnyitásakor a felső sávban jelzi az új változatot, ahogy eddig. A kódban nem kellett változtatni.
- [x] **Windows: a tálcaikon jobb gombos menüje már nem töpörödött** (2026-12-24, `WindowsTray.kt`). Saját, keret nélküli kis ablak nyílik az egérmutatónál, kényelmes sormagassággal, világos és sötét témával; Esc-re, kívülre kattintásra bezárul, billentyűzettel is használható. Linuxon maradt a rendszer menüje. A régi kép: `tray-menu-2026-12-24.png`.
- [x] **A letöltésszámok megőrzése** (2026-12-24, `publish.py`). A régi fájlok törlése előtt egy helyi naplófájlba kerül a dátum, a verzió és fájlonként a letöltések száma; ha ez nem sikerül, a kiadás leáll, és semmi sem törlődik.
- [x] **Gyakorlástípus időmérés nélkül** (2026-12-24, `PracticeType.UNTIMED`). Egy qigong-, tai chi- vagy jógagyakorlatsor vagy megvolt, vagy nem; a statisztika és a Markdown-export alkalmakat számol, nem perceket. A szinkronizáláshoz minden eszközön ez a változat vagy újabb kell, és a régebbi app nem fogadja el az ilyen gyakorlást tartalmazó mentést.
- [x] **Alapértelmezett gyakorlás: „Qigong, tai chi vagy jóga”** (2026-12-24, `DefaultPractice.kt`). Új telepítésnél eleve ki van jelölve, frissítés után egyszer kerül be; törlés után nem jön vissza, és a szinkronizált eszközökön egy lesz belőle.
- [x] **A verzió mellett az ág és a commit** (2026-12-24, `VersionLine.kt`, `build_source.py`). A Névjegyben például `2026-12-25 ⎇ main@8c88871`; a `*` nem commitolt változtatást jelez. Koppintásra megnyílik a commit a GitHubon, hosszú nyomásra vagy jobb kattintásra a sor a vágólapra kerül.
- [x] **A képernyőfotók frissítése** (2026-12-24, `docs/screenshots`).
- [x] **Ülés közben nem szól emlékeztető** (2026-12-24, `ReminderFireHandler.kt`, `WaitingReminders.kt`). Megvárja az ülés végét, és elmarad, ha az ülés megválaszolta. Androidon és számítógépen is.
- [x] **Jelzés, ha a rendszerben le vannak tiltva az értesítések** (2026-12-24, `NotificationPermission.kt`). Az eddigi sáv most az app értesítéseinek vagy az emlékeztetők csatornájának letiltásakor is megjelenik, Android 12-n is, és az értesítési beállításokhoz vezet.
- [x] **Automatikus mentés importálás előtt** (2026-12-24, `SafetyCopies.kt`). Az utolsó három marad meg az app saját mappájában; a Beállításokban a legutóbbi később is visszaállítható. Ha a mentés nem sikerül, importálás sincs.
- [x] **A képernyő nem marad bekapcsolva az emlékeztetőből indított ülés után** (2026-12-24, `TimerActivity.kt`).
- [x] **Az időzítő 180 perce** (2026-12-24, `Countdown.kt`, README-k). Egy óra fölött ó:pp:mm, a gyűrűben elfér; a README-kben javítva a felső határ és az elavult menünév.
- [x] **Heti automatikus mentés** (2026-12-24, `AutoBackup.kt`). Választott mappába, az utolsó öt megtartásával; alapból kikapcsolva, a mappa nem szinkronizálódik. Számítógépen csak futó app mellett készül.
- [x] **Az ülés perceinek utólagos beírása és javítása** (2026-12-24, `SittingMinutesDialog.kt`). A Statisztika napjainál a ceruzával, az Emlékeztetők képernyőn a válasz módosításánál.
- [x] **Felkészülési idő** (2026-12-24, `SittingTimer.kt`). 10, 20 vagy 30 másodperc a kezdő gong előtt, az ülésbe nem számít bele; alapból kikapcsolva.
- [x] **Gong ülés közben** (2026-12-24, `SittingMarks.kt`, `SittingMarkAlarm.kt`). Félidőben vagy 5, 10, 15, 20, 30, 60 percenként, pontos ébresztéssel, zárolt telefonon is; alapból kikapcsolva.
- [x] **Összesített mantracél** (2026-12-24, `mantraGoal`). A mantra beállításaiban megadható, a kártyán látszik, ennyiből mennyi van meg. Bekerül a mentésbe és a szinkronizálásba; az adatbázis a 4-es változatra lép.
- [x] **Az érdemek felajánlása az ülés végén** (2026-12-24, `SittingText.kt`). Rövid szöveg a véget ért ülés képernyőjén, hagyományos alapszöveggel, amely átírható; alapból kikapcsolva.
- [x] **Menedék és szándék az ülés elején** (2026-12-24, `SittingText.kt`, `Countdown.kt`). A felkészülési idő alatt látszik, vagy ha az nincs, az ülés első fél percében; a szöveg átírható, alapból kikapcsolva.
- [x] **A két régi detekt-hiba javítva** (2026-12-24, `TawaApp.kt`, `SittingDone.kt`).
