#!/bin/sh
# Prüft "make pair", "make install" und die Release-Ziele ohne Handy. Läuft als Teil von "make check".
set -eu

fail() {
    echo "FEHLER: $1" >&2
    exit 1
}

# Die leere Zuweisung überschreibt Adressen aus der Umgebung.
expect_missing() {
    target=$1
    variable=$2
    shift 2
    if output=$(make "$target" "$variable=" "$@" 2>&1); then
        fail "make $target ohne $variable ist erfolgreich"
    fi
    case $output in
        *"$variable fehlt"*) ;;
        *) fail "make $target ohne $variable meldet: $output" ;;
    esac
}

expect_command() {
    case $1 in
        *"$2"*) ;;
        *) fail "Befehl fehlt: $2" ;;
    esac
}

expect_missing pair PAIR_ADDR
expect_missing install PHONE_ADDR

# Probelauf: zeigt die Befehle, ohne sie auszuführen.
pair=$(make --dry-run pair PAIR_ADDR=192.0.2.1:1111)
expect_command "$pair" 'adb pair "192.0.2.1:1111"'

install=$(make --dry-run install PHONE_ADDR=192.0.2.1:2222)
expect_command "$install" ':app:assembleDebug'
expect_command "$install" 'adb connect'
expect_command "$install" 'install -r'
case $install in
    *uninstall*) fail "make install darf nicht deinstallieren" ;;
esac

expect_missing release-apk TAG
expect_missing release-apk KEYSTORE TAG=v1.2.3
expect_missing keystore KEYSTORE

release=$(make --dry-run release-apk TAG=v1.2.3 KEYSTORE=/tmp/release.p12)
expect_command "$release" 'release.sh build "v1.2.3"'
case $release in
    *PASSWORD*) fail "make release-apk darf kein Passwort in der Befehlszeile haben" ;;
esac

echo "make pair/install/release: ok"
