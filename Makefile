IMAGE := localhost/myosotis-dev
GRADLE_VOLUME := myosotis-gradle
# Enthält den Debug-Schlüssel, damit Updates der APK installierbar bleiben.
ANDROID_VOLUME := myosotis-android
WORKDIR := /workspaces/myosotis

.PHONY: check format shell image

# Im Dev Container laufen die Befehle direkt, sonst in einem Podman-Container.
ifdef MYOSOTIS_DEVCONTAINER

RUN :=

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

image:
	$(PODMAN) build --tag $(IMAGE) $(CURDIR)/.devcontainer

shell: image
	$(PODMAN_RUN) --interactive --tty $(IMAGE) bash

endif

check: image
	$(RUN) ./gradlew --no-daemon build

format: image
	$(RUN) ./gradlew --no-daemon spotlessApply
