#!/bin/sh
# Makes the key that signs the app's releases. Run it once, in a terminal: ./dev.sh key
#
# Android installs an update only if it is signed with the same key as the installed app, so the folder this makes
# has to be backed up. Nothing of it belongs in the repository.
set -e
cd "$(dirname "$0")/.."
. scripts/lib.sh

MIN_LENGTH=10

# Reads a line without showing it. Gives 1 at the end of the input.
read_secret() {
  stty -echo 2> /dev/null || true
  status=0
  IFS= read -r REPLY || status=$?
  stty echo 2> /dev/null || true
  echo
  return $status
}

ask_password() {
  echo "Choose a password for the key: at least $MIN_LENGTH characters, without accents."
  while :; do
    printf 'Password: '
    read_secret || fail "No password was given, no key was made."
    password=$REPLY
    if [ ${#password} -lt $MIN_LENGTH ] || printf '%s' "$password" | LC_ALL=C grep -q '[^!-~]'; then
      echo "At least $MIN_LENGTH characters, only unaccented letters, digits and signs, no spaces."
      continue
    fi
    printf 'Once more: '
    read_secret || fail "No password was given, no key was made."
    if [ "$REPLY" = "$password" ]; then
      return 0
    fi
    echo "The two are not the same."
  done
}

if [ -e "$KEY_STORE" ] || [ -e "$PASSWORD_FILE" ]; then
  fail "There is a key in $SIGNING already. It is not replaced: updates need the same key."
fi
if ! docker build -q -t tawa-build docker; then
  fail "The Docker image could not be built, no key was made."
fi
ask_password
mkdir -p "$SIGNING"
(umask 077 && printf '%s' "$password" > "$PASSWORD_FILE")
if ! docker run --rm -v "$SIGNING:/signing" tawa-build keytool -genkeypair \
    -keystore /signing/release.jks -storetype PKCS12 -storepass:file /signing/password \
    -alias tawa -keyalg RSA -keysize 4096 -validity 36500 -dname CN=Tawa || [ ! -f "$KEY_STORE" ]; then
  rm -f "$KEY_STORE" "$PASSWORD_FILE"
  fail "The key could not be made."
fi
echo
echo "The key and its password are in $SIGNING"
echo "Back up this folder now, to a place only you can read. Without it no update can be installed over the"
echo "app: it would have to be uninstalled, with its data, and installed again."
