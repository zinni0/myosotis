#!/bin/sh
# Versionsnummern, Prüfungen, Bau und Schlüssel für Releases.
#   release.sh version TAG   gibt versionName und versionCode aus
#   release.sh check TAG     prüft Tag, Branch und Reihenfolge des ausgecheckten Stands
#   release.sh keystore-path PFAD        prüft den Ort für einen neuen Keystore
#   release.sh keystore PFAD ANZEIGE     erzeugt den Keystore, nie über eine Datei
#   release.sh build TAG KEYSTORE        baut die signierte APK nach build/release/
#   release.sh verify APK                prüft die Signatur
#   release.sh publish TAG               veröffentlicht die gebaute APK mit gh
set -eu

fail() {
    echo "FEHLER: $1" >&2
    exit 1
}

# vX.Y.Z-beta.N oder vX.Y.Z, ohne führende Nullen.
valid_tag() {
    number='(0|[1-9][0-9]?)'
    [ "$(printf '%s' "$1" | wc -l)" -eq 0 ] &&
        printf '%s\n' "$1" |
        grep -Eqx "v(0|[1-9][0-9]{0,3})\.$number\.$number(-beta\.[1-9][0-9]?)?"
}

# Ausgabe "versionName versionCode". Der Code ist MAJOR*1000000+MINOR*10000+PATCH*100+N,
# bei Betas ist N die Beta-Nummer (1 bis 98), sonst 99.
release_version() {
    valid_tag "$1" || fail "Kein Release-Tag (vX.Y.Z oder vX.Y.Z-beta.N): $1"
    name=${1#v}
    core=${name%%-*}
    major=${core%%.*}
    rest=${core#*.}
    minor=${rest%.*}
    patch=${rest#*.}
    build=99
    case $name in
        *-beta.*)
            build=${name##*.}
            [ "$build" -le 98 ] || fail "Beta-Nummer über 98: $1"
            ;;
    esac
    # Android erlaubt höchstens 2100000000.
    [ "$major" -le 2099 ] || fail "MAJOR über 2099: $1"
    echo "$name $((major * 1000000 + minor * 10000 + patch * 100 + build))"
}

release_branch() {
    case $1 in
        *-beta.*) echo develop ;;
        *) echo main ;;
    esac
}

# Der Stand muss selbst auf dem Branch liegen, nicht nur hineingemergt sein.
check_branch() {
    branch=$(release_branch "$1")
    head=$(git rev-parse HEAD)
    git rev-list --first-parent "refs/remotes/origin/$branch" | grep -qx "$head" ||
        fail "$1 liegt nicht auf $branch"
}

# Android installiert nur höhere Versionsnummern über eine vorhandene App.
check_newest() {
    version=$(release_version "$1")
    code=${version#* }
    for other in $(git tag --list 'v*'); do
        if [ "$other" != "$1" ] && valid_tag "$other"; then
            version=$(release_version "$other")
            [ "${version#* }" -lt "$code" ] || fail "$1 ist nicht neuer als $other"
        fi
    done
}

# Der Schlüssel gehört nie in das öffentliche Repo.
check_keystore_path() {
    case $1 in
        /*) ;;
        *) fail "KEYSTORE muss ein absoluter Pfad sein: $1" ;;
    esac
    [ ! -e "$1" ] && [ ! -L "$1" ] || fail "Datei existiert bereits: $1"
    directory=$(cd -P "$(dirname "$1")" 2>/dev/null && pwd) ||
        fail "Verzeichnis fehlt: $(dirname "$1")"
    repository=$(cd -P "$(dirname "$0")/.." && pwd)
    case $directory/ in
        "$repository"/*) fail "KEYSTORE darf nicht im Repo liegen: $1" ;;
    esac
}

# keytool fragt das Passwort selbst ab. PKCS12 nutzt es auch für den Schlüssel.
create_keystore() {
    [ ! -e "$1" ] || fail "Datei existiert bereits: $2"
    umask 077
    keytool -genkeypair -storetype PKCS12 -keystore "$1" -alias myosotis \
        -keyalg RSA -keysize 4096 -validity 10000 -dname CN=Myosotis
    cat <<SECRETS

Keystore angelegt: $2
Datei und Passwort jetzt sichern. Ohne beides gibt es keine Updates mehr.

Die Secrets für GitHub im Repo setzen:
  base64 -w0 "$2" | gh secret set RELEASE_KEYSTORE_BASE64
  gh secret set RELEASE_KEYSTORE_PASSWORD
SECRETS
}

# Lehnt ungültige und Debug-Signaturen ab. Welcher Schlüssel es sonst war,
# wird nicht geprüft.
verify_apk() {
    tool=${APKSIGNER:-}
    if [ -z "$tool" ]; then
        for candidate in "$ANDROID_HOME"/build-tools/*/apksigner; do
            tool=$candidate
        done
    fi
    certificates=$("$tool" verify --print-certs "$1") || fail "Signatur ungültig: $1"
    printf '%s\n' "$certificates"
    case $certificates in
        *"CN=Android Debug"*) fail "Mit dem Debug-Schlüssel signiert: $1" ;;
        *"certificate DN:"*) ;;
        *) fail "Kein Zertifikat gefunden: $1" ;;
    esac
}

# Aus der Umgebung oder von der Standardeingabe, nie als Argument.
read_password() {
    if [ -z "${MYOSOTIS_KEYSTORE_PASSWORD:-}" ]; then
        if [ -t 0 ]; then
            printf 'Keystore-Passwort: ' >&2
            trap 'stty echo' EXIT
            stty -echo
        fi
        IFS= read -r MYOSOTIS_KEYSTORE_PASSWORD || true
        if [ -t 0 ]; then
            stty echo
            trap - EXIT
            echo >&2
        fi
    fi
    [ -n "$MYOSOTIS_KEYSTORE_PASSWORD" ] || fail "Keystore-Passwort fehlt"
}

build_apk() {
    version=$(release_version "$1")
    [ -f "$2" ] || fail "Keystore fehlt: $2"
    read_password
    apk=app/build/outputs/apk/release/app-release.apk
    # Alte Ergebnisse dürfen nicht als neue durchgehen.
    rm -rf "$(dirname "$apk")" build/release
    # Ohne Configuration Cache, sonst landet das Passwort auf der Platte.
    MYOSOTIS_VERSION_NAME=${version% *} MYOSOTIS_VERSION_CODE=${version#* } \
        MYOSOTIS_KEYSTORE=$2 MYOSOTIS_KEYSTORE_PASSWORD=$MYOSOTIS_KEYSTORE_PASSWORD \
        ./gradlew --no-daemon --no-configuration-cache :app:assembleRelease
    [ -f "$apk" ] || fail "Keine signierte APK gebaut"
    verify_apk "$apk"
    mkdir -p build/release
    cp "$apk" "build/release/myosotis-${version% *}.apk"
}

# In build/release/ legt nur build_apk etwas ab, nach bestandener Signaturprüfung.
publish_release() {
    version=$(release_version "$1")
    apk=build/release/myosotis-${version% *}.apk
    [ -f "$apk" ] || fail "APK fehlt: $apk"
    set -- "$1" "$apk" --verify-tag --title "$1" --generate-notes
    case $1 in
        *-beta.*) set -- "$@" --prerelease ;;
    esac
    gh release create "$@"
}

case ${1:-} in
    version) release_version "${2:-}" ;;
    check)
        release_version "${2:-}" >/dev/null
        check_branch "$2"
        check_newest "$2"
        ;;
    keystore-path) check_keystore_path "${2:-}" ;;
    keystore) create_keystore "$2" "$3" ;;
    build) build_apk "${2:-}" "${3:-}" ;;
    verify) verify_apk "${2:-}" ;;
    publish) publish_release "${2:-}" ;;
    *) fail "Unbekannter Aufruf, siehe Kopf von release.sh" ;;
esac
