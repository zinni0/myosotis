# Myosotis

Eine Android-App, die an Aufgaben erinnert: mit Wiederholung, Priorität und
"bis spätestens". Pflegbar auch vom PC und mit KI, ohne eigenen Server und
ohne Kosten.

Myosotis ist das Vergissmeinnicht.

Stand: Das Projektgerüst steht (Build, Tests, CI). Die App und das
Kommandozeilenwerkzeug haben noch keine nutzbaren Funktionen. Was geplant ist,
steht in [docs/KONZEPT.md](docs/KONZEPT.md).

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
`MainActivity.kt` öffnen und auf "Split" oder "Design" umschalten (Compose
Preview).

Für VS Code mit der Erweiterung "Dev Containers" in den Benutzereinstellungen
Podman eintragen, dann "Reopen in Container" wählen:

```json
"dev.containers.dockerPath": "podman"
```

## Lizenz

[Apache 2.0](LICENSE), Copyright 2026 zinni0
