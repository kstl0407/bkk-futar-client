# BKK FUTÁR Kliens

Egy asztali Java alkalmazás a budapesti tömegközlekedés menetrendjének lekérdezéséhez és útvonaltervezéshez, a [BKK FUTÁR API](https://futar.bkk.hu) felhasználásával.

## Funkciók

- **Megálló keresés** – Megállók keresése név vagy GPS-koordináták alapján
- **Járatok megjelenítése** – Egy megállónál induló járatok listázása; dupla kattintással részletes járatinformáció és irányválasztó nyílik meg
- **Útvonaltervezés** – Két megálló között optimális útvonal tervezése megadott indulási vagy érkezési időpont alapján; támogatott közlekedési módok: busz, metró, villamos, trolibusz, HÉV, vonat, hajó, séta
- **Útvonal mentése TXT fájlba** – A megtervezett útvonal részletes menetrenddel (indulás/érkezés időpontjai, közlekedési módok, időtartamok, távolságok) `.txt` fájlba exportálható; **a pontos útvonaltervet a felhasználó a fájl mentése után kapja meg egy `.txt` fájlban**
- **Kedvencek kezelése** – Kedvenc megállók és útvonalak mentése és gyors betöltése; az adatok JSON formátumban tárolódnak (`~/.bkk_futar/bkk_futar_favorites.json`)

## Technológiai stack

| Technológia | Verzió |
|---|---|
| Java | 17 |
| JavaFX | 21 |
| Maven | Wrapper (mvnw) |
| org.json | 20250107 |

## Projekt struktúra

```
src/main/java/projekt/futarclient/
├── MainApp.java                    # Alkalmazás belépési pontja
├── api/
│   └── FutarApiClient.java         # HTTP kliens a BKK FUTÁR API-hoz
├── controller/
│   ├── MainController.java         # Fő ablak vezérlő
│   ├── StopController.java         # Megálló részletek vezérlő
│   ├── DirectionController.java    # Irányválasztó dialógus vezérlő
│   ├── RouteController.java        # Járat részletek vezérlő
│   └── FavoritesController.java    # Kedvencek kezelő vezérlő
└── model/
    ├── Stop.java                   # Megálló adatmodell
    ├── RouteSegment.java           # Útvonalszakasz modell
    ├── RouteStop.java              # Útvonal megállója modell
    ├── RouteSaver.java             # Útvonalterv TXT fájlba mentése
    ├── FavoritesManager.java       # Kedvencek kezelése és perzisztencia (singleton)
    ├── FavoriteStop.java           # Kedvenc megálló modell
    └── FavoriteRoute.java          # Kedvenc útvonal modell
```

## Futtatás

### Előfeltételek

- Java 17+
- Maven (vagy a mellékelt `mvnw` wrapper)



## Az útvonalterv mentése

1. Keressen rá a kiinduló és a cél megállóra
2. Állítsa be az indulási/érkezési időpontot (opcionális)
3. Kattintson az **„Útvonaltervezés"** gombra
4. A tervezett útvonal megjelenik az eredménymezőben
5. Kattintson a **„Mentés"** gombra – megjelenik egy fájlmentő ablak
6. Válasszon mentési helyet és fájlnevet, majd erősítse meg
7. **A részletes útvonalterv (indulási/érkezési idők, közlekedési módok, menetidők) automatikusan a kiválasztott `.txt` fájlba kerül**

A fájl alapértelmezett neve: `utvonal_<honnan>_<hova>.txt`

## Kedvencek

- A csillag ikonos gombokkal a kiválasztott megálló vagy útvonal kedvencnek jelölhető
- A kedvencek a legördülő listákból betölthetők
- A „Kedvencek kezelése" gombbal megnyíló ablakban a kedvencek megtekinthetők, átrendezhetők és törölhetők
- A kedvencek automatikusan mentődnek: `~/.bkk_futar/bkk_futar_favorites.json`

## Megjegyzések

- Az alkalmazás a nyilvánosan elérhető BKK FUTÁR API-t használja
- Koordinátás keresés esetén (pl. `47.4979, 19.0402`) az alkalmazás az 500 m-es körzetben lévő legközelebbi megállót keresi meg
- Az útvonaltervező az átszállások száma, a menetidő és a gyaloglási távolság alapján választja ki a legjobb alternatívát
