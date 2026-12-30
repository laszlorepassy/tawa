# Tawa – teendők

Az elkészült tételek: [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Fejlesztői környezet és kód (2026-12-29)

- [ ] **Az emulátoros tesztek (`.\dev test`) nem futnak ezen a gépen:** a Docker Desktop `docker-vmm` motorja nem ad `/dev/kvm`-et. Vagy a WSL 2 motorra kell visszaállni (WSL újratelepítésével), vagy máshol kell futtatni őket.
- [ ] **Két `detekt` hiba:** `AppGraphModule.kt` (túl sok függvény) és `AndroidAppParts.kt` (túl sok paraméter).
- [ ] **A kiadás elfogy a memóriából** (6 GB-os WSL), ha a Gradle párhuzamosan dolgozik. 2026-12-29-én csak a build ideiglenes `org.gradle.parallel=false`, `org.gradle.workers.max=1` beállításával ment le; érdemes a `publish.sh`-ba tenni.
- [ ] **A Docker Desktop kb. 2 GB memóriát kap**, a buildhez ez valószínűleg kevés; a Settings → Resources alatt érdemes megemelni 6 GB-re

## Kipróbálandó (2026-12-29)

- [x] **Betűméret Androidon:** a szélső értékek, a párbeszédablakok, és kézzel választott nyelv mellett a rendszer betűmérete.
- [x] **Webes értesítések valódi böngészőben:** a sáv és az engedélykérés az első gyakorlatnál (eddig csak hamis engedélykezeléssel próbáltuk).

## Hibák

- [ ] a webes felületen előjött az igen nem később felugró ablak és több sorba tört a később gomb tartalma 

- [ ] webes felületen próbáltam egy icipicit tovább pörgettem a kezdő imát és rögtön eltűnt nagyon nehéz elolvasni az utolsó sorait a kezdő imának, komolyabb túlpörgetés után tűnjön csak el 

- [ ] a without a timer típusú gyakorlásokhoz legyen egy szám megadási lehetőség is, hogy naponta hányszor akarjuk megcsinálni (most csak egyszer, ez jó alapértelmezett érték)

## Független hibavizsgálat és ötletek (2026-12-30)

- [ ] **Hibavizsgálat és ötletgyűjtés Opus ügynökkel:** független átnézés hibákra, és javaslatok a továbbfejlesztésre.

### Ötletek a továbbfejlesztéshez (nem vállalt teendők)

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

## Webes maradék (a webes verzió a Windows-hoz képest)

- [ ] **Záró csengő háttérlapon:** a lejátszás elindul, de a hangot és a valódi háttérlapot fülre kell ellenőrizni.
