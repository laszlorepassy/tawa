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

## Csak web: az asztali és az Android app megszüntetése (eldöntve)

Egyetlen kiadás marad, a web (`https://tawa.repassylaszlo.hu`). A részletek: [docs/web-only-plan.md](docs/web-only-plan.md).

### A búcsúkiadás (2026-12-31)

- [ ] Web elsőként: telepítés felajánlása, visszatöltés a kezdőlapról, a frissítés nem kapcsolható ki.
- [ ] Búcsúváltozat Androidra, Windowsra és Linuxra: mentés fájlba, útmutató a webre, eltávolítás (mindig elérhető).
- [ ] README, repassylaszlo.hu: egy app minden eszközre.

### A kiadás után

- [ ] A saját eszközök átállítása még aznap (a régi appok két nap múlva maguktól is frissülnek).
- [ ] `publish` alapból csak web (`scripts/publish.sh`, `dev.sh`, `dev.cmd`), még az első webes javítás előtt; a `latest` kiadás és a fájljai örökre változatlanok.
- [ ] `.github/workflows/build.yml` törlése, `utolso-nativ` címke.
- [ ] A webes szinkronhiba (`ClassCastException: Cannot cast null to kotlin.String` a telefonos webappban): még nincs javítva. A napló most a lépést is kiírja; kell a telefon típusa és naplója.
- [ ] `docs/guide*.md`, `docs/development*.md`, a film szövegei: a natív appok nélkül.
- [ ] Az elveszett funkciók (rezgés, „Ne zavarj”, gong zárolt telefonon) felsorolása az útmutatóban.
- [ ] Webes visszatöltés: a fájlválasztó `.json` kiterjesztést is fogadjon el.
- [ ] A weben egyszerre csak egy figyelmeztető kártya.
- [ ] Néhány héttel később: a natív kód törlése (előtte a szövegek, hangok és tesztek átmentése).
