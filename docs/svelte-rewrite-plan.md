# Terv: a webes Tawa átírása TypeScript + Svelte alapra

Készült: 2026-12-31. **Elkezdve** a `svelte-rewrite` ágon, a `web-ts/` mappában. A kiadásra a [csak web terv](web-only-plan.md) bevezetése után kerülhet sor.

## 0. Mikor kezdhető el

- [ ] A búcsúkiadás megjelent, a saját eszközök a webes appot használják.
- [ ] Néhány hét napi használatból megvan, mi zavar a mostani appban (betöltés, beírás, görgetés). Ha semmi, az átírás elhagyható.
- [ ] A natív kód törölve, a szövegek, hangok és tesztek átmentve: így csak egyféle forrást kell átírni.
- [ ] Az átírás alatt a Kotlin-webappba csak hibajavítás kerül, és minden javítás a listára is felkerül.

## 1. Aminek nem szabad változnia

A felhasználók adatai a böngészőben vannak, ezért az új app ugyanazon a címen, ugyanazokat az adatokat nyitja meg.

| Mi | Megkötés | Forrás |
| --- | --- | --- |
| Adatbázis | `sqlite-wasm`, `opfs-sahpool`, `tawa` nevű tároló, ugyanaz a fájlnév, 5-ös séma és migrációk. A `web/worker/worker.js` átvehető. | `AppDatabase.kt`, `shared/schemas` |
| Egy lap egyszerre | ugyanaz a Web Lock név, hogy régi és új lap ne nyissa meg együtt | `DataLock.kt` |
| Beállítások | ugyanazok a `localStorage` kulcsok és JSON-alak | `BrowserPreferences.kt`, `WebNotices.kt` |
| Szinkron | a kód alakja (`tawa-sync:1:…`), HMAC-SHA256 kulcsszármaztatás, gzip, majd AES-GCM (nonce, rejtett szöveg, címke); üzenetformátum, összefésülés | `sync/` |
| Régi appok | az `OLDEST_READABLE_VERSION` legfeljebb 4; a relay `/room/…` protokollja visszafelé kompatibilis | [web-only-plan.md](web-only-plan.md) |
| Mentésfájl | a mostani és a korábbi mentések betölthetők | `portability/` |
| Értesítés | a `push-tawa` gyorsítótár `plan` bejegyzése, a relay felé küldött kérések | `WebPush.kt`, `sw.js` |
| Telepített app | ugyanaz a manifest-azonosság, ikonok; a `sw.js` `activate` üzenete és a `tawa-` gyorsítótár-előtag, hogy a régi verzió frissülni tudjon | `web/site` |

A séma az átírás alatt nem változik, ezért hiba esetén az előző (Kotlin) változat visszatehető.

## 2. Célfelépítés

- Vite, Svelte 5, TypeScript `strict`; SvelteKit nélkül (egy oldal, statikus fájlok, a mostani Cloudflare-kiadás).
- A mappa az átírás alatt `web-ts/`, a Kotlin-app mellett.
- **Egyszerűsítés, ahol lehet:** sima függvények, kevés fájl, nincs osztályhierarchia, nincs függőség-befecskendezés, nincs dátumkönyvtár (a dátum `ÉÉÉÉ-HH-NN` szöveg, az időzóna a böngészőé). Ami csak a natív appoknak kellett (önfrissítés, `UpdateCheck`), nem íródik át.
- `src/domain` (tiszta logika), `src/data`, `src/sync`, `src/ui`.
- Szövegek: egyszer lefuttatott szkript a `strings.xml`-ekből típusos JSON-t készít.
- Ikonok, színek, betűméretek a `core/ui` alapján, CSS-változókkal.
- Tesztek: Vitest (logika), Playwright Chromiumban **és WebKitben** (képernyők).
- Kevés függőség: `@sqlite.org/sqlite-wasm`, QR-kód rajzolás és olvasás; a titkosításhoz és a gziphez a böngésző saját eszközei.

**Kinézet (László döntése, 2026-12-31):** nem kell mindenben a mostanit követni. Legyen természetesebb, egyszerűbb, gördülékenyebb és hibatűrőbb minden platformon: a böngésző saját elemei és viselkedése (görgetés, beviteli mezők, párbeszédablakok) az egyedi utánzatok helyett. A funkciók és az adatok maradnak.

## 3. Munkamegosztás

A kódot **Haiku ágensek** írják. Egy erősebb modell csak ott dolgozik, ahol egy rossz döntés sok helyre terjedne vagy adatot veszíthet: a típusok és interfészek megírása, a mintaadatok, fázisonként egy átnézés.

Egy Haiku-feladat leírása mindig tartalmazza:

1. az átírandó Kotlin-fájlokat (legfeljebb kb. 500 sor egyszerre);
2. a célfájlokat és a már kész típusokat, amelyeket nem módosíthat;
3. a teszteket, amelyeket először kell átírni, és a mintaadatokat;
4. a kész feltételét: `tsc --noEmit` és az érintett Vitest-tesztek zöldek;
5. tiltást: teszt és mintaadat nem írható át, hogy zöld legyen.

Szabályok: egyszerre egy ágens és egy build (13,8 GB RAM); két sikertelen próba után a feladatot erősebb modell veszi át; a kommitokban nincs társszerző-sor.

## 4. Fázisok

A sorszámok a mostani Kotlin-kód méretei, képernyőkkel együtt.

| # | Fázis | Forrás, kb. sor | Ki | Kész, ha |
| --- | --- | --- | --- | --- |
| 1 | **Mintaadatok a Kotlin-kóddal** (lásd lent) | – | erős | a fájlok a repóban, a Kotlin-tesztek zöldek velük |
| 2 | Váz: projekt, build, service worker, szövegek, típusok, interfészek | – | erős + Haiku | üres app települ és frissül |
| 3 | Domain és ütemezés | 850 | Haiku | a tesztek zöldek |
| 4 | Adatbázis és beállítások | 800 | Haiku, erős átnézés | a minta-adatbázis (minden régi séma) megnyílik és migrál |
| 5 | Szinkron | 2700 | Haiku, erős átnézés | a minták egyeznek; TS és Kotlin app oda-vissza szinkronizál |
| 6 | Mentés, visszatöltés, export | 1350 | Haiku | a régi mentések betöltődnek, az export egyezik |
| 7 | Közös felület: téma, elemek, navigáció | 3100 | Haiku | képernyőképek mindkét témában, nagy betűvel is |
| 8 | Gyakorlatok és követés (Ma, statisztika) | 7300 | Haiku | Playwright-forgatókönyvek zöldek |
| 9 | Emlékeztetők, időzítő, kezdő képernyők | 4000 | Haiku | zárt appnál is jön a jelzés |
| 10 | Webes rész: telepítés, tárolás, hang, push | 3000 | Haiku | kipróbálva valódi iPhone-on |
| 11 | Átnézés, átállás | – | erős | lásd 5. pont |

Minden fázis végén: teljes tesztfuttatás, átnézés, kommit.

### Mintaadatok (1. fázis)

Ezek döntik el, hogy a Haiku munkája jó-e, ezért a Kotlin-kódból **gépileg** kell előállítani őket:

- titkosított szinkronüzenetek minden típusra (a `SyncSampleTest` mintáin felül);
- összefésülési esetek: két állapot és a várt eredmény;
- adatbázisfájlok az 1–5. sémával, mintaadatokkal;
- mentésfájlok minden korábbi formátumban, a hozzájuk tartozó Markdown-export;
- emlékeztető-ütemezés nyári időszámítás-váltással, éjféllel, időzónákkal;
- statisztikák: bemenet és várt számok.

A mostani tesztek nagy része az asztali appon keresztül ellenőriz. Amit ezek védenek, azt a törlés előtt mintaadattá vagy forgatókönyvvé kell alakítani.

### Állás (2026-12-31)

Az átírás minden képernyője és a szinkron is megvan a `web-ts/` mappában; 533 teszt zöld, a lefordított változat böngészőben végigjárva. Nyitott:

- [ ] A `SyncRelayTest.kt` esetei többnyire egyszerűsítve vannak átírva; a „kilépéskor elküldi, ami vár” eset hiányzik.
- [ ] Kotlinnal készült mintafájlok (mentés, szinkron-üzenet): Gradle-build kell hozzá.
- [ ] Szinkron kipróbálása valódi szerveren, egy kiadott appal együtt; kamerás beolvasás iPhone-on és Androidon.
- [ ] Telepítés, push-értesítés és az átállás a kiadott webappról valódi telefonon.
- [ ] A Kotlin-app által írt valódi webes adatbázis megnyitása (és visszafelé).
- [ ] Hiányok a Kotlin-apphoz képest: licencek oldala, gyakorlatonkénti ülésbeállítás szerkesztése, a mentés-emlékeztető értesítés, a hét első napja nyelv szerint.

## 5. Átállás

- [ ] Próbacím (külön cím, ezért külön adat): a saját mentés betöltése, majd szinkron a fő appal.
- [ ] Egy-két hét napi használat a próbacímen.
- [ ] Mentés az összes saját eszközön.
- [ ] Frissítés kipróbálása helyben: Kotlin-app adatokkal, majd ugyanazon a címen az új build. Minden adat, beállítás és a szinkronpárosítás megmarad.
- [ ] Kiadás a fő címre. A Kotlin-build megmarad visszaállításhoz.
- [ ] Az új `main` előkészítése: a Gradle, a Kotlin-kód és a Docker-kép törlése, `web-ts/` a helyére, leírások frissítése (a régi kód az `archive` ágon marad).

## 6. Utolsó lépések

A sorrend kötött: előbb az átvétel, utána az ágcsere és a kiadás.

- [ ] **Ami közben a `main` ágon változott, átvenni.** Az átírás a `293f71c` kommitból indult. `git log 293f71c..main`: minden módosítást egyenként átnézni (javítás, szöveg, séma, szinkronformátum, `sw.js`), és ami a webre vonatkozik, átírni TypeScriptbe. A mintaadatokat az új Kotlin-állapotból újra elő kell állítani.
- [ ] **Ágcsere és kiadás:**
  - a mostani `main` átnevezése `archive` ágra: ebben marad a Windows-, az Android- és a Linux-verzió;
  - a `svelte-rewrite` ág lesz az új `main`, csak a webes változattal (a Kotlin- és natív kód nélkül);
  - a GitHubon az alapértelmezett ág az új `main`; a `latest` kiadáshoz és a fájljaihoz nem nyúlunk, a README `#download` és `#letöltés` címsora megmarad ([web-only-plan.md](web-only-plan.md));
  - a `tawa.repassylaszlo.hu` felülírása az új változattal, az 5. pont próbái után. Visszaállításhoz az `archive` ágból a Kotlin-web újra kiadható.
- [ ] **Az első csak webes kiadás előtt: üdvözlő képernyő a telepítés után is.** A telepített (külön ablakos) app első megnyitásakor az üdvözlő képernyő egyszer jelenjen meg akkor is, ha a böngészőben a felhasználó már túljutott rajta. Valószínű ok: a telepített app ugyanazt a tárolót használja, mint a böngészőlap. A meglévő adatok maradjanak érintetlenek.
- [ ] **Az első csak webes kiadás előtt: QR-kód beolvasása.** A szinkron párosításához a webes appban is be lehessen olvasni a másik eszköz QR-kódját a kamerával (a mostani webes változatban a kódot be kell írni vagy illeszteni). Kamera nélkül vagy elutasított engedély mellett maradjon meg a beillesztés. iPhone-on és Androidon is ki kell próbálni. **Univerzális megoldás kell (László, 2026-12-31):** a kamera képét saját dekóder olvassa (nem a csak egyes böngészőkben létező `BarcodeDetector`), tartalékként fényképfájlból vagy beillesztett kódból is megy.
- [ ] **A mostani webes adatok átkerülnek az új appba:** ugyanazon a címen az adatbázis, a beállítások és a szinkronpárosítás megmarad. Valódi adatok másolatával kell kipróbálni.
- [ ] **A régi appokból mentett JSON betölthető marad**, mert a búcsúképernyő ezt ígéri. Android-, Windows- és Linux-verzióból mentett valódi fájllal kell kipróbálni.
- [ ] **„Szinkronizálás most”** a szinkron menü első, új elemeként.
- [ ] **Teljes átnézés Opus ügynökkel** a kiadás előtt, amikor az átírás kész: a teljes új webes változat (helyesség, adatvesztés kockázata, egyezés a Kotlin-appal, egyszerűsítés), javaslatokkal. A javaslatok közül László dönt.
- [ ] **Új kétperces bemutató a weblapra** (repassylaszlo.hu Tawa-oldala, `tawa-film` shortcode, magyarul és angolul), az új webes változat kiadása előtt.
- [ ] **Szinkron a helyi hálózaton, a szerver kímélésével** (László, 2026-12-31). Először mindig közvetlenül, a helyi hálózaton próbáljuk átküldeni az adatot a másik eszközre, tárolás nélkül; csak ha ez nem megy, kerüljön titkosított csomagként a szerverre.
  - Megvalósítás: WebRTC adatcsatorna `iceServers: []` beállítással (csak helyi hálózat, külső szolgáltatás nincs). A felépítéshez a két eszköz az átvezető szerveren át vált pár titkosított üzenetet (`rtc` típus, nem tárolva).
  - Amíg az app látszik, a kapcsolat a szerver szobájához nyitva marad, különben a két eszköz ritkán találkozna. A tétlen kapcsolat a szervernek gyakorlatilag ingyen van.
  - A csatornán ugyanaz a hello/state protokoll megy, ugyanazzal a titkosítással.
  - Ha a csomag közvetlenül átment, a szerverre nem minden változás után kerül fel, hanem csak egyszer: 60 mp nyugalom után vagy az app elhagyásakor. Erre azért van szükség, mert nem tudható, van-e egy harmadik, éppen kikapcsolt eszköz. Ha nem sikerül a közvetlen út (5 mp), azonnal a szerverre megy, mint ma.
  - Csak akkor működik, ha mindkét eszközön fut az app. A kiadott Kotlin appokkal a szinkron a szerveren át marad (az `rtc` üzenetet olvashatatlannak naplózzák, és eldobják).
  - Ki kell próbálni iPhone-nal, és olyan hálózaton is, amely tiltja az eszközök közötti forgalmat (vendég-wifi).
  - **Elkészült** (533 teszt; a böngésző valódi WebRTC-je egy gépen belül kipróbálva). Két valódi eszköz között és Kotlin appal még nincs kipróbálva.

### Az Opus-átnézés javaslatai (2026-12-31), László dönt

A kiadást akadályozó hibák (az emlékeztetők tervezése, szüneteltetése és szabályai, a gyakorlatonkénti beállítás kulcsa) és a relay-csomag felülírása javítva (533 teszt zöld); valódi telefonon még nincs kipróbálva.

- [x] 7. Az emlékeztető kérdést tegyen fel (Igen/Kezdés, Nem, Később), ne eltűnő üzenetet (`pwa/reminders.svelte.ts`).
- [x] 8. Időtúllépés után ne fusson tovább a megszakított munka (`sync/async.ts`).
- [x] 9. Rögzítés közben indított új ülés ne törlődjön a lemezről (`ui/sitting/sitting.svelte.ts`).
- [x] 10. A mala-napló maradjon ki a mentésből, mint a Kotlinban (`data/export.ts`).
- [x] 11. Törölt gyakorlat ülése ne vesszen el: kérdezzük meg, melyikhez tartozott.
- [x] 12. Második lapon „Újra” gomb, és magától próbálja, ha a zár felszabadul (`data/app-db.svelte.ts`).
- [x] 13. Apróságok: régi napló `count` nélkül, ROLLBACK hibája elfedi az eredetit, betelt tárnál szó nélkül vész el a beállítás.
- [ ] 14. Egyszerűsítés: duplikált állandók és függvények, elavult megjegyzés, `svelte-check` felvétele.
- [ ] A `sync.test.ts` egyszerűsített eseteit a Kotlin-tesztek teljes lépéseire bővíteni.

### Kiadva: 2026-12-31

A `web-ts` kikerült a `tawa.repassylaszlo.hu` címre (`web-ts/wrangler.jsonc`). Előtte kipróbálva: mentésfájl betöltése, átállás a kiadott Kotlin webapp adataival, szinkron két új app között (közvetlen kapcsolattal is).

- A régi Kotlin webapp a fogadásnál a `ClassCastException` hibába fut, nem javítjuk. A régi telefonos és asztali appokkal a szinkron nincs kipróbálva.
- A `dev.cmd publish` a `main` ágból visszatenné a Kotlin webet: az ágcseréig ne futtasd.

## Kockázatok

- **Adatvesztés** az adatbázis, a beállítások vagy a migráció eltérése miatt: a 4. fázis mintái és a helyi frissítési próba védik ki.
- **Csendes szinkronhiba** (rossz összefésülés): a Haiku itt a legkockázatosabb, ezért kötelező az erős átnézés.
- **Kimaradó funkciók:** a 2. fázisban funkciólista készül az útmutató alapján, az átállás előtt tételesen ki kell pipálni.
- **Időzóna és dátum:** a `kotlinx-datetime` viselkedését a minták rögzítik.
