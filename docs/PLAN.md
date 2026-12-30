# Plan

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
| **Privates GitHub-Repo** | Empfohlen: PC braucht nur git, Verlauf inklusive, kein Dienst einzurichten |
| Google Tasks | Keine Priorität, Fälligkeit nur als Datum |
| Google Drive | OAuth-Einrichtung in der Google Cloud nötig |
| Firebase | Echte Live-Synchronisation, aber mehr Einrichtung und eigenes PC-Werkzeug |
| Syncthing | Handy und PC müssen gleichzeitig erreichbar sein |

Die App nutzt die GitHub-API mit einem Fine-grained Token, das nur
`myosotis-daten` lesen und schreiben darf. Es wird auf dem Handy verschlüsselt
gespeichert und kommt nie in ein Repo.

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
| `priority` | hoch, mittel, niedrig |
| `remindFrom` | ab wann erinnert wird |
| `deadline` | "bis spätestens" |
| `repeat` | Intervall und Einheit, gerechnet ab Termin oder ab Erledigung |
| `postponements` | Verlauf der Aufschübe: Zeitpunkt, altes und neues Datum |
| `doneAt`, `deletedAt`, `updatedAt` | Status und Zusammenführen |

Beim Zusammenführen gewinnt je Aufgabe der neuere `updatedAt`. Gelöschtes
bleibt als Markierung erhalten, damit es nicht wieder auftaucht.

## Erinnerungen
- Ab `remindFrom`: niedrige Priorität alle paar Tage, mittlere täglich, hohe
  mehrmals täglich, dichter kurz vor `deadline`.
- Ruhezeit von 22 bis 8 Uhr.
- `deadline` hat immer ein Datum, die Uhrzeit ist freiwillig.

## Aufschieben
Je Aufgabe ist sichtbar, wie oft sie in den letzten x Wochen aufgeschoben
wurde, x ist wählbar. Als Aufschub zählt, wenn `remindFrom` oder `deadline`
nach hinten verlegt wird, nicht das kurze Schlummern einer Benachrichtigung.
Der Verlauf bleibt bei wiederkehrenden Aufgaben über die Wiederholungen
erhalten.

## Entwicklungsumgebung
Alle Werkzeuge (JDK, Android-SDK, Gradle) stecken in einem Dev Container, der
mit Podman läuft. Auf dem Rechner selbst wird nichts installiert. CI nutzt
denselben Container.

## Meilensteine
Jeder endet mit grünen Tests.

| Nr. | Inhalt | Fertig, wenn |
|---|---|---|
| M0 | Dev Container, Gradle-Gerüst, Linting, CI | ein Befehl baut und testet alles, auch in GitHub Actions |
| M1 | `core` | Wiederholung, Erinnerungszeiten und Zusammenführen getestet |
| M2 | `cli` und `myosotis-daten` | Aufgaben lassen sich mit Claude Code pflegen |
| M3 | App ohne Abgleich | Anlegen, Erledigen und Erinnern, auch nach Neustart |
| M4 | Abgleich | Änderungen vom PC erscheinen am Handy und umgekehrt |
| M5 | Feinschliff | Schlummern, Aktionen in der Benachrichtigung, Widget nach Bedarf |

## Risiken
- **Akkusparen** mancher Hersteller verzögert Erinnerungen, bei Samsung etwa
  über "Schlafende Apps". Die App weist beim Einrichten auf die Ausnahme hin.
  Früh auf dem echten Handy testen (M3).
- **Exakte Alarme** brauchen eine Berechtigung (`SCHEDULE_EXACT_ALARM` oder
  `USE_EXACT_ALARM`).
  [Doku](https://developer.android.com/training/scheduling/alarms)
- **Entwickler-Verifizierung:** Google schränkt das Installieren unverifizierter
  Apps schrittweise ein, weltweit ab 2027 angekündigt. Installation per ADB
  bleibt laut Google möglich.
  [Stand prüfen](https://developer.android.com/developer-verification)
