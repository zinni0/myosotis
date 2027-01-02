# Konzept

Offene Arbeit steht in den
[Issues](https://github.com/zinni0/myosotis/issues) und
[Milestones](https://github.com/zinni0/myosotis/milestones).

## Ziel
Eigene Android-App, die an Aufgaben erinnert (Wiederholung, Priorität,
"bis spätestens"). Pflege am Handy und am PC mit Claude Code.
Kein eigener Server, keine Kosten.

## Zielgeräte
Alle Android-Handys ab Android 8 (API 26), gebaut für Android 17 (API 37).
Testgerät ist aktuell ein Samsung Galaxy A55 (Android 17, One UI 9.0).

- Nur Android-Standardschnittstellen, nichts Herstellerspezifisches im Kern.
- Keine Abhängigkeit von Google Play Services.
- Berechtigungen je nach Android-Version abfragen.
- CI testet später auf der ältesten und der neuesten Version im Emulator.
- Handywechsel: App installieren und Token eingeben, die Aufgaben kommen
  durch den Abgleich zurück.

## Speicherort: privates GitHub-Repo
Der Code liegt öffentlich in `myosotis`, die Aufgaben in einem **privaten**
Repo `myosotis-daten` als `tasks.json`.

| Möglichkeit | Bewertung |
|---|---|
| **Privates GitHub-Repo** | Gewählt: PC braucht nur git, Verlauf inklusive, kein Dienst einzurichten |
| Google Tasks | Keine Priorität, Fälligkeit nur als Datum |
| Google Drive | OAuth-Einrichtung in der Google Cloud nötig |
| Firebase | Echte Live-Synchronisation, aber mehr Einrichtung und eigenes PC-Werkzeug |
| Syncthing | Handy und PC müssen gleichzeitig erreichbar sein |

Die App nutzt die GitHub-API mit einem Fine-grained Token, das nur
`myosotis-daten` lesen und schreiben darf. Es wird auf dem Handy verschlüsselt
gespeichert und kommt nie in ein Repo.

Die `tasks.json` liegt nur Ende-zu-Ende verschlüsselt im Daten-Repo (AES-256-GCM,
Schlüssel aus einem Passwort).

- Ist das Passwort verloren und gibt es keine lokale Kopie, sind die Daten
  verloren.
- Was ein KI-Werkzeug am PC entschlüsselt liest, geht an dessen Anbieter.
- Beim Handywechsel braucht es Token und Passwort.

Ablauf: Datei holen, entschlüsseln, gegen den letzten gemeinsamen Stand auf dem
Gerät zusammenführen (siehe [Datenmodell](#datenmodell-entwurf)), verschlüsselt
hochladen, Ergebnis lokal übernehmen. Wurde die Datei inzwischen geändert (`sha`),
beginnt es von vorn, höchstens fünfmal. Was sich währenddessen lokal ändert,
bleibt. Vor dem Übernehmen wird vorgemerkt, was neu und auf beiden Seiten gleich
ist, damit nach einem Abbruch nichts verloren geht.

- Zeitpunkte: beim Öffnen, kurz nach Änderungen, stündlich (WorkManager, nur mit
  Netz) und auf Knopfdruck.
- Nur HTTPS an `api.github.com`, ohne Weiterleitungen, Datei höchstens 10 MB. Der
  Besitzer des Repos ergibt sich aus dem Token.
- Ist das Daten-Repo nicht privat, wird weder gelesen noch hochgeladen.
- Eine Datei, die sich nicht lesen lässt (falsches Passwort, neueres Format,
  beschädigt), wird nie überschrieben, lokal wie im Daten-Repo.
- Der gemeinsame Stand gehört zum Daten-Repo (dessen id), nicht zum Token. Bei
  einem anderen Repo, einer fehlenden oder neu angelegten `tasks.json` (erkennbar
  an der zufälligen Kennung `fileId` im verschlüsselten Inhalt) beginnt er leer und führt zu keinen Löschungen. Stände anderer
  Repos werden erst nach einem gelungenen Abgleich entfernt.

Vorgaben für den Abgleich:

- Bei unbekanntem Format gibt es keinen Rückfall auf Klartext.
- Eine alte, echte Version der Datei erkennt die Verschlüsselung (GCM) nicht
  als veraltet (Rollback).
- Die Einrichtung verlangt ein Passwort mit mindestens 16 Zeichen, gezählt nach
  der Unicode-Normalisierung (NFC).
- Nach einem Passwortwechsel bleiben alte Stände im Git-Verlauf mit dem alten
  Passwort lesbar.

Grenze: Änderungen vom PC kommen nicht sofort an, sondern beim nächsten
Abgleich (App-Start und regelmäßig im Hintergrund).

## Aufbau
Kotlin, ein Gradle-Projekt mit drei Modulen:

- `core`: Aufgabenmodell, Wiederholung, Erinnerungszeiten, JSON, Zusammenführen.
  Ohne Android, vollständig mit JUnit testbar.
- `cli`: `myosotis add | list | done | edit` auf einem Klon von
  `myosotis-daten`. Claude Code benutzt diese Befehle.
- `app`: Jetpack Compose, lokale Kopie der Daten, AlarmManager für
  Erinnerungen, WorkManager für den Abgleich.

So gibt es die Logik nur einmal, für Handy und PC.

## Datenmodell (Entwurf)
| Feld | Bedeutung |
|---|---|
| `id` | UUID |
| `title`, `notes` | Text |
| `priority` | fünf Stufen, 5 ist die höchste, 3 der Standard |
| `remindFrom` | ab wann erinnert wird |
| `deadline` | "bis spätestens" |
| `repeat` | Intervall und Einheit, gerechnet ab Termin oder ab Erledigung |
| `days` | Wochentage, an denen die Aufgabe möglich ist, ohne Angabe alle |
| `notBefore` | "Heute nicht": die laufende Runde ruht bis zu diesem Tag |
| `subtasks` | Unterpunkte: Text, Haken, eigener Rhythmus, einmalig, vorziehbar |
| `repeat.monthDay` | gewünschter Tag im Monat, falls ein kürzerer Monat ihn gekürzt hat |
| `postponements` | Verlauf der Aufschübe: Zeitpunkt, altes und neues Datum |
| `postponements.field` | verlegtes Datum: `remindFrom` oder `deadline` |
| `missed` | Verlauf der ausgefallenen Runden je Aufgabe und Unterpunkt |
| `doneAt`, `deletedAt`, `updatedAt` | Status und Zusammenführen |
| `undo` | Stand vor den letzten Aktionen, für "Rückgängig" |

Zusammengeführt wird mit drei Ständen (gemeinsamer Vorfahre, lokal, entfernt),
zugeordnet über die id, doppelte ids sind ein Fehler. Was nur eine Seite geändert
hat, gilt; haben beide dasselbe Feld geändert, gewinnt der neuere `updatedAt`.
Terminstand, Rhythmus samt `once` und Haken eines Unterpunkts zählen je als ein
Feld, nach einem Wechsel der Art gilt der alte Haken nicht mehr. Die Verläufe
werden vereinigt, ohne Entferntes zurückzuholen.

Eine Erledigung gewinnt auch gegen neuere Änderungen am Terminstand. Ihre Seite
bestimmt Termin, Haken der Unterpunkte ohne eigenen Rhythmus und ausgefallene
Runden. Haben beide erledigt, zählt die weiter fortgeschrittene Runde; bei
derselben Runde bleibt auch, was danach für die neue abgehakt wurde. Bringen beide
Seiten eigene Haken mit und ist danach nichts mehr dran, ist die Runde erledigt.
Eine Grenze: Bei Wiederholung ab Erledigung führen Erledigungen an verschiedenen
Tagen zu verschiedenen Runden. Ein späterer Haken der früheren Seite geht dann an
Unterpunkten ohne eigenen Rhythmus verloren, mit eigenem Rhythmus bleibt er in der
Regel erhalten.

Bearbeiten, auch das Zurücknehmen eines Hakens, gewinnt gegen das Entfernen
eines Unterpunkts und gegen das Löschen. Gelöschte Aufgaben bleiben als
Markierung erhalten; eine Aufgabe, die in einem Stand fehlt, bleibt. "Rückgängig"
bleibt nur, wenn allein eine Seite die Aufgabe geändert hat.

## Erinnerungen
Statt vieler einzelner Meldungen gibt es einen Tagesplan.

- **Morgens** (Standard 7 Uhr): was heute zu tun ist. Hervorgehoben sind
  höchstens fünf Aufgaben, der Rest folgt "wenn noch Luft ist".
- **Abends** (Standard 18 Uhr): was noch offen ist. Ist nichts offen, kommt
  nichts.
- Beide Uhrzeiten sind einstellbar.
- **Einzeln** erinnern nur Aufgaben der Stufe 5 und Aufgaben mit fester
  Uhrzeit.
- Ruhezeit von 22 bis 7 Uhr.
- `deadline` hat immer ein Datum, die Uhrzeit ist freiwillig.

## Priorität
Die Stufe sagt, wie hartnäckig erinnert werden soll. Wie dringend etwas ist,
ergibt sich aus `deadline`.

| Stufe | Name |
|---|---|
| 5 | Muss sein |
| 4 | Wichtig |
| 3 | Normal |
| 2 | Kann warten |
| 1 | Irgendwann |

## Mögliche Tage
Je Aufgabe lassen sich Wochentage abwählen, etwa weil Geschäfte oder Praxen
geschlossen sind. An diesen Tagen erscheint die Aufgabe nicht im Tagesplan.
Ein Ziel wie "bis Freitag 16 Uhr, notfalls Samstag" ergibt sich aus
`deadline` und den möglichen Tagen.

## Verpasstes
- Bleibt offen und steht am nächsten möglichen Tag wieder im Plan, immer nur
  einmal je Aufgabe.
- Zeigt, seit wie vielen Tagen es offen ist, und rückt in der Liste nach oben.
  Die gespeicherte Stufe ändert sich nicht.
- Zählt nicht als Aufschub.

## Unterpunkte
- Eine Aufgabe kann Unterpunkte haben, mit Text und Haken.
- Jeder Unterpunkt kann einen eigenen Rhythmus haben, ohne Angabe gilt der
  der Aufgabe. Gerechnet wird ab dem letzten Abhaken.
- Die Aufgabe zeigt die fälligen Unterpunkte und gilt als erledigt, wenn
  diese abgehakt sind. Die übrigen erscheinen erst beim Aufklappen.
- Je Unterpunkt ist wählbar, ob er sich vorziehen lässt. Vorzeitiges Abhaken
  startet seinen Rhythmus neu.
- Unterpunkte haben keine eigenen Erinnerungen.
- Einmalige Unterpunkte verschwinden nach dem Abhaken. Nicht abgehakte bleiben
  für die nächste Runde und sind als offen aus der letzten erkennbar.
- Eine Runde lässt sich abschließen, auch wenn noch Unterpunkte offen sind.
- Unterpunkte lassen sich direkt an der Aufgabe schnell hinzufügen.

## Ausgefallene Runden
- Beginnt die nächste Runde, während eine wiederkehrende Aufgabe oder ein
  Unterpunkt noch offen ist, zählt "ausgefallen" um eins hoch. Die Aufgabe
  steht weiterhin nur einmal da.
- Abhaken setzt den angezeigten Zähler auf null, der Verlauf bleibt erhalten.

## Pause
Eine Pause (Urlaub, Krankheit) hält Erinnerungen an, ohne dass sich danach
Überfälliges oder Ausgefallenes stapelt.

## Feiertage
Das Bundesland ist wählbar, die Feiertage berechnet die App selbst. Je Aufgabe
gilt, ob sie an Feiertagen möglich ist. Wenn nicht und ihr Ziel fällt auf
einen Feiertag, wird sie vorgezogen und vorher darauf hingewiesen.

## Wochentypen
- Mehrere Wochentypen wechseln sich reihum ab, jeder mit Gerichten und
  Einkaufsartikeln. Dazu gibt es Artikel, die immer dazugehören.
- Nach dem Abschließen rückt die Reihe weiter. Beim Aussetzen bleibt sie
  stehen, der Typ lässt sich jederzeit von Hand wählen.
- Aussetzen zählt weder als Aufschub noch als ausgefallen.

## Wäsche
- Nach Bedarf statt nach Termin: "wird knapp" oder "brauche ich bis".
- Schritte mit Wartezeit: waschen, aufhängen, abhängen und wegräumen.
  Abhängen und Wegräumen sind ein Schritt.
- Die Zahl der Wäscheständer ist einstellbar. Sind alle belegt, erinnert die
  App zuerst ans Abräumen und zeigt, seit wann etwas hängt.

## Wetter (nice to have, ganz zum Schluss)
Regenwarnung, solange draußen Wäsche hängt, und Hinweis auf gute Waschtage.

## Oberfläche
- Farben nach dem Vergissmeinnicht: helles Blau, Gelb als kleiner Akzent,
  hell und dunkel nach Systemeinstellung.
- Die Startseite ist eine Heute-Liste: Überfällig, Heute (höchstens fünf),
  "Wenn noch Luft ist" eingeklappt, Erledigt. Kompakte Zeilen mit eckigem
  Haken, die Stufe als fünf aufsteigende Balken, Unterpunkte in abgesetzter
  Fläche, Einstellungen hinter einem Symbol.
- Schrift ist Manrope. Kacheln haben 16 dp Ecken und heben sich hell mit einem
  weichen, bläulichen Schatten ab, dunkel durch die hellere Fläche.
- Oben eine Kachel mit Fortschrittsring: "x von y erledigt", darunter, was noch
  offen und was davon überfällig ist.
- Überfälliges steht in seinem Abschnitt in eigener Farbe und fett, ohne das
  Wort in jeder Zeile. Vorgelesen wird es trotzdem.
- Neue Aufgaben über einen Plus-Knopf unten rechts.
- Ein Tipp auf eine Aufgaben- oder Unterpunktzeile hakt ab oder nimmt den Haken
  zurück. Bearbeitet wird über das Menü der Aufgabe, Unterpunkte mit ihr.
- Auf- und Zuklappen ist kurz animiert, ohne Systemanimationen ohne Bewegung.
- Ein gezeichneter Zweig Vergissmeinnicht steht oben neben den Einstellungen und
  auf dunklem Grund als App-Icon (`scripts/icon.py`).
- "Heute nicht" verschiebt nur die laufende Runde und zählt als Aufschub.
- Erledigen, Abhaken und "Heute nicht" lassen sich rückgängig machen: direkt
  über die Meldung, später über die Zeile unter "Erledigt".

## Aufschieben
Je Aufgabe ist sichtbar, wie oft sie in den letzten x Wochen aufgeschoben
wurde, x ist wählbar. Als Aufschub zählt, wenn `remindFrom` oder `deadline`
nach hinten verlegt wird, nicht das kurze Schlummern einer Benachrichtigung.
Der Verlauf bleibt bei wiederkehrenden Aufgaben über die Wiederholungen
erhalten.

## Verteilung
Über GitHub Releases, installiert und aktualisiert mit Obtainium, kein Play
Store. Es gibt eine App: Betas (`vX.Y.Z-beta.N` aus `develop`) erscheinen als
Pre-release, finale Versionen (`vX.Y.Z` aus `main`) als Release.

- Der Signaturschlüssel liegt außerhalb des Repos, für CI in GitHub-Secrets.
  Geht er verloren, geht ein Update nur über Deinstallieren.
- Unsignierte oder mit dem Debug-Schlüssel signierte APKs werden nie
  veröffentlicht.
- Die Versionsnummer folgt aus dem Tag und steigt immer.

## Entwicklungsumgebung
Alle Werkzeuge (JDK, Android-SDK, Gradle) stecken in einem Dev Container, der
mit Podman läuft. Auf dem Rechner selbst wird nichts installiert. CI nutzt
denselben Container.

## Risiken
- **Akkusparen** mancher Hersteller verzögert Erinnerungen, bei Samsung etwa
  über "Schlafende Apps". Die App weist beim Einrichten auf die Ausnahme hin.
- **Exakte Alarme** brauchen eine Berechtigung (`SCHEDULE_EXACT_ALARM` oder
  `USE_EXACT_ALARM`).
  [Doku](https://developer.android.com/training/scheduling/alarms)
- **Entwickler-Verifizierung:** Google schränkt das Installieren unverifizierter
  Apps schrittweise ein, weltweit ab 2027 angekündigt. Installation per ADB
  bleibt laut Google möglich.
  [Stand prüfen](https://developer.android.com/developer-verification)
