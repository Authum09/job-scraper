# Projektkontext: Job Tracker (Ausbildungsplatz-Tracker)

Dieses Dokument fasst Stand, Entscheidungen und offene Punkte zusammen, damit eine neue
Claude-Sitzung (zum Beispiel auf einem anderen Rechner) ohne den alten Verlauf
weiterarbeiten kann. Stand: Anfang Dezember 2026.

## Arbeitsweise (wichtig)

- Der Nutzer ist auf Ausbildungsplatzsuche (Richtung Fachinformatik/Java) und will
  **den Code selbst schreiben**, um zu lernen. Java-Vorkenntnisse: Grundlagen aus dem
  Studium, länger her.
- Claude gibt **Schritt-für-Schritt-Anleitungen, Erklärungen und Code-Reviews**,
  schreibt aber **keinen fertigen Code**, außer der Nutzer bittet ausdrücklich darum.
  (Bisher ausdrücklich angefordert und von Claude geschrieben: Testdaten-JSON, README,
  Weboberfläche, `application.properties` für Tests.)
- Bewährtes Format: Gerüst mit `???`-Lücken, die der Nutzer selbst füllt, dazu eine
  Tabelle, was in jede Lücke gehört, danach "Prüfen"/"Fertig, wenn ..."-Kriterien und die
  typischen Stolpersteine.
- Antworten auf Deutsch. Konkret werden: Klassennamen, Methodensignaturen,
  Fehlerursachen mit der entscheidenden Zeile.
- Bei Fragen zu Code: Dateien im Repo lesen und gezielt Feedback geben. Bei Fehlern erst
  die Ursache an der konkreten Stelle suchen, nicht raten. Bei Problemen mit laufenden
  Diensten ruhig mit `curl` gegen die lokale Anwendung (`localhost:8080`) nachstellen.
- Commit-Stil des Nutzers: Englisch, Befehlsform, klein, ohne Präfix und ohne Punkt
  (`add ...`, `extract ...`, `handle ...`). Ein Commit pro Thema. Claude schlägt Messages
  vor, committet aber nicht selbst.
- Umgebung des Nutzers: Windows 11, IntelliJ IDEA, JDK 25. In PowerShell `curl.exe` statt
  `curl` benutzen, JSON-Bodys aus Dateien lesen (`-d "@datei.json"`). Beispiel-JSONs
  liegen im lokal ignorierten Ordner `http-test/`.

## Projekt

Repo: https://github.com/Authum09/job-scraper

- Branch `master`: altes Konsolenprogramm (v1), als Tag `v1.0` gesichert.
- Branch `spring-boot`: aktueller Stand (Spring-Boot-Anwendung). Siehe "Offene Punkte".

Java 25, Maven, Spring Boot 4.1.2, Paket `de.wurow.jobtracker`.
Funktionsweise: Der `ScrapingScheduler` ruft in einstellbarem Abstand (`scraping.interval`,
ISO-8601, Standard `PT3H`, erster Lauf nach einem Intervall) den `ScrapingService` auf.
Dieser lädt alle `SearchProfile` aus der Datenbank, fragt pro Profil die Quelle ab,
filtert nach Pflicht-/Ausschlusswörtern im Titel, erkennt neue Angebote über
`existsById`, sendet pro neuem Angebot eine Telegram-Nachricht und speichert es erst
danach (erst senden, dann speichern). Fehler pro Profil werden mit `try/catch` geloggt
und stoppen nichts. Nach der Schleife setzt `updateActiveFlags` für alle gespeicherten
Angebote `aktiv` = "ID wurde in diesem Lauf (nach Filter) gefunden", aber nur, wenn alle
Profile fehlerfrei liefen. Unpassende Angebote werden ausgeblendet, nie gelöscht.

### Klassen

- `ArbeitsagenturSource` (implementiert `JobSource`): baut die Such-URL
  (`.../jobsuche-service/pc/v6/jobs`, Header `X-API-Key: jobboerse-jobsuche`, `size=100`),
  ruft sie ab und wirft bei Status != 200 eine `IOException`.
- `ArbeitsagenturParser` (`@Component`): JSON -> `List<JobOffer>`. ID = `arbeitsagentur:` +
  Referenznummer, Link mit der reinen Nummer. Fehlendes Datum -> `null`, fehlender Ort -> leer.
- `JobFilter`, `ScrapingService`, `ScrapingScheduler`, `StartupRunner` (legt beim ersten
  Start ein Startprofil an, scrapt beim Start nur mit `scraping.run-on-startup=true`).
- `TelegramNotifier` + `TelegramConfig` (`@ConfigurationProperties`, Properties
  `telegram.token`, `telegram.chat-id`, kommen aus den Umgebungsvariablen
  `TELEGRAM_TOKEN` und `TELEGRAM_CHAT_ID`; Platzhalter mit leerem Standardwert).
- Entities: `JobOffer` (ID String, Feld `status` als `OfferStatus`: `NEU`, `INTERESSANT`,
  `BEWORBEN`, `ABGESAGT`, `@Enumerated(STRING)`; `boolean aktiv` mit
  `@ColumnDefault("true")`, `changeActive`), `SearchProfile` (Long-ID, zwei
  `@ElementCollection`-Listen). Repositories: `JobOfferRepository` (`findByStatus`),
  `SearchProfileRepository`.
- Paket `web`: `OfferController`, `ProfileController`, DTOs (`OfferResponse`,
  `ProfileRequest`, `ProfileResponse`, `StatusUpdateRequest`), `ApiExceptionHandler`
  (`@RestControllerAdvice`), `ErrorResponse` (`status`, `error`, `fieldErrors`),
  `NotFoundException`.
- Weboberfläche: `src/main/resources/static/` (`index.html`, `app.js`, `style.css`),
  nutzt die REST-API (Angebote mit Statusfilter und Statusänderung, Suchprofile anlegen,
  bearbeiten, löschen, Häkchen "Alle anzeigen"). Im Browser ausprobiert, funktioniert.

### REST-API

`GET /api/offers[?status=&all=]` (ohne `all=true` nur aktive Angebote und solche mit
Status ungleich `NEU`), `GET /api/offers/{id}`, `PATCH /api/offers/{id}` (Status),
`GET|POST /api/profiles`, `GET|PUT|DELETE /api/profiles/{id}`. Pfade ohne Schrägstrich am
Ende (Spring 6+: `/api/offers/` ist eine andere Adresse und liefert 404).

### Tests (36)

`JobFilterTest`, `ArbeitsagenturParserTest` (mit `src/test/resources/arbeitsagentur-response.json`),
`OfferControllerTest`, `ProfileControllerTest` (`@WebMvcTest`, `@MockitoBean`),
`JobOfferRepositoryTest` (`@DataJpaTest`), `JobTrackerApplicationTests`.
`src/test/resources/application.properties` **ersetzt** beim Testen die Hauptdatei
komplett (In-Memory-H2, Scraping aus, Telegram leer). Neue Einstellungen, auf die Tests
angewiesen sind, müssen dort ebenfalls stehen.

## Umgebungsvariablen setzen (Telegram)

Die Zugangsdaten stehen **nicht** im Repo. `application.properties` enthält nur
Platzhalter (`telegram.token=${TELEGRAM_TOKEN:}`, `telegram.chat-id=${TELEGRAM_CHAT_ID:}`).
Die Variablennamen müssen deshalb **exakt** so heißen (Großbuchstaben, Unterstriche).
Fehlt eine Variable, startet die Anwendung trotzdem, aber mit leerem Wert, und das Senden
scheitert später (siehe Stolpersteine). Die Werte kommen aus Telegram: Token von
**@BotFather** (`/newbot`, nur der Bot mit blauem Häkchen), Chat-ID aus
`https://api.telegram.org/bot<TOKEN>/getUpdates` nachdem man dem Bot geschrieben hat
(Feld `chat` -> `id`). Token und Chat-ID nie in Chats, Commits oder Logs ausgeben.

Welche Variablen es gibt:

| Variable | Pflicht | Bedeutung |
|---|---|---|
| `TELEGRAM_TOKEN` | für Nachrichten | Token des Bots |
| `TELEGRAM_CHAT_ID` | für Nachrichten | Chat-ID des Empfängers |
| `SCRAPING_INTERVAL` | nein | überschreibt `scraping.interval` (zum Beispiel `PT1M` nur für kurze Tests) |
| `SCRAPING_RUN_ON_STARTUP` | nein | überschreibt `scraping.run-on-startup` (`true`/`false`) |

Die zwei optionalen Variablen sind der saubere Weg für Tests, weil man so die Datei nicht
ändert und den Testwert nicht versehentlich committet. (Spring ordnet sie über seine
Umgebungs-Suche den Properties zu. Wirkt es nicht, den Start-Log prüfen.)

**Regeln für die Werte:** Ohne Anführungszeichen, ohne Leerzeichen um `=` und `;`, keine
Klammern. Der Doppelpunkt im Token gehört zum Token und ist in Ordnung. Beim Einfügen
auf unsichtbare Leerzeichen am Ende achten.

**1. In IntelliJ (Normalfall beim Entwickeln)**

1. Oben in der Leiste die Konfiguration `JobTrackerApplication` auswählen (nicht
   "Current File", die hat keine Variablen). Existiert sie nicht, einmal über das grüne
   Dreieck neben `class JobTrackerApplication`/`main` -> "Modify Run Configuration..."
   anlegen.
2. *Edit Configurations...* -> Konfiguration markieren -> **Modify options** -> **Environment
   variables** anhaken (Alt+E), dann erscheint das Feld.
3. Eintragen im Format `TELEGRAM_TOKEN=<token>;TELEGRAM_CHAT_ID=<chat-id>`. Mehrere
   Variablen mit Semikolon trennen. Alternativ rechts im Feld das Tabellen-Symbol nutzen,
   dort stehen Name und Wert in getrennten Zeilen.
4. Apply, OK und **immer über diese Konfiguration starten**. Die Werte stehen in `.idea/`
   (ignoriert), nicht im Repo. Die Konfiguration gilt nur für diesen Start, nicht für Tests
   (Tests brauchen keine Zugangsdaten und verschicken nie Nachrichten).

**2. In einem PowerShell-Fenster (für `mvn spring-boot:run` oder `java -jar`)**

```powershell
$env:TELEGRAM_TOKEN = "<token>"
$env:TELEGRAM_CHAT_ID = "<chat-id>"
mvn spring-boot:run
```

Hier sind die Anführungszeichen PowerShell-Syntax und gehören nicht zum Wert. Die
Variablen gelten nur für dieses Fenster und alles, was daraus gestartet wird.

**3. Dauerhaft für das Windows-Benutzerkonto**

Windows-Suche "Umgebungsvariablen für dieses Konto bearbeiten" -> Benutzervariablen ->
Neu... -> Name und Wert (ohne Anführungszeichen) -> OK. Alternativ
`setx TELEGRAM_TOKEN "<token>"` (gilt erst für danach gestartete Programme). Danach
IntelliJ und Terminals **neu starten**, sonst sehen sie die Variablen nicht. Das ist auch
der Weg für den Dauerbetrieb über die Windows-Aufgabenplanung (Aufgabe unter demselben
Benutzer laufen lassen). Nachteil: Die Werte liegen im Klartext in der Registrierung.

**Prüfen / Fehlerbilder**

- Telegram **404 "Not Found"**: Token leer oder falsch (Variable nicht angekommen, falsche
  Run-Konfiguration, Tippfehler im Namen).
- Telegram **401 "Unauthorized"**: Token vorhanden, aber ungültig (unvollständig kopiert).
- Telegram **400 "chat not found"**: Chat-ID falsch, oder dem Bot wurde noch nie geschrieben.
- Start mit `Could not resolve placeholder 'TELEGRAM_TOKEN'` kommt nur, wenn der Platzhalter
  keinen Standardwert (`:`) hätte.
- Ob die Werte ankommen, zeigt am besten eine Log-Zeile beim Start ("Telegram
  konfiguriert: ja/nein", siehe offene Punkte). Nie den Wert selbst loggen.

## Datenquellen: Entscheidung

- **Einzige Quelle: Bundesagentur für Arbeit** (inoffizielle, frei nutzbare REST-API,
  `angebotsart=4` für Ausbildung/duales Studium).
- **Nicht einbauen:**
  - ausbildungsmarkt.de: `robots.txt` sperrt Suche und Anzeigen.
  - Indeed, StepStone, LinkedIn, Xing: verbieten Scraping per AGB, blocken Bots.
  - ausbildung.de und azubiyo.de: Trefferlisten stehen nicht im statischen HTML (kein
    `JobPosting`-JSON-LD, kein Feed), die Nutzungsbedingungen von azubiyo sprechen gegen
    automatisches Sammeln.
- Mögliche weitere Quellen: Karriereseiten einzelner Betriebe mit öffentlichen Feeds
  (zum Beispiel Personio-XML), IHK-/HWK-Lehrstellenbörsen. Vorher immer `robots.txt` und
  AGB prüfen. Reihenfolge der Methoden: RSS/Atom -> JSON-LD `JobPosting` -> Jsoup auf
  statischem HTML -> Playwright nur im Notfall. Höflich bleiben (große Abstände,
  ehrlicher User-Agent). Die Arbeitsagentur-Schnittstelle nicht mit kurzen Intervallen
  belasten: Ein Intervall von einer Minute ist nur für kurze Tests gedacht.

## Offene Punkte

1. **`spring-boot` nach `master` zusammenführen** (Pull Request auf GitHub, selbst
   durchsehen, dann mergen). Erst danach zeigt die Startseite des Repos die neue README.
   Der Tag `v1.0` bleibt als Stand des Konsolenprogramms erhalten.
2. **README prüfen:** Startbefehle `mvn spring-boot:run`/`mvn package` und die
   `curl`-Beispiele wurden noch nicht ausgeführt.
3. **Sicherheit:** API und Oberfläche haben keine Anmeldung. `server.address=127.0.0.1`
   ist gesetzt und soll so bleiben.
4. **Logging verbessern:**
   - Pro Lauf und Profil eine `log.info`-Zusammenfassung (gefunden / nach Filter / neu).
   - Suche und Telegram-Versand getrennt abfangen, damit die Meldung die Ursache nennt
     (bisher steht bei beiden "Suche für Profil ... fehlgeschlagen").
   - Beim Start loggen, ob Telegram konfiguriert ist (ja/nein, nie das Token ausgeben).
5. **Paginierung:** Es wird nur Seite 1 mit `size=100` abgerufen. `page` und
   `maxErgebnisse` nutzen, mit Obergrenze gegen Endlosschleifen.
6. **Mehrere Suchbegriffe pro Profil** (zum Beispiel "Fachinformatiker für Anwendungsentwicklung"
   und ohne "für", "FIAE"): die API sucht wörtlich, die Begriffe liefern unterschiedliche
   Treffer. Einzeln abfragen und über die ID zusammenführen.
7. **Jackson:** `ArbeitsagenturParser` nutzt noch Jackson 2 (`com.fasterxml...`,
   Dependency `jackson-databind` 2.22.4 in der `pom.xml`). Spring Boot 4 bringt Jackson 3
   (`tools.jackson...`) mit. Später umstellen und die Dependency entfernen.
8. **Weitere Tests (optional):** `@DataJpaTest` für `SearchProfileRepository` (Wortlisten
   werden mitgespeichert), Unit-Test für `ScrapingService` mit Mockito, `JobOffer`-Gleichheit.
9. **Dauerbetrieb:** Die Anwendung muss laufen, damit der Zeitplan greift. Optionen: JAR
   bauen (`mvn package`) und über die Windows-Aufgabenplanung beim Anmelden starten
   (Umgebungsvariablen und Arbeitsverzeichnis beachten), oder auf einem dauerhaft
   laufenden Rechner betreiben.
10. **Schwachstellenwarnungen** der IDE (Mend) zu transitiven Abhängigkeiten
    (`jackson-databind` 3.1.7, `logback-classic`, `json-smart`, `asm`, `android-json`)
    waren ohne Beschreibung ("Insufficient Information") und in OSV nicht bestätigt.
    Nicht einzeln überschreiben, bei neuen Spring-Boot-Patchversionen den Parent anheben
    und neu prüfen.

## Gelernte Stolpersteine (für Fehlersuche)

- **Pfade in MockMvc-Tests:** Ein 404 ohne JSON-Body heißt fast immer falscher Pfad
  (fehlender `/`, `profile` statt `profiles`). Mit `.andDo(print())` sieht man
  `Handler: null`.
- **`@Bean`-Methoden in der Startklasse** werden in jedem `@WebMvcTest` mitgeladen. Der
  Runner liegt deshalb in der eigenen Klasse `StartupRunner`.
- **Hibernate-Listen nicht mit `List.copyOf` setzen** (unveränderlich, `clear()` im Merge
  wirft `UnsupportedOperationException`), sondern `new ArrayList<>(...)`.
- **Neues `boolean`-Feld in einer Entity** mit vorhandenen Zeilen: Das `alter table`
  (`NOT NULL`) scheitert ohne Datenbank-Standardwert, die Spalte fehlt dann. Lösung:
  `@ColumnDefault`.
- **`@Value`-Standardwert** (`${a.b:true}`) gilt nur, wenn die Property nirgends gesetzt ist.
- **`Collectors.toMap`** braucht bei möglichen doppelten Schlüsseln eine Merge-Funktion
  und verträgt keine `null`-Werte.
- **Telegram 404 "Not Found"** bedeutet fast immer: leeres oder falsches Token, meist weil
  die Anwendung ohne die Umgebungsvariablen der Run-Konfiguration `JobTrackerApplication`
  gestartet wurde.
- **Ungültige Eingaben:** `?status=QUATSCH` und unlesbare Bodys landen über eigene
  `@ExceptionHandler` im einheitlichen `ErrorResponse`-Format.
- **Arbeitsagentur nicht erreichbar:** Eine Zeit lang scheiterte schon der TCP-Verbindungs-
  aufbau aus dem Heimnetz (anderes Netz ging). Vermutlich Sperre wegen zu vieler Anfragen,
  weshalb Neustarts mit Abruf beim Start (`scraping.run-on-startup`) standardmäßig aus sind.
- **Testdaten in `JobFilterTest`/Co.:** Erwartungen nicht abtippen, sondern aus den Daten
  ableiten oder kopieren (Tippfehler wie fehlende Klammern kosten sonst Zeit).

## Weitere Projektideen (für später)

Passwortmanager (Kryptografie), Haushaltsbuch (JDBC, `BigDecimal`), Datei-Organizer
(`WatchService`), Chat-Server (Sockets, Nebenläufigkeit), JavaFX-App, Discord-/Telegram-Bot,
Interpreter für eine Mini-Sprache (*Crafting Interpreters*), Mini-Datenbank.
