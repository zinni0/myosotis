IMAGE := localhost/myosotis-dev
GRADLE_VOLUME := myosotis-gradle
# Enthält den Debug-Schlüssel, damit Updates der APK installierbar bleiben.
ANDROID_VOLUME := myosotis-android
WORKDIR := /workspaces/myosotis
APK := app/build/outputs/apk/debug/app-debug.apk

.PHONY: check format icon emulator shell image pair install require-pair-addr require-phone-addr
.PHONY: release-apk keystore require-tag require-keystore require-new-keystore

# Im Dev Container laufen die Befehle direkt, sonst in einem Podman-Container.
ifdef MYOSOTIS_DEVCONTAINER

RUN :=
RUN_TTY :=
RUN_KEY_FILE :=
RUN_KEY_DIR :=
KEY_FILE = $(KEYSTORE)
NEW_KEY_FILE = $(KEYSTORE)

image:

shell:
	@echo "Du bist schon im Dev Container."

else

# In der Toolbx gibt es kein Podman, dort wird das des Hosts benutzt.
PODMAN := $(if $(shell command -v podman),podman,flatpak-spawn --host podman)
PODMAN_RUN := $(PODMAN) run --rm \
	--userns=keep-id:uid=1000,gid=1000 \
	--mount type=bind,source=$(CURDIR),target=$(WORKDIR),relabel=shared \
	--mount type=volume,source=$(GRADLE_VOLUME),target=/home/ubuntu/.gradle \
	--mount type=volume,source=$(ANDROID_VOLUME),target=/home/ubuntu/.android
RUN = $(PODMAN_RUN) $(IMAGE)
RUN_TTY = $(PODMAN_RUN) --interactive --tty $(IMAGE)
# Der Keystore wird nur für diesen Lauf eingehängt. Ohne SELinux-Label, damit
# sich an den Dateien auf dem Rechner nichts ändert. Ein Passwort kommt über die
# Standardeingabe, mit Terminal oder aus einer Pipe.
PODMAN_RUN_KEY = $(PODMAN_RUN) --security-opt label=disable --interactive $$(test -t 0 && echo --tty)
RUN_KEY_FILE = $(PODMAN_RUN_KEY) \
	--mount "type=bind,source=$(KEYSTORE),target=/run/myosotis/release.p12,readonly" $(IMAGE)
RUN_KEY_DIR = $(PODMAN_RUN_KEY) \
	--mount "type=bind,source=$$(dirname "$(KEYSTORE)"),target=/run/myosotis" $(IMAGE)
KEY_FILE = /run/myosotis/release.p12
NEW_KEY_FILE = /run/myosotis/$$(basename "$(KEYSTORE)")

image:
	$(PODMAN) build --tag $(IMAGE) $(CURDIR)/.devcontainer

shell: image
	$(PODMAN_RUN) --interactive --tty $(IMAGE) bash

endif

check: image
	$(RUN) ./gradlew --no-daemon build
	$(RUN) sh scripts/test-make.sh
	$(RUN) sh scripts/test-release.sh
	$(RUN) sh scripts/test-emulator.sh
	$(RUN) python3 scripts/test-icon.py

require-tag:
	@test -n "$(TAG)" || { echo "TAG fehlt. Aufruf: make release-apk TAG=vX.Y.Z KEYSTORE=/pfad" >&2; exit 1; }

require-keystore:
	@test -n "$(KEYSTORE)" || { echo "KEYSTORE fehlt. Absoluter Pfad außerhalb des Repos, etwa KEYSTORE=\$$HOME/schluessel/myosotis.p12" >&2; exit 1; }

require-new-keystore: require-keystore
	@sh scripts/release.sh keystore-path "$(KEYSTORE)"

release-apk: require-tag require-keystore image
	$(RUN_KEY_FILE) sh scripts/release.sh build "$(TAG)" "$(KEY_FILE)"

keystore: require-new-keystore image
	$(RUN_KEY_DIR) sh scripts/release.sh keystore "$(NEW_KEY_FILE)" "$(KEYSTORE)"

format: image
	$(RUN) ./gradlew --no-daemon spotlessApply

# Die Grafiken sind eingecheckt, nur nach Änderungen am Skript nötig.
icon: image
	$(RUN) python3 -B scripts/icon.py

# Bauen im Dev Container, Starten und Installieren mit dem Podman des Rechners.
emulator: image
	$(RUN) ./gradlew --no-daemon :app:assembleDebug
	PODMAN="$(PODMAN)" sh scripts/emulator.sh "$(APK)"

# Vor "image" aufgeführt, damit eine fehlende Adresse sofort auffällt.
require-pair-addr:
	@test -n "$(PAIR_ADDR)" || { echo "PAIR_ADDR fehlt. Aufruf: make pair PAIR_ADDR=IP:PORT" >&2; exit 1; }

require-phone-addr:
	@test -n "$(PHONE_ADDR)" || { echo "PHONE_ADDR fehlt. Aufruf: make install PHONE_ADDR=IP:PORT" >&2; exit 1; }

# adb fragt nach dem Kopplungscode, den das Handy anzeigt.
pair: require-pair-addr image
	$(RUN_TTY) adb pair "$(PAIR_ADDR)"

# Verbinden und installieren im selben Container, sonst geht die Verbindung verloren.
# "install -r" behält die App-Daten. Hier nie deinstallieren.
install: require-phone-addr image
	$(RUN) ./gradlew --no-daemon :app:assembleDebug
	$(RUN) sh -c 'adb connect "$$1" && adb -s "$$1" install -r "$$2"' sh "$(PHONE_ADDR)" "$(APK)"
