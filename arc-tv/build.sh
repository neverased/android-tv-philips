#!/bin/sh
set -eu
umask 077
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
if [ -n "${JAVA_HOME:-}" ]; then
    PATH="$JAVA_HOME/bin:$PATH"
fi

javac --release 11 -encoding UTF-8 -d "$work/check" \
    src/pl/dom/arc/Route.java src/pl/dom/arc/WakeCheck.java test/ArcTest.java
java -cp "$work/check" pl.dom.arc.ArcTest
if [ "${1:-}" = test ]; then exit 0; fi

sdk=${ANDROID_HOME:?Ustaw ANDROID_HOME}
platform="$sdk/platforms/android-31/android.jar"
PATH="$sdk/build-tools/36.0.0:$PATH"
mkdir -p "$work/gen" "$work/dex"
aapt2 compile --dir res -o "$work/res.zip"
aapt2 link -I "$platform" --manifest AndroidManifest.xml --java "$work/gen" \
    -o "$work/app.apk" "$work/res.zip"
javac --release 11 -encoding UTF-8 -classpath "$platform" -d "$work/classes" \
    "$work/gen/pl/dom/arc/R.java" src/pl/dom/arc/*.java
d8 --min-api 31 --lib "$platform" --output "$work/dex" "$work/classes/pl/dom/arc/"*.class
(cd "$work/dex" && zip -q0 ../app.apk classes.dex)
zipalign -f 4 "$work/app.apk" "$work/aligned.apk"

keys=${ARC_KEY_DIR:-"$HOME/.local/state/android-tv-philips/arc-tv"}
if [ ! -e "$keys/signer.p12" ] && [ ! -e "$keys/signer.pass" ]; then
    mkdir -p "$keys"
    openssl rand -hex 32 > "$keys/signer.pass"
    keytool -genkeypair -dname "CN=Philips ARC Local" -alias arc-tv -keyalg RSA \
        -keysize 3072 -validity 7400 -storetype PKCS12 -keystore "$keys/signer.p12" \
        -storepass:file "$keys/signer.pass"
fi
apksigner sign --ks "$keys/signer.p12" --ks-pass "file:$keys/signer.pass" \
    --v4-signing-enabled false --out "$work/Soundbar-ARC.apk" "$work/aligned.apk"
apksigner verify "$work/Soundbar-ARC.apk"
aapt dump permissions "$work/Soundbar-ARC.apk"
mkdir -p build
cp "$work/Soundbar-ARC.apk" build/Soundbar-ARC.apk
echo "arc-tv/build/Soundbar-ARC.apk"
