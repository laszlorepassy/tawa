<p align="center">
  <img src="docs/icon.png" width="128" alt="A Tawa ikonja: arany dordzse sötétkék alapon">
</p>

<h1 align="center">Tawa</h1>

<p align="center">
  <strong>Segítő a napi meditációhoz: emlékeztetők, időmérő az ülésekhez és málászámláló.</strong><br>
  Webapp: bármely böngészőben fut, telepíthető, és internet nélkül is működik. Ingyenes, nyílt forráskódú, nincs benne reklám, és fiók sem kell hozzá.
</p>

<p align="center">
  <strong><a href="https://repassylaszlo.hu/tawa/">Weblap</a></strong>
  · <strong><a href="README.md">In English</a></strong>
  · <a href="#megnyitás">Megnyitás</a>
  · <a href="docs/guide.hu.md">Útmutató</a>
  · <a href="#mit-tud">Mit tud?</a>
  · <a href="#adatvédelem">Adatvédelem</a>
  · <a href="#visszajelzés">Visszajelzés</a>
  · <a href="docs/development.hu.md">Fejlesztőknek</a>
</p>

## Megnyitás

**[Telepítsd a Tawát](https://repassylaszlo.hu/tawa/)** a nagy zöld gombbal: nem kell semmit letölteni. A böngészőből települ (iPhone-on: *Megosztás*, majd *Főképernyőhöz adás*); ekkor saját ikonja és ablaka lesz, internet nélkül is fut, és magától frissül.

A korábbi androidos, windowsos vagy linuxos appról váltasz? Ott exportáld az adataidat, itt pedig importáld.

A Tawa szól a választott időpontokban, hanggal kezdi és zárja az ülést, és egyszerűen feljegyzi, mit gyakoroltál. Használhatod a nap során elosztott rövid ülésekhez, egyetlen hosszabb üléshez, málában számolt gyakorlatokhoz vagy olyan gyakorlatsorhoz is, amelyet csak kipipálsz. Eredetileg dzogcsen gyakorlóknak készült, de bárki használhatja meditációhoz, akár buddhista, akár nem.

Az emlékeztető lehetőség, nem kötelesség. A napi cél lehet kevesebb, mint ahány emlékeztető van; az elmulasztott időpont nem számít kudarcnak, és ha a cél megvan, az aznapi többi emlékeztető már nem szól.

## Mit tud?

- **Emlékeztetők** a saját időpontjaidban, akár naponta többször, *Igen*, *Nem* vagy *Később* válasszal. Bezárt appnál webes értesítésként érkeznek, ha bekapcsolod.
- **Időmérő az ülésekhez** 1-től 180 percig, hangtálakkal, választható ülés közbeni gonggal, kezdőimával és érdemfelajánlással.
- **Málászámláló:** koppintással számol, napi és teljes céllal, például ngöndróhoz.
- **Történet** napra, hétre és hónapra, grafikonokkal, megjegyzésekkel és Markdown-exporttal.
- **Szinkronizálás** az eszközeid között, végpontok között titkosítva: egyszer olvasol be vagy illesztesz be egy kódot. Az egy hálózaton lévő eszközök közvetlenül küldik át az adatokat. Fiók nem kell.
- **Biztonsági mentés** fájlba, hetente egyet is.
- Magyarul és angolul, világos és sötét megjelenéssel.

Minden részletesen: [**Felhasználói útmutató**](docs/guide.hu.md).

## Adatvédelem

- Nincs fiók, reklám vagy adatgyűjtés. A bejegyzéseid az eszközödön maradnak, hacsak nem exportálsz vagy osztasz meg egy fájlt, vagy nem kapcsolod be a szinkronizálást.
- A szinkronizálás végpontok között titkosított: a közvetítő nem tudja elolvasni a bejegyzéseket. A legutóbbi állapotot titkosítva megőrzi a többi eszközödnek. A kódot ne add oda másnak.
- A mentésfájlok titkosítatlanok, és a heti mentés alapból be van kapcsolva.

Bővebben az útmutatóban: [adatvédelem](docs/guide.hu.md#adatvédelem).

## Visszajelzés

Hibát találtál, vagy van egy ötleted? [Írd meg itt](https://github.com/laszlorepassy/tawa/issues/new/choose), magyarul vagy angolul. Az appból is ide jutsz, a névjegy oldalról. Ingyenes GitHub-fiók kell hozzá, és amit írsz, az nyilvános, ezért személyes dolgot ne írj bele.

Ha tetszik a Tawa, [meghívhatsz egy sütire](https://paypal.me/repassyl) 🍪.

## Fejlesztőknek

TypeScript, Svelte és SQLite a böngészőben. Node.js-szel, a `web-ts` mappában: `npm install`, majd `npm run dev`. Tesztelés és kiadás: [docs/development.hu.md](docs/development.hu.md). A korábbi Kotlin appok az [`archive` ágon](https://github.com/laszlorepassy/tawa/tree/archive) vannak.

## Licenc

A Tawa szabad szoftver a [GNU General Public License](LICENSE) 3-as vagy későbbi változata alatt: bárki használhatja, módosíthatja és továbbadhatja, és ami belőle készül, annak ugyanilyen szabadnak kell maradnia, nyílt forráskóddal. A [harmadik felek közleményei](THIRD_PARTY_NOTICES.md) felsorolják, mire épül. Az időmérő gyűrűje Andrea [Zazen](https://github.com/tupini07/zazen) nevű appjáét követi. Ami a Constanzából és a Zazenből származik, az MIT licenc alatt marad.
