# Tawa – teendők

Az elkészült tételek: [2026-12-30](docs/todo-archive/2026-12-30.md), [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Kipróbálandó (2026-12-30)

- [x] **Kezdő ima a weben, valódi egérrel és telefonon:** határozott túlgörgetésre bezáródik-e. A böngészőben csak azt sikerült ellenőrizni, hogy a kis bökés nem zárja be.
- [x] **A „Később” gomb a webes emlékeztető ablakában:** böngészőben, 375 és 320 képpont széles nézetben egy sorban, olvashatóan látszik, és megnyomva bezárja az ablakot. Valódi telefonon még nem néztük.
- [ ] **Web Push valódi iPhone-on** (a kiadás után): a kezdőképernyőre tett appnál bezárva is megjön-e a jelzés.

## Fejlesztői környezet és kód (2026-12-30)

- [x] **A törlést végigvivő emulátoros teszt** (`CoreFlowE2ETest`): 10 futásból 10 átment (2026-12-30).

## 2026-12-30 teendők

- [x] **Az ima beállítása az időmérős gyakorlatoknál nem mindig ment át szinkronnal** (`053ec21`). Az imák szövege és be-/kikapcsolása most szinkronizálódik; minden eszközön az új változat kell hozzá. Valódi eszközökön még nem próbáltuk.
- [x] **Heti cél:** a napi cél mellett „hetente 3-szor” is, a nem mindennapos gyakorlatokhoz (jóga, csikung) (`582c740`).
- [x] **Értesítés bezárt webappnál (Web Push):** elkészült és helyben kipróbáltuk; a közvetítő csak időpontokat kap, a gyakorlat nevét nem. Élesítés előtt: a `relay` telepítése és a `VAPID_KEY` titok beállítása (`relay/README.md`).
- [x] **Kíméletes visszahívó:** néhány kihagyott nap után egyetlen barátságos emlékeztető, választható szünettel (`4ce3a0a`).
- [x] **Keresés a jegyzetekben:** az ülésekhez írt szavak egy helyen, szűrhetően (`33f3dac`).
