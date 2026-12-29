# Tawa – teendők

Az elkészült tételek: [2026-12-29](docs/todo-archive/2026-12-29.md), [2026-12-28](docs/todo-archive/2026-12-28.md).

## Fejlesztői környezet és kód (2026-12-29)

- [ ] **A `dev.cmd` alapból még a Debiant indítja**, ahol a Docker le van tiltva. Addig `$env:TAWA_WSL = 'Ubuntu'` kell a parancsok elé.
- [ ] **Két `detekt` hiba:** `AppGraphModule.kt` (túl sok függvény) és `AndroidAppParts.kt` (túl sok paraméter).
- [ ] **A kiadás elfogy a memóriából** (6 GB-os WSL), ha a Gradle párhuzamosan dolgozik. 2026-12-29-én csak a build ideiglenes `org.gradle.parallel=false`, `org.gradle.workers.max=1` beállításával ment le; érdemes a `publish.sh`-ba tenni.

## Kipróbálandó (2026-12-29)

- [ ] **Betűméret Androidon:** a szélső értékek, a párbeszédablakok, és kézzel választott nyelv mellett a rendszer betűmérete.
- [ ] **Webes értesítések valódi böngészőben:** a sáv és az engedélykérés az első gyakorlatnál (eddig csak hamis engedélykezeléssel próbáltuk).

## Hibák (2026-12-27)

- [ ] **Lejárt figyelmeztetés „Kezdem” gombja nem indítja az időmérést** (Windows). A weben javítva és böngészőben ellenőrizve (4fbd5ec). Windowson nem sikerült reprodukálni, az ok ismeretlen; a sikertelen indítás már nem jelenik meg sikeresként. **Félretéve:** akkor vesszük elő, ha újra előjön.

## Webes maradék (a webes verzió a Windows-hoz képest)

- [ ] **Záró csengő háttérlapon:** a lejátszás elindul, de a hangot és a valódi háttérlapot fülre kell ellenőrizni.

## Ellenőrzés és kiadás előtt

- [ ] **iPhone-próba** ideiglenes címen (a közzététel előtt jóváhagyás kell).
