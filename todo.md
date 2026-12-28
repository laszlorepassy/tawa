# Tawa – teendők

## Új teendők (2026-12-27)

- [x] **Mobil: lapozás az alsó menü képernyői között.** Az alul látható Gyakorlatok, Emlékeztetők és Statisztika képernyők között húzással (lapozó mozdulattal) is lehessen váltani, a sávra koppintás mellett. (c681d75; telefonon még nem próbáltuk.)
- [x] **Lapozás a többi képernyő között is**, ahol van értelme és technikailag lehetséges (a mobilos navigációban). Átnézve: máshová nem került lapozás, mert a többi képernyő nem sorozat, vagy ütközne a húzásos törléssel és a vízszintes görgetéssel.
- [x] **Névjegy: weblap-hivatkozás.** A Névjegy képernyőn az utolsó előtti bejegyzésként jelenjen meg a weblap a megfelelő nyelven: (fa408ef)
  - magyarul: https://repassylaszlo.hu/tawa/
  - angolul: https://repassylaszlo.hu/en/tawa/
- [x] **Érdemek felajánlása:** „megvilágosodás” helyett „felébredés”, angolul „awakening” (638229c, faf7e3d).

## Hibák (2026-12-27)

- [ ] **Lejárt figyelmeztetés „Kezdem” gombja nem indítja az időmérést** (Windows). A weben javítva és böngészőben ellenőrizve (4fbd5ec). Windowson nem sikerült reprodukálni, az ok ismeretlen; a sikertelen indítás már nem jelenik meg sikeresként. **Félretéve:** akkor vesszük elő, ha újra előjön.
- [x] **Web: a „Kezdem” után nem nyílik meg az időzítő képernyő.** (4fbd5ec, böngészőben ellenőrizve.)

## Webes maradék (a webes verzió a Windows-hoz képest)

- [ ] **Záró csengő háttérlapon:** a lejátszás elindul, de a hangot és a valódi háttérlapot fülre kell ellenőrizni.
- [x] **A webes mentés csak letöltés legyen:** a mappaválasztás és a mappába írt másolatok kikerülnek; a heti mentés megmarad úgy, hogy egy hétnél régebbi utolsó mentés esetén az alkalmazás magától elindít egy letöltést (ezzel a mappás listázás és törlés, a régi `tawa-backup-…` másolatok és a Chrome/Edge korlát tétele is megszűnik). (74aa311; böngészőben még nem próbáltuk.)
- [x] **Előre-gomb:** a bezárt képernyő nem nyitható újra (a `BackHandler` felülete nem engedi). Döntés: így marad.
- [x] **Bezárt lap ülés közben:** a webes változat is csak a ténylegesen ült időt rögzítse, mint a Windows-os. (d8087ed; böngészőben még nem próbáltuk.)

## Kódrendezés

- [x] **Android: „Jelzés és hang” sor** külön példány az `AndroidSittingSignals`-ban (`PhoneSittingSettings.kt`); a webes és asztali közös `SittingSignalRow`-ba kell vinni. (f5191f4)

## Ellenőrzés és kiadás előtt

- [ ] **iPhone-próba** ideiglenes címen (a közzététel előtt jóváhagyás kell).
- [x] **Firefox-próba** a weben. (Saját gépen jól megjelenik.)
- [ ] **Merge utáni fordítás:** a `main` ágon a `GuideTest.kt` (a 387feaa commitból) dátumkezelése a `kotlinx-datetime`-re állítandó, ha nem fordul le.
- [ ] **`tawa-webwork` konténer és kötete** törlése a munka végén (most megmaradt).
