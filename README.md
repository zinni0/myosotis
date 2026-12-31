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

Die Befehle funktionieren auf dem Host, in einer Toolbx und im Dev Container.
Beim ersten Bauen des Images werden die
[Android-SDK-Lizenzbedingungen](https://developer.android.com/studio/terms)
automatisch bestätigt.

Die APK liegt danach unter `app/build/outputs/apk/debug/`.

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
