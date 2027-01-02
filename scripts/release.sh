#!/bin/sh
# Versionsnummern und Prüfungen für Releases.
#   release.sh version TAG   gibt versionName und versionCode aus
#   release.sh check TAG     prüft Tag, Branch und Reihenfolge des ausgecheckten Stands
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

case ${1:-} in
    version) release_version "${2:-}" ;;
    check)
        release_version "${2:-}" >/dev/null
        check_branch "$2"
        check_newest "$2"
        ;;
    *) fail "Aufruf: release.sh version|check TAG" ;;
esac
