# Tawa – teendők

Az elkészült tételek: [2026-12-31](docs/todo-archive/2026-12-31.md), [2026-12-30](docs/todo-archive/2026-12-30.md), [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Kipróbálandó (2026-12-31)

- [ ] **A webes szinkron:** a frissítés után hiba nélkül egyezik-e a telefonnal.
- [ ] **A webes adatok:** megvannak-e a jegyzetek, percek és málaszámok; a régi driverhiba üresnek olvashatta és visszaírhatta őket. A régi webes mentések hiányosak lehetnek.
- [ ] **Web Push valódi iPhone-on:** a kezdőképernyőre tett appnál bezárva is megjön-e a jelzés.
- [ ] **Az imák szinkronizálása valódi eszközök között.**

## Csak web: az asztali és az Android app megszüntetése (eldöntve)

Egyetlen kiadás marad, a web (`https://tawa.repassylaszlo.hu`). A részletek: [docs/web-only-plan.md](docs/web-only-plan.md).

### A kiadás után

- [ ] A saját eszközök átállítása még aznap (a régi appok két nap múlva maguktól is frissülnek).
- [ ] `publish` alapból csak web (`scripts/publish.sh`, `dev.sh`, `dev.cmd`), még az első webes javítás előtt; a `latest` kiadás és a fájljai örökre változatlanok.
- [ ] `.github/workflows/build.yml` törlése, `utolso-nativ` címke.
- [ ] **Telepítés felajánlása:** kipróbálás valódi eszközökön (Chrome, Android, iPhone, iPad, Mac Safari), és a `docs/guide*.md` kiegészítése.
- [ ] A webes szinkronhiba (`ClassCastException: Cannot cast null to kotlin.String` a telefonos webappban): még nincs javítva. A napló most a lépést is kiírja; kell a telefon típusa és naplója.
- [ ] `docs/guide*.md`, `docs/development*.md`, a film szövegei: a natív appok nélkül.
- [ ] Az elveszett funkciók (rezgés, „Ne zavarj”, gong zárolt telefonon) felsorolása az útmutatóban.
- [ ] Webes visszatöltés: a fájlválasztó `.json` kiterjesztést is fogadjon el.
- [ ] A weben egyszerre csak egy figyelmeztető kártya.
- [ ] Néhány héttel később: a natív kód törlése (előtte a szövegek, hangok és tesztek átmentése).
