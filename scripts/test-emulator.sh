#!/bin/sh
# Prüft scripts/emulator.sh mit einem nachgestellten Podman. Läuft als Teil von "make check".
set -eu

fail() {
    echo "FEHLER: $1" >&2
    exit 1
}

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

# Schreibt jeden Aufruf mit. RUNNING sagt, ob der Container schon läuft.
cat >"$work/podman" <<'EOF'
echo "$*" >>"$LOG"
case $* in
    "container inspect"*) if [ -f "$LOG.running" ]; then echo true; else echo false; fi ;;
    "run --detach"*) : >"$LOG.running" ;;
    *getprop*) echo 1 ;;
esac
EOF
: >"$work/app.apk"

emulator() {
    LOG="$work/log" PODMAN="sh $work/podman" XAUTHORITY=/run/xauth_test sh scripts/emulator.sh "$@"
}

called() {
    grep -q -- "$1" "$work/log" || fail "Aufruf fehlt: $1"
}

emulator "$work/app.apk" || fail "Start mit stehendem Container schlägt fehl"
called '^rm --force --ignore myosotis-emulator'
called '^run --detach .*/run/xauth_test:/tmp/xauth:ro'
called 'adb install -r /tmp/myosotis.apk'

: >"$work/log"
emulator "$work/app.apk" || fail "Installation in laufendem Container schlägt fehl"
called 'adb install -r'
if grep -Eq '^(run|rm) |uninstall' "$work/log"; then
    fail "Ein laufender Container wird weiterbenutzt und nichts deinstalliert"
fi

if emulator "$work/fehlt.apk" 2>/dev/null; then
    fail "Ohne APK ist der Lauf erfolgreich"
fi

echo "emulator.sh: ok"
