<p align="center"><img src="docs/icoon.png" width="120" alt="VochtLog-icoon: een lachende waterdruppel met een klein geel druppeltje"></p>
<h1 align="center">VochtLog</h1>
<p align="center">Eenvoudig bijhouden hoeveel je drinkt en plast. Alles blijft op je telefoon.</p>

VochtLog is een Nederlandstalige Android-app (Android 8 en hoger). Je noteert een drankje met één tik, vult bij plassen het aantal cl in en ziet meteen het verschil. Poepen kun je ook noteren.

## Schermen

| Vandaag | Drankje kiezen | Nieuw drankje |
|:---:|:---:|:---:|
| <img src="docs/screenshots/vandaag.png" width="240" alt="Startscherm met totalen, knoppen en metingen van vandaag"> | <img src="docs/screenshots/drinken.png" width="240" alt="Raster met dranken en plaatjes"> | <img src="docs/screenshots/nieuw-drankje.png" width="240" alt="Eigen drankje toevoegen"> |

| Poepen | Overzicht | Donker thema |
|:---:|:---:|:---:|
| <img src="docs/screenshots/poepen.png" width="240" alt="Uiterlijk, bloed ja of nee en notitie"> | <img src="docs/screenshots/overzicht.png" width="240" alt="Weekoverzicht met grafiek en tijdlijn"> | <img src="docs/screenshots/donker.png" width="240" alt="Weekoverzicht in donker thema"> |

De screenshots tonen verzonnen voorbeeldgegevens.

## Wat kan het?

- **Drinken:** 26 dranken met plaatjes in zes categorieën, met zoeken en favorieten. Lang indrukken voor een andere hoeveelheid.
- **Eigen dranken:** met naam, cl, categorie en een getekend plaatje of eigen foto. Zonder vaste cl vraagt de app het elke keer.
- **Plassen:** altijd met het aantal cl.
- **Poepen:** hoe het eruitziet (meerdere keuzes mogelijk), bloed ja/nee en een optionele notitie.
- **Aanpassen:** tik op een meting om de tijd of inhoud te wijzigen of hem te verwijderen.
- **Vaste melding:** je tellers staan in het meldingenscherm. Veeg je hem weg, dan komt hij meteen terug; stoppen doe je met **Melding stoppen** in de app.
- **Overzicht:** per dag, week, periode of alles, met grafiek en tijdlijn.

**Start** begint de eerste meetperiode. **Reset** zet de tellers op 0 en begint een nieuwe periode; oude metingen blijven bewaard.

## Exporteren

Je exporteert wat je in het overzicht hebt gekozen. Je kunt het bestand opslaan of delen.

- **CSV:** één regel per meting, met puntkomma's en decimale komma's voor Nederlandse Excel.
- **Afbeelding (PNG):** totalen, grafiek en tijdlijn. Boven de 150 metingen alleen dagtotalen, van maximaal 120 dagen.

<details>
<summary>Voorbeeld van een geëxporteerde afbeelding</summary>
<img src="docs/screenshots/export.png" width="480" alt="Weekexport met totalen, grafiek en tijdlijn">
</details>

## Privacy

- Geen account en geen internetpermissie.
- Gegevens staan in een lokale database en gaan niet mee in de Android-back-up.
- Ben je je telefoon kwijt of verwijder je de app, dan zijn de gegevens weg. Exporteer dus af en toe. Een export opnieuw inlezen kan niet.

VochtLog is een notitiehulpmiddel en geeft geen medisch advies.

## Installeren

Download `VochtLog.apk` bij de [nieuwste release](https://github.com/ericbruggema/vochtlog/releases/latest) en tik erop. Android vraagt om "installeren uit onbekende bron" toe te staan.

## Bouwen

Nodig: JDK 17 en de Android SDK met platform 35. Zet `ANDROID_HOME`, of `sdk.dir` in `local.properties`.

```sh
./gradlew testDebugUnitTest assembleRelease
```

De APK staat daarna in `app/build/outputs/apk/release/`. Gebruik op Windows een korte mapnaam; heel lange paden laten de build mislukken.

- **Ondertekening:** de release gebruikt de debug-sleutel van de computer waarop je bouwt. Een update installeert alleen over een versie met dezelfde sleutel.
- **App-ID:** die is `nl.drinkplas`, de eerste werknaam. Laat die zo, anders ziet Android het als een nieuwe app zonder je gegevens.

## Code

Kotlin, Jetpack Compose en Room. Alles staat in `app/src/main/java/nl/drinkplas/`:

| Bestand | Inhoud |
|---|---|
| `Data.kt` | Database en standaarddranken |
| `Logica.kt` | Totalen, periodes, zoeken en CSV |
| `VandaagScherm.kt` | Startscherm en invoer |
| `DrankenScherm.kt` | Dranken kiezen en beheren |
| `OverzichtScherm.kt` | Overzicht en exportkeuze |
| `Grafiek.kt`, `Export.kt` | Grafiek, afbeelding en delen |
| `Melding.kt` | Vaste melding met de tellers |
| `InfoDialoog.kt` | Korte info en link naar GitHub |
| `Icoon.kt` | Getekende plaatjes |
