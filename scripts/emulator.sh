#!/bin/sh
# Startet den Emulator in einem Podman-Container und installiert eine APK darin.
#   emulator.sh APK
# PODMAN ist der Aufruf von Podman, "make emulator" setzt ihn.
set -eu

CONTAINER=myosotis-emulator
IMAGE=localhost/myosotis-emulator
AVD_VOLUME=myosotis-emulator-avd
BOOT_SECONDS=${BOOT_SECONDS:-300}
# Legt beim ersten Mal das virtuelle Gerät an, mit Tastatur des Rechners.
START='c=$HOME/.android/avd/phone.avd/config.ini
[ -f $c ] || { echo no | avdmanager create avd -n phone -k "system-images;android-36;google_apis;x86_64" -d pixel_7 && sed -i "/^hw.keyboard *=/d" $c && echo hw.keyboard=yes >> $c; } &&
exec $ANDROID_HOME/emulator/emulator -avd phone -gpu host -no-audio -no-boot-anim -no-snapshot -no-metrics -timezone Europe/Berlin'

fail() {
    echo "FEHLER: $1" >&2
    exit 1
}

# Unzerlegt, weil PODMAN in der Toolbx aus mehreren Wörtern besteht.
podman_() {
    $PODMAN "$@"
}

running() {
    [ "$(podman_ container inspect --format '{{.State.Running}}' "$CONTAINER" 2>/dev/null)" = true ]
}

# Ein stehender Container wird neu angelegt: Die Datei für XAUTHORITY wechselt
# mit jeder Sitzung. Das virtuelle Gerät samt App-Daten liegt im Volume.
start() {
    running && return
    podman_ image exists "$IMAGE" || fail "Das Image $IMAGE fehlt, siehe README."
    [ -n "${XAUTHORITY:-}" ] || fail "XAUTHORITY ist leer, der Emulator braucht eine grafische Sitzung."
    podman_ rm --force --ignore "$CONTAINER"
    podman_ run --detach --name "$CONTAINER" \
        --userns=keep-id:uid=1000,gid=1000 --group-add keep-groups \
        --device /dev/kvm --device /dev/dri --shm-size=2g --security-opt label=disable \
        --env "DISPLAY=${DISPLAY:-:0}" --env XAUTHORITY=/tmp/xauth \
        --volume "$XAUTHORITY:/tmp/xauth:ro" --volume /tmp/.X11-unix:/tmp/.X11-unix:ro \
        --volume "$AVD_VOLUME:/home/ubuntu/.android" \
        "$IMAGE" sh -c "$START"
}

wait_for_boot() {
    waited=0
    until [ "$(podman_ exec "$CONTAINER" adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do
        running || fail "Der Emulator ist beendet: podman logs $CONTAINER"
        [ "$waited" -lt "$BOOT_SECONDS" ] || fail "Der Emulator startet nicht: podman logs $CONTAINER"
        sleep 2
        waited=$((waited + 2))
    done
}

# "install -r" behält die App-Daten. Hier nie deinstallieren.
install_apk() {
    podman_ cp "$1" "$CONTAINER:/tmp/myosotis.apk"
    podman_ exec "$CONTAINER" adb install -r /tmp/myosotis.apk
}

[ -n "${PODMAN:-}" ] || fail "Der Emulator lässt sich nicht aus dem Dev Container starten."
[ -f "${1:-}" ] || fail "APK fehlt: ${1:-}"
start
wait_for_boot
install_apk "$1"
