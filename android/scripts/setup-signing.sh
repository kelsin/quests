#!/usr/bin/env bash
# Creates the release keystore, stores it in 1Password and saves it as GitHub Actions secrets. Run it once, on your
# Mac, after the GitHub repo exists and you're signed in to `op` and `gh`:
#
#   android/scripts/setup-signing.sh [keystore path]     # default ~/Documents/quests-android-release.jks
#
# Environment: REPO (default kelsin/quests), OP_VAULT (default Private).
# No password is printed or put on a command line.
set -euo pipefail

repo="${REPO:-kelsin/quests}"
vault="${OP_VAULT:-Private}"
keystore="${1:-$HOME/Documents/quests-android-release.jks}"
alias="quests-android"
title="Android Quest Keystore and Password"

# macOS ships a /usr/bin/keytool stub that only says "Unable to locate a Java Runtime", so use the JDK's own keytool,
# finding Homebrew's openjdk@17 through env.sh when JAVA_HOME isn't set.
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/keytool" ]; then
  # shellcheck source=android/scripts/env.sh
  . "$(dirname "$0")/env.sh" >/dev/null
fi
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/keytool" ]; then
  echo "No JDK found: brew install openjdk@17, or set JAVA_HOME" >&2
  exit 1
fi
keytool() { "$JAVA_HOME/bin/keytool" "$@"; }

for tool in op gh jq; do
  command -v "$tool" >/dev/null || { echo "$tool not found" >&2; exit 1; }
done
if [ -e "$keystore" ]; then
  echo "$keystore already exists; not overwriting it. Move it away first if you really want a new key." >&2
  exit 1
fi

tmp="$(mktemp -d)"
id=""
cleanup() {
  status=$?
  rm -rf "$tmp"
  if [ "$status" -ne 0 ] && [ -n "$id" ]; then
    echo "Failed after creating the 1Password item \"$title\" (id $id) in vault $vault; look it over before re-running." >&2
  fi
}
trap cleanup EXIT

# The generated password is the store and key password (PKCS12 uses one for both).
id="$(op item create --category Password --title "$title" --vault "$vault" \
  --generate-password='letters,digits,32' --format json | jq -r .id)"
KEYSTORE_PASSWORD="$(op read "op://$vault/$id/password")"
export KEYSTORE_PASSWORD

umask 077
keytool -genkeypair -keystore "$keystore" -storetype PKCS12 -alias "$alias" \
  -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=quests-android" \
  -storepass:env KEYSTORE_PASSWORD -keypass:env KEYSTORE_PASSWORD

fingerprint="$(keytool -list -v -keystore "$keystore" -storepass:env KEYSTORE_PASSWORD -alias "$alias" |
  sed -n 's/^[[:space:]]*SHA256:[[:space:]]*//p')"
[ -n "$fingerprint" ] || { echo "Could not read the certificate fingerprint" >&2; exit 1; }

# gh reads each value from stdin, so none of them reach the command line or the terminal.
base64 < "$keystore" | gh secret set ANDROID_KEYSTORE_BASE64 --repo "$repo"
printf '%s' "$KEYSTORE_PASSWORD" | gh secret set ANDROID_KEYSTORE_PASSWORD --repo "$repo"
printf '%s' "$KEYSTORE_PASSWORD" | gh secret set ANDROID_KEY_PASSWORD --repo "$repo"
printf '%s' "$alias" | gh secret set ANDROID_KEY_ALIAS --repo "$repo"

op item edit "$id" --vault "$vault" \
  "Release signing.keystore[file]=$keystore" \
  "Release signing.key alias[text]=$alias" \
  "Release signing.keystore type[text]=PKCS12 (store and key use this item's password)" \
  "Release signing.certificate SHA-256[text]=$fingerprint" \
  "Release signing.github repo[text]=$repo (secrets ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD)" \
  >/dev/null

# Check that the attachment 1Password holds is the keystore file we made.
op read --out-file "$tmp/k.jks" "op://$vault/$id/Release signing/keystore"
cmp "$keystore" "$tmp/k.jks" || { echo "The keystore attached in 1Password differs from $keystore" >&2; exit 1; }

echo "1Password item: $title (id $id, vault $vault)"
echo "Keystore:       $keystore"
echo "Certificate SHA-256: $fingerprint"
