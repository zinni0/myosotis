# Myosotis

Eine Android-App, die an Aufgaben erinnert: mit Wiederholung, Priorität und
"bis spätestens". Pflegbar auch vom PC und mit KI, ohne eigenen Server und
ohne Kosten.

Myosotis ist das Vergissmeinnicht.

Stand: Erste Version der App. Ohne eingerichteten [Abgleich](#abgleich) liegen
die Aufgaben nur auf dem Handy und gehen beim Deinstallieren verloren. Das
Kommandozeilenwerkzeug hat noch keine Befehle. Was geplant ist, steht in [docs/KONZEPT.md](docs/KONZEPT.md)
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
- Ein Tipp auf die Zeile hakt ab, bearbeitet wird über das Menü der Aufgabe.
- Erledigen, Abhaken und "Heute nicht" lassen sich rückgängig machen, auch
  nach einem Neustart.
- Startseite "Heute" mit Fortschritt: Überfällig, Heute (höchstens fünf),
  eingeklappt "Wenn noch Luft ist", "Später" und "Erledigt".
- "Heute nicht" verschiebt nur die laufende Runde auf den nächsten möglichen
  Tag und zählt als Aufschub, die Wiederholung behält ihren Rhythmus.
- Farben nach dem Vergissmeinnicht, hell oder dunkel wie das System, dazu ein
  Zweig als Grafik und App-Icon.
- Je Aufgabe sichtbar, wie oft sie in den letzten 1 bis 12 Wochen aufgeschoben
  wurde. Zeitraum und Planzeiten stehen in den Einstellungen.

## Abgleich

Die Aufgaben werden Ende-zu-Ende verschlüsselt als `tasks.json` in ein eigenes
privates GitHub-Repo gelegt und von dort mit dem Gerät zusammengeführt.

1. Auf GitHub ein **privates** Repo `myosotis-daten` anlegen, leer genügt.
2. Ein [Fine-grained Token](https://github.com/settings/personal-access-tokens/new)
   erzeugen, nur für dieses Repo, mit "Contents: Read and write". Es läuft ab und
   muss dann neu eingegeben werden.
3. In der App unter Einstellungen, "Abgleich", Token und ein Passwort mit
   mindestens 16 Zeichen eingeben. Beides im Passwortmanager sichern.

Abgeglichen wird beim Öffnen der App, kurz nach Änderungen und stündlich, sobald
Netz da ist, oder mit "Jetzt abgleichen". Dort steht auch, wann es zuletzt
gelungen ist und woran es sonst liegt. Ist das Repo nicht privat, wird nichts
hochgeladen. Eine Datei, die sich nicht lesen lässt (anderes Passwort, neueres
Format, beschädigt), wird nie überschrieben.

- Neues Handy: App installieren, Token und dasselbe Passwort eingeben, die
  Aufgaben kommen zurück.
- Ein neues Token für dasselbe Repo ändert am Abgleich nichts. Bei einem anderen
  Repo wird nichts gelöscht, dafür kann bereits Gelöschtes wieder auftauchen, und
  wurde eine Aufgabe auf beiden Seiten geändert, entfällt die ältere Änderung.
- Ist der gemerkte Stand auf dem Gerät beschädigt, sagt die App das und bietet
  nach einer Rückfrage "Stand zurücksetzen" an. Aufgaben bleiben erhalten, aber
  Gelöschtes kann wiederkommen, und wurde eine Aufgabe auf beiden Seiten
  geändert, gilt die neuere Änderung, die ältere entfällt.
- Neues Passwort:
  1. Auf allen Geräten einmal abgleichen, dann den Abgleich dort mit "Entfernen"
     ausschalten. Ein Gerät mit dem alten Passwort legt die Datei sonst wieder an.
  2. `tasks.json` im Daten-Repo löschen.
  3. Auf dem Gerät mit den aktuellsten Aufgaben Token und neues Passwort
     eingeben, danach auf den übrigen.

  Auch dabei wird nichts gelöscht, Gelöschtes kann wieder auftauchen, und wurde
  eine Aufgabe auf beiden Seiten geändert, entfällt die ältere Änderung.

## Entwicklung

Alle Werkzeuge (JDK, Android-SDK, Gradle) stecken in einem Dev Container. Auf
dem Rechner werden nur Podman und `make` gebraucht.

| Befehl | Wirkung |
|---|---|
| `make check` | Lint, Tests und Build |
| `make format` | Kotlin-Code formatieren |
| `make icon` | Zweig und App-Icon aus `scripts/icon.py` neu erzeugen |
| `make shell` | Shell im Container öffnen |
| `make emulator` | Debug-APK bauen und im [Emulator](#emulator) installieren |
| `make pair PAIR_ADDR=IP:PORT` | Handy einmalig per WLAN koppeln |
| `make install PHONE_ADDR=IP:PORT` | Debug-APK bauen und aufs Handy installieren |
| `make keystore KEYSTORE=/pfad` | Release-Schlüssel erzeugen, siehe [Releases](#releases) |
| `make release-apk TAG=vX.Y.Z KEYSTORE=/pfad` | Signierte APK nach `build/release/` bauen |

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

### Emulator

`make emulator` startet den Podman-Container `myosotis-emulator` und installiert
die Debug-APK darin, vorhandene App-Daten bleiben. Vorausgesetzt werden:

- das lokale Image `localhost/myosotis-emulator` mit Android-Emulator, dem
  System-Image `system-images;android-36;google_apis;x86_64` und den dafür
  nötigen Bibliotheken. Ein Containerfile dafür liegt noch nicht im Repo.
- KVM (`/dev/kvm`), eine Grafikkarte (`/dev/dri`) und eine grafische Sitzung mit
  X11 oder XWayland (`DISPLAY`, `XAUTHORITY`).

Das virtuelle Gerät liegt im Volume `myosotis-emulator-avd`. Nach einem Neustart
des Rechners legt der Befehl den Container neu an, das Volume bleibt.

Für VS Code mit der Erweiterung "Dev Containers" in den Benutzereinstellungen
Podman eintragen, dann "Reopen in Container" wählen:

```json
"dev.containers.dockerPath": "podman"
```

## Releases

Signierte APKs erscheinen unter
[Releases](https://github.com/zinni0/myosotis/releases). Es ist eine App, der
Tag bestimmt die Art:

| Tag | Branch | Ergebnis |
|---|---|---|
| `vX.Y.Z-beta.N` | `develop` | Pre-release |
| `vX.Y.Z` | `main` | Release |

`versionName` ist der Tag ohne `v`, `versionCode` ist
`MAJOR*1000000 + MINOR*10000 + PATCH*100 + N`, bei finalen Versionen mit
N = 99. MINOR und PATCH reichen bis 99, N von 1 bis 98.

### Schlüssel einrichten (einmalig)

1. Schlüssel außerhalb des Repos erzeugen, auf dem Rechner selbst und nicht im
   Dev Container: Dort geht die Datei beim Neubau des Containers verloren. Das
   Passwort wird abgefragt, eine vorhandene Datei wird nie überschrieben.

   ```sh
   mkdir -p -m 700 "$HOME/myosotis-schluessel"
   make keystore KEYSTORE="$HOME/myosotis-schluessel/release.p12"
   ```

2. Die beiden angezeigten `gh secret set`-Befehle im Repo ausführen. Die
   Secrets heißen `RELEASE_KEYSTORE_BASE64` und `RELEASE_KEYSTORE_PASSWORD`.
3. Datei und Passwort sichern, etwa im Passwortmanager und auf einem zweiten
   Datenträger. Aus den GitHub-Secrets lässt sich beides nicht zurückholen.
   Ohne sie gibt es keine Updates mehr, nur eine Neuinstallation.

### Release erstellen

Der Tag muss auf einem Stand des Branches selbst liegen (etwa dem Merge eines
Pull Requests). Ein neuer Tag muss neuer sein als alle vorhandenen `v*`-Tags.
Ein versehentlich zu hoher Tag blockiert deshalb alle folgenden, bis er lokal
und auf GitHub gelöscht ist.

```sh
git switch develop && git pull
git tag v0.1.0-beta.1
git push origin v0.1.0-beta.1
```

Ein finales Release `vX.Y.Z` erst taggen, nachdem `develop` nach `main` gemergt
ist, dann genauso auf `main`. Auf einem Stand ohne den Workflow passiert nichts,
auch ohne Meldung. Der Workflow
`release` prüft Tag und Branch, führt `make check` aus, baut und signiert die
APK, prüft die Signatur und veröffentlicht sie.

### Auf dem Handy mit Obtainium

In [Obtainium](https://github.com/ImranR98/Obtainium) die App mit der Adresse
`https://github.com/zinni0/myosotis` hinzufügen. Wer auch Betas will, schaltet
"Include prereleases" ein.

**Umstieg von der Debug-App** (`make install`): Das Release ist anders
signiert. Die Debug-App muss vorher deinstalliert werden, **dabei gehen alle
lokalen Daten verloren**. Auch der Rückweg verlangt das Deinstallieren.

## Lizenz

[Apache 2.0](LICENSE), Copyright 2026 zinni0

Die Schrift [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope)
steht unter der [SIL Open Font License 1.1](app/src/main/assets/licenses/Manrope-OFL.txt).
