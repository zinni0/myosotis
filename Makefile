IMAGE := localhost/myosotis-dev
GRADLE_VOLUME := myosotis-gradle
# Enthält den Debug-Schlüssel, damit Updates der APK installierbar bleiben.
ANDROID_VOLUME := myosotis-android
WORKDIR := /workspaces/myosotis
APK := app/build/outputs/apk/debug/app-debug.apk

.PHONY: check format shell image pair install require-pair-addr require-phone-addr

# Im Dev Container laufen die Befehle direkt, sonst in einem Podman-Container.
ifdef MYOSOTIS_DEVCONTAINER

RUN :=
RUN_TTY :=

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

image:
	$(PODMAN) build --tag $(IMAGE) $(CURDIR)/.devcontainer

shell: image
	$(PODMAN_RUN) --interactive --tty $(IMAGE) bash

endif

check: image
	$(RUN) ./gradlew --no-daemon build
	$(RUN) sh scripts/test-make.sh
	$(RUN) sh scripts/test-release.sh

format: image
	$(RUN) ./gradlew --no-daemon spotlessApply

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
