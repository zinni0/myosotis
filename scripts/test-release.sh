#!/bin/sh
# Prüft scripts/release.sh. Läuft als Teil von "make check".
set -eu

fail() {
    echo "FEHLER: $1" >&2
    exit 1
}

script=$(cd "$(dirname "$0")" && pwd)/release.sh
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

expect_version() {
    output=$(sh "$script" version "$1") || fail "version $1 scheitert"
    [ "$output" = "$2" ] || fail "version $1 ergibt: $output, erwartet: $2"
}

# Erwartet einen Abbruch mit passender Meldung.
expect_failure() {
    message=$1
    shift
    if output=$(sh "$script" "$@" 2>&1); then
        fail "release.sh $* ist erfolgreich"
    fi
    case $output in
        *"$message"*) ;;
        *) fail "release.sh $* meldet: $output" ;;
    esac
}

expect_version v0.0.0-beta.1 "0.0.0-beta.1 1"
expect_version v0.1.0-beta.1 "0.1.0-beta.1 10001"
expect_version v0.1.0-beta.98 "0.1.0-beta.98 10098"
expect_version v0.1.0 "0.1.0 10099"
expect_version v0.1.1-beta.1 "0.1.1-beta.1 10101"
expect_version v1.2.3 "1.2.3 1020399"
expect_version v2099.99.99 "2099.99.99 2099999999"

for tag in "" 1.2.3 v1.2 v1.2.3.4 v01.2.3 v1.02.3 v1.2.03 v1.2.3-beta v1.2.3-beta.0 \
    v1.2.3-beta.01 v1.2.3-rc.1 v1.100.0 v1.0.100 v10000.0.0 "v1.2.3 x" "v1.2.3
v1.2.4"; do
    expect_failure "Kein Release-Tag" version "$tag"
done
expect_failure "Beta-Nummer über 98" version v1.2.3-beta.99
expect_failure "MAJOR über 2099" version v2100.0.0

# Branches und Reihenfolge in einem eigenen Repo.
export GIT_AUTHOR_NAME=test GIT_AUTHOR_EMAIL=test@example.invalid
export GIT_COMMITTER_NAME=test GIT_COMMITTER_EMAIL=test@example.invalid
export GIT_CONFIG_GLOBAL=/dev/null GIT_CONFIG_SYSTEM=/dev/null

commit() {
    git commit --quiet --allow-empty --message "$1"
}

git init --quiet --initial-branch=main "$work/repo"
cd "$work/repo"
commit start
git switch --quiet --create develop
git switch --quiet --create feature
commit feature
feature=$(git rev-parse HEAD)
git switch --quiet develop
git merge --quiet --no-ff --message "merge feature" feature
develop=$(git rev-parse HEAD)
git switch --quiet main
git merge --quiet --no-ff --message "merge develop" develop
main=$(git rev-parse HEAD)
git update-ref refs/remotes/origin/main "$main"
git update-ref refs/remotes/origin/develop "$develop"

git switch --quiet --detach "$develop"
sh "$script" check v0.1.0-beta.1 || fail "Beta auf develop abgelehnt"
expect_failure "liegt nicht auf main" check v0.1.0
git switch --quiet --detach "$main"
sh "$script" check v0.1.0 || fail "Release auf main abgelehnt"
expect_failure "liegt nicht auf develop" check v0.1.0-beta.1
git switch --quiet --detach "$feature"
expect_failure "liegt nicht auf develop" check v0.1.0-beta.1
expect_failure "Kein Release-Tag" check v0.1

git switch --quiet --detach "$develop"
git tag v0.1.0-beta.2
git tag vorschau
sh "$script" check v0.1.0-beta.2 || fail "Eigener Tag zählt als Vorgänger"
sh "$script" check v0.1.0-beta.3 || fail "Höhere Beta abgelehnt"
expect_failure "nicht neuer als v0.1.0-beta.2" check v0.1.0-beta.1

# Keystore nur außerhalb des Repos und nie über eine vorhandene Datei.
repository=$(dirname "$(dirname "$script")")
sh "$script" keystore-path "$work/neu.p12" || fail "Neuer Keystore abgelehnt"
: >"$work/alt.p12"
expect_failure "existiert bereits" keystore-path "$work/alt.p12"
expect_failure "existiert bereits" keystore "$work/alt.p12" "$work/alt.p12"
expect_failure "absoluter Pfad" keystore-path neu.p12
expect_failure "Verzeichnis fehlt" keystore-path "$work/fehlt/neu.p12"
expect_failure "nicht im Repo" keystore-path "$repository/neu.p12"
ln -s "$repository" "$work/link"
expect_failure "nicht im Repo" keystore-path "$work/link/neu.p12"

# Signaturprüfung mit einem nachgestellten apksigner.
cat >"$work/apksigner" <<'FAKE'
#!/bin/sh
[ -n "$FAKE_DN" ] || exit 1
echo "Signer #1 certificate DN: $FAKE_DN"
FAKE
chmod +x "$work/apksigner"
export APKSIGNER="$work/apksigner"
FAKE_DN=CN=Myosotis sh "$script" verify app.apk >/dev/null || fail "Signierte APK abgelehnt"
export FAKE_DN=
expect_failure "Signatur ungültig" verify app.apk
export FAKE_DN="C=US, O=Android, CN=Android Debug"
expect_failure "Debug-Schlüssel" verify app.apk

expect_failure "Keystore fehlt" build v0.1.0 "$work/fehlt.p12"
unset MYOSOTIS_KEYSTORE_PASSWORD
expect_failure "Passwort fehlt" build v0.1.0 "$work/alt.p12" </dev/null

# Veröffentlichen mit einem nachgestellten gh.
printf '#!/bin/sh\necho "$*"\n' >"$work/gh"
chmod +x "$work/gh"
PATH=$work:$PATH
cd "$work"
expect_failure "APK fehlt" publish v0.1.0
mkdir -p build/release
: >build/release/myosotis-0.1.0.apk
: >build/release/myosotis-0.1.0-beta.1.apk
options="--verify-tag --title"
output=$(sh "$script" publish v0.1.0)
[ "$output" = "release create v0.1.0 build/release/myosotis-0.1.0.apk $options v0.1.0 --generate-notes" ] ||
    fail "publish v0.1.0 ruft auf: $output"
output=$(sh "$script" publish v0.1.0-beta.1)
case $output in
    *"myosotis-0.1.0-beta.1.apk"*"--prerelease") ;;
    *) fail "publish v0.1.0-beta.1 ruft auf: $output" ;;
esac

echo "release.sh: ok"
