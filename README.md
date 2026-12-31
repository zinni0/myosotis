# Myosotis

Eine Android-App, die an Aufgaben erinnert: mit Wiederholung, Priorität und
"bis spätestens". Pflegbar auch vom PC und mit KI, ohne eigenen Server und
ohne Kosten.

Myosotis ist das Vergissmeinnicht.

Stand: Erste Version der App, noch ohne Abgleich. Die Aufgaben liegen nur auf
dem Handy und gehen beim Deinstallieren verloren. Das Kommandozeilenwerkzeug hat
noch keine Befehle. Was geplant ist, steht in [docs/KONZEPT.md](docs/KONZEPT.md)
und in den [Issues](https://github.com/zinni0/myosotis/issues).

## Die App

- Aufgaben anlegen, bearbeiten, erledigen und löschen, mit fünf Stufen ("Muss
  sein" bis "Irgendwann"), "Erinnern ab", "Bis spätestens", Wiederholung und
  möglichen Wochentagen.
- Tagesplan als Benachrichtigung, morgens (7 Uhr) was zu tun ist, abends
  (18 Uhr) was noch offen ist, beide Zeiten einstellbar. Höchstens fünf Aufgaben
  stehen oben, der Rest folgt unter "Wenn noch Luft ist".
- Einzeln erinnern nur Aufgaben der Stufe 5 (mehrmals täglich) und Aufgaben mit
  fester "Erinnern ab"-Uhrzeit (einmal), Ruhezeit von 22 bis 7 Uhr.
- Erinnerungen kommen auch nach einem Neustart. Dafür Benachrichtigungen
  erlauben. Manche Hersteller verzögern sie durch Akkusparen (bei Samsung
  "Schlafende Apps").
- Verpasstes bleibt offen, zeigt seit wie vielen Tagen und rückt nach oben.
- Unterpunkte je Aufgabe: mit der Aufgabe, mit eigenem Rhythmus oder einmalig,
  wahlweise vorziehbar. Zugeklappt stehen die fälligen da, neue lassen sich
  direkt an der Aufgabe hinzufügen. Der letzte fällige Haken erledigt die Runde.
- Ausgefallene Runden werden je Aufgabe und Unterpunkt gezählt, die Aufgabe
  steht trotzdem nur einmal da.
- Erledigen, Abhaken und "Heute nicht" lassen sich rückgängig machen, auch
  nach einem Neustart.
- Startseite "Heute" mit Fortschritt: Überfällig, Heute (höchstens fünf),
  eingeklappt "Wenn noch Luft ist", "Später" und "Erledigt".
- "Heute nicht" verschiebt nur die laufende Runde auf den nächsten möglichen
  Tag und zählt als Aufschub, die Wiederholung behält ihren Rhythmus.
- Farben nach dem Vergissmeinnicht, hell oder dunkel wie das System.
- Je Aufgabe sichtbar, wie oft sie in den letzten 1 bis 12 Wochen aufgeschoben
  wurde. Zeitraum und Planzeiten stehen in den Einstellungen.

## Entwicklung

Alle Werkzeuge (JDK, Android-SDK, Gradle) stecken in einem Dev Container. Auf
dem Rechner werden nur Podman und `make` gebraucht.

| Befehl | Wirkung |
|---|---|
| `make check` | Lint, Tests und Build |
| `make format` | Kotlin-Code formatieren |
| `make shell` | Shell im Container öffnen |
| `make pair PAIR_ADDR=IP:PORT` | Handy einmalig per WLAN koppeln |
| `make install PHONE_ADDR=IP:PORT` | Debug-APK bauen und aufs Handy installieren |

Die Befehle funktionieren auf dem Host, in einer Toolbx und im Dev Container.
Beim ersten Bauen des Images werden die
[Android-SDK-Lizenzbedingungen](https://developer.android.com/studio/terms)
automatisch bestätigt.

Die APK liegt danach unter `app/build/outputs/apk/debug/`.

Zum Installieren müssen Handy und Rechner im selben WLAN sein. Auf dem Handy in
den Entwickleroptionen "Debugging über WLAN" einschalten:

1. Dort "Gerät mit Kopplungscode koppeln" wählen, `make pair` mit der
   angezeigten Adresse aufrufen und den Code eingeben.
2. `make install` mit der Adresse aufrufen, die unter "Debugging über WLAN"
   selbst steht. Ihr Port ist ein anderer als beim Koppeln und kann sich ändern.

Die Kopplung und der Debug-Schlüssel liegen im Volume `myosotis-android`.
Android Studio signiert mit einem anderen Schlüssel: Seine APK lässt sich nicht
über die mit `make` installierte installieren, und umgekehrt. Nicht
deinstallieren, um das zu umgehen, dabei gehen die App-Daten verloren.

Die Oberfläche lässt sich ohne Handy ansehen: in Android Studio
eine Datei unter `app/src/main/kotlin/io/github/zinni0/myosotis/app/ui/` öffnen
(etwa `TaskListScreen.kt`) und auf "Split" oder "Design" umschalten (Compose
Preview).

Für VS Code mit der Erweiterung "Dev Containers" in den Benutzereinstellungen
Podman eintragen, dann "Reopen in Container" wählen:

```json
"dev.containers.dockerPath": "podman"
```

## Lizenz

[Apache 2.0](LICENSE), Copyright 2026 zinni0
