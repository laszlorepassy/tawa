# Csak web: megvalósítási terv

A teendők a [todo.md](../todo.md) „Csak web” szakaszában vannak.

## Döntések

- A web megy ki elsőként, utána a búcsúváltozatok.
- A búcsúváltozat nem szinkronizál és nem nyitja meg a webappot: mentést kínál fájlba, és leírja, mit tegyen a felhasználó.
- Az eltávolítás mindig elérhető; ha még nincs mentés, előbb rákérdez („Előbb mentek”).
- A képernyő elhalasztható („Később”), a következő indításkor újra megjelenik.
- Linuxra is készül búcsúváltozat.
- Frissítés: nem kapcsolható ki. A felajánlott, de el nem fogadott frissítés a következő indításkor települ.

## Megkötések a búcsúkiadás után

Aki későn frissít vagy sosem, annak a régi appja még évekig futhat. Ezért a webnek és a relaynek:

- az `OLDEST_READABLE_VERSION` nem emelkedhet 4 fölé;
- a mostani mentésfájl-formátumot továbbra is be kell tudni tölteni;
- a relay `/room/…` protokollja nem változhat visszafelé nem kompatibilisen;
- a GitHub `latest` kiadásához nem nyúlunk, a README `#download` és `#letöltés` címsora megmarad.
