# Tawa – teendők

Az elkészült tételek: [2026-12-31](docs/todo-archive/2026-12-31.md), [2026-12-30](docs/todo-archive/2026-12-30.md), [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Kipróbálandó (2026-12-31)

- [ ] **A webes szinkron:** a frissítés után hiba nélkül egyezik-e a telefonnal.
- [ ] **A webes adatok:** megvannak-e a jegyzetek, percek és málaszámok; a régi driverhiba üresnek olvashatta és visszaírhatta őket. A régi webes mentések hiányosak lehetnek.
- [ ] **Web Push valódi iPhone-on:** a kezdőképernyőre tett appnál bezárva is megjön-e a jelzés.
- [ ] **Az imák szinkronizálása valódi eszközök között.**

## A webes app telepítésének felajánlása

Cél: a böngészőben feltűnően ajánljuk fel, hogy a Tawa külön ablakos appként telepíthető. Még nincs elkezdve.

Ami már van: web app manifest (`web/src/wasmJsMain/resources/index.html`), `isInstalled()` és egy csak iPhone-on megjelenő útmutató *Rendben* gombbal (`installGuideDue`, `INSTALL_DISMISSED_KEY` a `web/src/wasmJsMain/kotlin/hu/repassylaszlo/tawa/web/WebNotices.kt`-ban).

- [ ] **A Chrome-féle böngészők telepítési eseménye:** az `index.html` még az app betöltése előtt kapja el a `beforeinstallprompt` eseményt (`preventDefault`, eltárolás), és szóljon róla az appnak, mert később is érkezhet. Az `appinstalled` után a felajánlás tűnjön el.
- [ ] **Kártya a mai nézet tetején** (a meglévő `Notice`), ha az app nincs telepítve, és a felajánlást még nem zárták be:
  - Chrome, Edge (gépen és Androidon): *Telepítés* és *Most nem* gomb; a *Telepítés* a böngésző saját párbeszédablakát nyitja meg.
  - iPhone, iPad: útmutató (Megosztás, majd *Főképernyőhöz adás*). Az iPad `Macintosh`-nak mondhatja magát, ezt az érintőpontok száma (`maxTouchPoints`) árulja el.
  - Safari Macen: útmutató (*Fájl*, majd *Hozzáadás a Dockhoz*).
  - Ahol nem lehet telepíteni (például asztali Firefox): nincs kártya.
- [ ] ***Most nem* után a kártya végleg eltűnik**, később sem jön fel újra. Aki a mostani iPhone-os útmutatót már bezárta, annak se jöjjön fel (maradjon ugyanaz a kulcs).
- [ ] **Állandó sor a *Beállításokban*** (`WebSettingsScreen`), amíg az app nincs telepítve: bármikor megnyomható, telepít vagy megmutatja az útmutatót. A böngésző párbeszédablaka eseményenként csak egyszer nyitható meg: utána a sor mondja el, hogy a böngésző menüjéből lehet telepíteni.
- [ ] **Szövegek** angolul és magyarul (`shared/src/androidMain/res/values*/strings.xml`), a `web_install_*` bővítésével.
- [ ] **Útmutató:** `docs/guide.md` és `docs/guide.hu.md`, *A webes app* rész.
- [ ] **Kipróbálás:** Chrome vagy Edge (telepítés, *Most nem*, újratöltés, *Beállítások*), Android, iPhone, iPad, Mac Safari, Firefox; telepített ablakban ne jelenjen meg semmi.

## Csak web: az asztali és az Android app megszüntetése (szándék, törölni még nem kell)

Cél: kevesebb build-probléma, és a saját napi használat is a webes appot próbálja, hogy az iPhone-os és Maces felhasználóknak biztosan jó legyen.

Tudni kell hozzá:

- Az Android Chrome nem ugyanaz, mint az iPhone Safarija: az értesítés, a tárolás, a telepítés és a hang eltérhet. Az iPhone-os és Maces működést valódi Apple-eszközön is ki kell próbálni.
- Androidon is elvész a megbízható emlékeztető zárt appnál (helyette Web Push, 14 napig) és a hangerőgombos malaszámlálás.

Teendők, ebben a sorrendben:

- [ ] **Átállás kipróbálása:** a saját telefonon a webes app napi használatra, az adatok szinkronnal átvéve.
- [ ] **Közös fájlok kiköltöztetése:** a szövegek a `shared/src/androidMain/res/values*/strings.xml`-ben, a hangok az `app/src/main/res/raw`-ban vannak, a webes build is innen veszi őket. Törlés előtt át kell tenni (`shared/build.gradle.kts`, `web/build.gradle.kts`, `scripts/make_chime.sh`, `ChimeTest.kt`).
- [ ] **Tesztek átmentése:** a `desktop/src/test` 193 tesztjéből csak kb. 21 szól egyértelműen asztali dologról, a többi nagyrészt közös viselkedést ellenőriz; új tesztkörnyezet kell nekik (`TestApp`, `DesktopState` helyett). A `shared` `desktop` JVM-célja a tesztekhez maradhat. Az `app` tesztjeit is át kell nézni, mielőtt törlődnek.
- [ ] **Búcsúkiadás** asztalra és Androidra: nincs több frissítés, az adatok szinkronnal vagy exporttal átvihetők a webre. Enélkül a régi appok nem létező kézi letöltést ajánlanának.
- [ ] **Törlés és átírás:** az `app` és a `desktop` modul, a `shared` `androidMain` és `desktopMain` éles része, az önfrissítő; `docker/windows`, `docker/linux`, az emulátoros tesztek, az Android SDK a Docker-képből; `scripts/build_windows.sh`, `scripts/build_linux.sh`, a kiadási kulcs szkriptje, a `dev.sh` és a `scripts/publish.sh` érintett részei; `.github/workflows/build.yml`.
- [ ] **Leírások:** README, útmutató és fejlesztői leírás mindkét nyelven, a hibabejelentő sablon, valamint a repassylaszlo.hu oldala.
