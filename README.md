# Job Tracker

Ein Tool, das die Stellenbörse der Bundesagentur für Arbeit regelmäßig nach neuen
Ausbildungsplätzen durchsucht, die Treffer nach Stichwörtern filtert und neue Angebote
per Telegram meldet. Gefundene Angebote werden in einer Datenbank gespeichert und
lassen sich über eine passwortgeschützte Weboberfläche oder die REST-API verwalten (zum
Beispiel als „interessant“ oder „beworben“ markieren und mit Notizen versehen).

Das Projekt ist ein Lernprojekt: Es begann als Konsolenprogramm und wurde zu einer
Spring-Boot-Anwendung ausgebaut.

## Funktionen

- Abruf der Ausbildungsangebote über die Jobsuche-API der Bundesagentur für Arbeit
- Mehrere Suchprofile (Beruf, Ort, Umkreis, Pflicht- und Ausschlusswörter)
- Filter nach Stichwörtern im Titel (Groß- und Kleinschreibung egal)
- Erkennung neuer Angebote über die Datenbank, jedes Angebot wird nur einmal gemeldet
- Benachrichtigung per Telegram-Bot, eine Nachricht pro neuem Angebot
- Status pro Angebot: `NEU`, `INTERESSANT`, `BEWORBEN`, `ABGESAGT`, `KEIN_INTERESSE`
- Freie Notiz pro Angebot, zum Beispiel warum es nicht in Frage kommt
- Login mit Benutzername und Passwort, Schutz gegen CSRF
- Angebote, die zu keinem Suchprofil mehr passen, werden ausgeblendet (nicht gelöscht)
- Weboberfläche zum Durchsehen der Angebote und zum Verwalten der Suchprofile
- REST-API für Angebote und Suchprofile, mit Validierung und einheitlichen Fehlerantworten
- Automatischer Abruf in einstellbarem Abstand

## Technik

- Java 25, Maven
- Spring Boot 4 (Web MVC, Data JPA, Validation, Scheduling, Security)
- H2 als Datenbank für lokale Nutzung und Tests, PostgreSQL im Hosting
- Docker, betrieben auf Railway
- Tests mit JUnit 5, Mockito, AssertJ und MockMvc

## Voraussetzungen

- JDK 25
- Maven
- Optional: ein Telegram-Bot (Token und Chat-ID), wenn Benachrichtigungen gewünscht sind

## Einrichtung

### Login (erforderlich)

Benutzername und Passwort werden über die Umgebungsvariablen `APP_USER` und
`APP_PASSWORD` festgelegt. Ohne sie startet die Anwendung nicht. Wähle ein langes
Passwort, das du nirgends sonst benutzt.

```powershell
$env:APP_USER = "<benutzername>"
$env:APP_PASSWORD = "<passwort>"
```

In IntelliJ trägst du die Variablen in der Run-Konfiguration unter *Environment
variables* ein, durch Semikolon getrennt und ohne Anführungszeichen.

### Telegram (optional)

1. In Telegram den verifizierten Bot **@BotFather** öffnen und mit `/newbot` einen Bot anlegen.
   Er schickt ein Token.
2. Dem neuen Bot eine Nachricht schreiben und die Chat-ID über
   `https://api.telegram.org/bot<TOKEN>/getUpdates` ablesen (Feld `chat` → `id`).
3. Beide Werte als Umgebungsvariablen setzen. Sie gehören nicht in den Code und nicht
   ins Repository.

```powershell
$env:TELEGRAM_TOKEN = "<dein-token>"
$env:TELEGRAM_CHAT_ID = "<deine-chat-id>"
```

Ohne diese Variablen startet die Anwendung trotzdem, es werden dann aber keine
Nachrichten verschickt.

### Starten

```bash
mvn spring-boot:run
```

Oder als JAR bauen und ausführen:

```bash
mvn package
java -jar target/job-tracker-0.0.1-SNAPSHOT.jar
```

Die Anwendung läuft danach auf `http://localhost:8080`. Beim ersten Start wird ein
Startprofil in der Datenbank angelegt, das du über die Weboberfläche oder die API ändern
oder ersetzen kannst.

## Weboberfläche

Unter `http://localhost:8080/` erscheint zuerst die Anmeldung, danach eine einfache
Oberfläche, die direkt die REST-API benutzt. Über „Abmelden“ endet die Sitzung. Sie besteht aus einer HTML-Seite mit etwas JavaScript
(`src/main/resources/static/`) und braucht keine zusätzlichen Programme.

**Angebote**

- Liste der gespeicherten Angebote, die neuesten zuerst, mit Link zur Anzeige
- Filter nach Status und Anzahl der Treffer
- Knopf „Jetzt suchen“ startet sofort einen Suchlauf, zum Beispiel nach einer
  Profiländerung („Aktualisieren“ lädt nur die gespeicherte Liste neu)
- Häkchen „Alle anzeigen“ blendet auch Angebote ein, die zu keinem Profil mehr passen
- Solche Angebote sind gekennzeichnet und lassen sich nach Rückfrage löschen
- Status pro Angebot direkt in der Tabelle ändern
- „Kein Interesse“ fragt nach einem Grund (freiwillig) und blendet das Angebot aus
- Notizfeld pro Angebot, gespeichert beim Verlassen des Feldes oder mit Enter

**Suchprofile**

- Alle Profile ansehen, neue anlegen, bestehende bearbeiten oder löschen
- Pflicht- und Ausschlusswörter werden durch Komma getrennt eingegeben

Fehler der API (zum Beispiel ein leerer Ort) werden als Meldung angezeigt.

## Konfiguration

Die Einstellungen stehen in `src/main/resources/application.properties`. Wo eine
Umgebungsvariable angegeben ist, überschreibt sie den Standardwert.

| Einstellung | Bedeutung | Umgebungsvariable | Standard |
|---|---|---|---|
| `scraping.interval` | Abstand zwischen zwei automatischen Abrufen (ISO-8601, zum Beispiel `PT3H` für drei Stunden) | `SCRAPING_INTERVAL` | `PT3H` |
| `scraping.run-on-startup` | Direkt beim Start einmal abrufen | `SCRAPING_RUN_ON_STARTUP` | `false` |
| `telegram.token`, `telegram.chat-id` | Zugang zum Telegram-Bot | `TELEGRAM_TOKEN`, `TELEGRAM_CHAT_ID` | leer |
| `spring.security.user.name`, `spring.security.user.password` | Login | `APP_USER`, `APP_PASSWORD` | keiner, Pflicht |
| `server.address` | Netzwerkadresse, auf der die Anwendung lauscht | `SERVER_ADDRESS` | `127.0.0.1` (nur der eigene Rechner) |
| `server.port` | Port | `PORT` | `8080` |
| `spring.datasource.url` | Datenbank | `DB_URL` | `jdbc:h2:file:./data/jobtracker` |
| `spring.datasource.username`, `spring.datasource.password` | Datenbankzugang | `DB_USER`, `DB_PASSWORD` | `sa`, leer |
| `spring.jpa.show-sql` | SQL-Befehle im Log anzeigen | `SHOW_SQL` | `false` |

Der erste automatische Abruf erfolgt nach Ablauf eines Intervalls, nicht sofort beim
Start. Bitte keinen zu kurzen Abstand wählen: Es ist ein fremder Server, ein Abstand von
mehreren Stunden genügt.

Die H2-Konsole ist abgeschaltet.

## Hosting auf Railway

Das `Dockerfile` baut die Anwendung mit Java 25 und setzt `SERVER_ADDRESS=0.0.0.0`, damit
sie im Container erreichbar ist.

1. Neues Projekt aus dem GitHub-Repository anlegen.
2. Im selben Projekt eine PostgreSQL-Datenbank hinzufügen.
3. Im Dienst der Anwendung diese Variablen setzen (`Postgres` ist der Name des
   Datenbankdienstes):

   ```
   DB_URL=jdbc:postgresql://${{Postgres.PGHOST}}:${{Postgres.PGPORT}}/${{Postgres.PGDATABASE}}
   DB_USER=${{Postgres.PGUSER}}
   DB_PASSWORD=${{Postgres.PGPASSWORD}}
   APP_USER=<benutzername>
   APP_PASSWORD=<langes, zufälliges Passwort>
   TELEGRAM_TOKEN=<token>
   TELEGRAM_CHAT_ID=<chat-id>
   ```

4. Deployen und im Log auf `Started JobTrackerApplication` achten.
5. Unter *Settings → Networking* eine Domain für Port 8080 erzeugen.

Die Datenbank im Hosting beginnt leer, der erste Suchlauf meldet daher alle Treffer. Läuft
parallel eine lokale Instanz mit Telegram-Zugang, kommen Nachrichten doppelt.

## REST-API

| Methode | Pfad | Zweck |
|---|---|---|
| `GET` | `/api/offers` | sichtbare Angebote, optional gefiltert mit `?status=NEU`, mit `?all=true` alle |
| `GET` | `/api/offers/{id}` | ein Angebot |
| `PATCH` | `/api/offers/{id}` | Status ändern, optional mit Notiz (höchstens 500 Zeichen) |
| `DELETE` | `/api/offers/{id}` | inaktives Angebot löschen (aktive werden mit 409 abgelehnt) |
| `GET` | `/api/profiles` | alle Suchprofile |
| `GET` | `/api/profiles/{id}` | ein Suchprofil |
| `POST` | `/api/profiles` | Suchprofil anlegen |
| `PUT` | `/api/profiles/{id}` | Suchprofil ändern |
| `DELETE` | `/api/profiles/{id}` | Suchprofil löschen |
| `POST` | `/api/scraping/run` | sofort einen Suchlauf starten, Antwort `{"success": true}` bzw. `false`, wenn eine Suche fehlschlug |

Pfade ohne Schrägstrich am Ende aufrufen (`/api/offers`, nicht `/api/offers/`).

Alle Endpunkte verlangen eine Anmeldung (im Skript per HTTP Basic). Ändernde Anfragen
(`POST`, `PUT`, `PATCH`, `DELETE`) brauchen zusätzlich das CSRF-Token: Es steht im Cookie
`XSRF-TOKEN` und wird im Header `X-XSRF-TOKEN` zurückgeschickt.

### Welche Angebote sichtbar sind

Nach jedem Suchlauf gilt ein Angebot als aktiv, wenn mindestens ein Suchprofil es gefunden
hat. Angezeigt werden aktive Angebote und alle, deren Status nicht mehr `NEU` ist, damit
zum Beispiel Bewerbungen nie verschwinden. Eine Ausnahme ist `KEIN_INTERESSE`: Solche
Angebote erscheinen nur beim Filtern nach diesem Status oder mit `?all=true`. Eine Änderung an einem Profil wirkt erst mit dem
nächsten Suchlauf (zeitgesteuert oder über „Jetzt suchen“). Neue Treffer werden auch bei
einem manuellen Lauf per Telegram gemeldet. Scheitert die Suche für ein Profil, bleibt die
Sichtbarkeit unverändert.

Inaktive Angebote können gelöscht werden. Findet ein späterer Suchlauf ein gelöschtes
Angebot wieder, gilt es als neu und wird erneut gemeldet.

### Beispiele

Angebote mit dem Status `INTERESSANT` anzeigen:

```bash
curl -u <benutzername> "http://localhost:8080/api/offers?status=INTERESSANT"
```

`curl` fragt dabei nach dem Passwort.

Body für `PATCH /api/offers/{id}` (die ID hat das Präfix der Quelle, zum Beispiel
`arbeitsagentur:...`):

```json
{ "status": "KEIN_INTERESSE", "notiz": "schlecht erreichbar" }
```

Ohne `notiz` bleibt die vorhandene Notiz erhalten, ein leerer Text entfernt sie.

Body für `POST /api/profiles`:

```json
{
  "berufsbezeichnung": "Fachinformatiker Anwendungsentwicklung",
  "ort": "Dortmund",
  "umkreis": 25,
  "angebotsart": 4,
  "pflicht": ["anwendungsentwicklung"],
  "ausschluss": ["studium"]
}
```

`angebotsart` 4 steht bei der Bundesagentur für Ausbildung bzw. duales Studium. Der
`umkreis` gilt in Kilometern (1 bis 200). `pflicht`: Der Titel muss mindestens eines
dieser Wörter enthalten (leere Liste = kein Pflichtwort). `ausschluss`: Titel mit einem
dieser Wörter werden aussortiert.

In PowerShell `curl.exe` statt `curl` benutzen.

### Fehlerantworten

Fehler haben immer dieselbe Form:

```json
{
  "status": 400,
  "error": "Validierung fehlgeschlagen",
  "fieldErrors": { "ort": "darf nicht leer sein" }
}
```

`fieldErrors` ist bei Validierungsfehlern gefüllt und sonst leer.

## Tests

```bash
mvn test
```

Die Tests laufen mit einer Datenbank im Arbeitsspeicher und verschicken keine
Nachrichten. Sie decken ab:

- Filterlogik (`JobFilterTest`)
- Umwandlung der API-Antwort in Angebote, inklusive Sonderfällen wie fehlendem Datum oder
  fehlender Ortsangabe (`ArbeitsagenturParserTest`)
- Controller, Fehlerformat und Zugriffsschutz mit MockMvc (`OfferControllerTest`,
  `ProfileControllerTest`, `ScrapingControllerTest`)
- Datenbankabfragen (`JobOfferRepositoryTest`)

## Aufbau

```
de.wurow.jobtracker
├── ArbeitsagenturSource    Abruf der Jobsuche-API (HTTP)
├── ArbeitsagenturParser    Umwandlung der JSON-Antwort in Angebote
├── JobSource               Schnittstelle für Datenquellen
├── JobFilter               Filter nach Pflicht- und Ausschlusswörtern
├── ScrapingService         Ablauf: Profile laden, abrufen, filtern, melden, speichern
├── ScrapingScheduler       zeitgesteuerter Aufruf
├── TelegramNotifier        Benachrichtigung
├── JobOffer, SearchProfile Datenbank-Entities (mit Repositories)
├── security                Login und CSRF-Schutz
└── web                     Controller, DTOs und Fehlerbehandlung

src/main/resources/static   Weboberfläche (index.html, app.js, style.css)
```

## Entwurfsentscheidungen

- **Eine Quelle:** Die Bundesagentur für Arbeit bietet eine frei nutzbare Schnittstelle an.
  Andere große Portale verbieten automatisiertes Auslesen in ihren Nutzungsbedingungen
  oder blockieren es. Deshalb werden sie nicht abgefragt. Über das Interface `JobSource`
  lassen sich weitere zulässige Quellen ergänzen, etwa Karriereseiten mit öffentlichen Feeds.
- **Eindeutige IDs:** Angebote bekommen die ID `<quelle>:<referenznummer>`, damit sich
  Nummern verschiedener Quellen nicht überschneiden.
- **Erst senden, dann speichern:** Schlägt das Senden fehl, gilt ein Angebot nicht als
  gesehen und wird beim nächsten Lauf erneut gemeldet, statt unbemerkt verloren zu gehen.
- **Fehler in einer Suche stoppen die anderen nicht:** Fällt die Quelle aus, wird der
  Fehler protokolliert, und die Anwendung läuft weiter.
- **Ausblenden statt löschen:** Unpassende Angebote bleiben gespeichert. So geht kein
  Status verloren, und ein wieder passendes Angebot wird nicht erneut gemeldet.
- **DTOs statt Entities:** Die API gibt eigene Datenobjekte zurück und ist damit
  unabhängig von der Datenbankstruktur.

## Bekannte Einschränkungen

- Es wird nur die erste Ergebnisseite der Jobsuche-API abgerufen (bis zu 100 Treffer je
  Profil). Weitere Treffer würden fehlen oder ausgeblendet.
- Es gibt genau einen Benutzer, und es gibt keine Sperre nach vielen Fehlversuchen beim
  Login. Im Hosting ist deshalb ein langes, zufälliges Passwort wichtig.
- Datenbanken, die vor Einführung von `KEIN_INTERESSE` angelegt wurden, erlauben den neuen
  Wert nicht. Einmalig nötig:
  `ALTER TABLE JOB_OFFER ALTER COLUMN STATUS VARCHAR(30)`
- Die Anwendung muss laufen, damit der Zeitplan greift.
