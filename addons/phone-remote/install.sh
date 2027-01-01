#!/usr/bin/env bash
# Build Phone Remote, install it on the TV and make the certificate the phone will trust.
#   TV_HOST=<tv ip> [REMOTE_NAME=tv-remote] addons/phone-remote/install.sh
# The certificate for the phone ends up in addons/phone-remote/out/. Send it to the phone with AirDrop.
# NEW_CERT=1 makes a new one (the phone must then trust it again).
set -euo pipefail
: "${TV_HOST:?set TV_HOST to the TV IP address}"
NAME=${REMOTE_NAME:-tv-remote}
case "$NAME" in *[!a-z0-9-]*|'') echo "REMOTE_NAME: lower-case letters, digits and dashes only" >&2; exit 2 ;; esac
cd "$(dirname "$0")"
PY=../../tools/venv/bin/python
PKG=home.phoneremote
URI=content://home.phoneremote.setup
tv() { "$PY" -I ../../tools/tv.py "$@"; }

[ -f local.properties ] || { [ -n "${ANDROID_HOME:-}" ] && echo "sdk.dir=$ANDROID_HOME" > local.properties; } || true
if [ -n "${JAVA_HOME:-}" ]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
./gradlew testReleaseUnitTest assembleRelease -q --console=plain

"$PY" -I ../../tools/b64push.py app/build/outputs/apk/release/app-release.apk /data/local/tmp/phoneremote.apk >/dev/null
OUT=$(tv 'pm install -r /data/local/tmp/phoneremote.apk; rm -f /data/local/tmp/phoneremote.apk')
case "$OUT" in *Success*) ;; *) echo "ERROR: pm install failed: $OUT" >&2; exit 1 ;; esac
tv "pm grant $PKG android.permission.WRITE_SECURE_SETTINGS"

mkdir -p out
PUB=$(tv "content call --uri $URI --method pubkey" | sed -n 's/.*pubkey=\([A-Za-z0-9+\/=]*\).*/\1/p')
[ -n "$PUB" ] || { echo "ERROR: the TV gave no public key" >&2; exit 1; }
if [ "${NEW_CERT:-0}" = 1 ] || [ ! -f out/tv.der ] || [ "$(cat out/pub 2>/dev/null)" != "$PUB" ]; then
  T=$(mktemp -d); trap 'rm -rf "$T"' EXIT; umask 077
  printf -- '-----BEGIN PUBLIC KEY-----\n%s\n-----END PUBLIC KEY-----\n' "$(echo "$PUB" | fold -w 64)" > "$T/pub.pem"
  # This authority can vouch for one name only, and its key is deleted below, so it can never sign again.
  cat > "$T/ca.cnf" <<C
[req]
distinguished_name=dn
prompt=no
x509_extensions=ca
[dn]
CN=TV remote ($NAME)
[ca]
basicConstraints=critical,CA:TRUE,pathlen:0
keyUsage=critical,keyCertSign
subjectKeyIdentifier=hash
nameConstraints=critical,permitted;DNS:$NAME.local,excluded;IP:0.0.0.0/0.0.0.0,excluded;IP:0:0:0:0:0:0:0:0/0:0:0:0:0:0:0:0
C
  cat > "$T/leaf.cnf" <<C
basicConstraints=critical,CA:FALSE
keyUsage=critical,digitalSignature
extendedKeyUsage=serverAuth
subjectAltName=DNS:$NAME.local
C
  openssl ecparam -name prime256v1 -genkey -noout -out "$T/ca.key"
  openssl req -x509 -new -key "$T/ca.key" -sha256 -days 800 -config "$T/ca.cnf" -out "$T/ca.pem"
  openssl x509 -new -force_pubkey "$T/pub.pem" -subj "/CN=$NAME.local" -CA "$T/ca.pem" -CAkey "$T/ca.key" \
    -sha256 -days 800 -extfile "$T/leaf.cnf" -outform DER -out "$T/tv.der"
  openssl x509 -inform DER -in "$T/tv.der" -out "$T/tv.pem"
  openssl verify -CAfile "$T/ca.pem" "$T/tv.pem" >/dev/null
  openssl x509 -in "$T/ca.pem" -outform DER -out "out/$NAME.cer"
  cp "$T/tv.der" out/tv.der; echo "$PUB" > out/pub
  rm -rf "$T"
fi
R=$(tv "content call --uri $URI --method cert --arg '$(base64 < out/tv.der | tr -d '\n')'")
case "$R" in *result=ok*) ;; *) echo "ERROR: certificate refused: $R" >&2; exit 1 ;; esac
tv "content call --uri $URI --method start" >/dev/null
echo "Installed. Address: https://$NAME.local:8443"
echo "Certificate for the phone: addons/phone-remote/out/$NAME.cer"
