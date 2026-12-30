# Tawa – teendők

Az elkészült tételek: [2026-12-30](docs/todo-archive/2026-12-30.md), [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Kipróbálandó (2026-12-30)

- [ ] **Kezdő ima a weben, valódi egérrel és telefonon:** határozott túlgörgetésre bezáródik-e. A böngészőben csak azt sikerült ellenőrizni, hogy a kis bökés nem zárja be.
- [ ] **A „Később” gomb a webes emlékeztető ablakában,** telefonon: ezt képernyőn még nem láttuk.

## Fejlesztői környezet és kód (2026-12-30)

- [ ] **A típusfeloldásos `detektMain` észrevételei** (kb. 58: `UnreachableCode`, `InjectDispatcher`, `RedundantSuspendModifier`) az `app`, a `shared` és a `desktop` modulban; a sima `detekt` hibátlan.
- [ ] **A törlést végigvivő emulátoros teszt** (`CoreFlowE2ETest`) kétszer időtúllépett, harmadszorra átment.

## Ötletek a továbbfejlesztéshez (2026-12-30, nem vállalt teendők)

1. **Halasztás megadott időre:** a „Később” mellett „10 perc múlva” és „1 óra múlva”; most a „Később” után az emlékeztető már nem szól újra.
2. **Emlékeztető a hét napjai szerint:** egy időpont csak bizonyos napokon szóljon (pl. hétköznap 6:30, hétvégén 8:00).
3. **Heti cél:** a napi cél mellett „hetente 3-szor” is, a nem mindennapos gyakorlatokhoz (jóga, csikung).
4. **Androidos kezdőképernyő-widget:** a mai gyakorlatok állása, egy érintéssel „Kész” vagy „Kezdés”.
5. **Értesítés bezárt webappnál (Web Push):** a relay időzítve ébresztené a telepített iPhone-os appot; csak időpontot kapna, a gyakorlat nevét nem.
6. **Válasz közvetlenül az értesítésből:** időmérés nélküli gyakorlatnál „Kész” gomb az androidos értesítésen.
7. **Kíméletes visszahívó:** néhány kihagyott nap után egyetlen barátságos emlékeztető, választható szünettel.
8. **Szakaszos ülés:** több egymás utáni rész egy időmérőben (pl. ülés, séta, ülés), mindegyik végén gonggal.
9. **Mentés előnézete:** importálás előtt látszódjon, mi van a fájlban, és mi változna.
10. **Keresés a jegyzetekben:** az ülésekhez írt szavak egy helyen, szűrhetően.
