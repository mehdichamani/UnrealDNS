#!/data/data/com.termux/files/usr/bin/bash
# Build the standalone UnrealDNS app without Gradle/Android Studio.
# Works on Termux by default; CI overrides tool paths via environment variables.
set -euo pipefail

cd "$(dirname "$0")"

ENV_FILE="${ANDROID_ENV_FILE:-$HOME/.ssh/secrets/android.env}"
if [ -f "$ENV_FILE" ]; then
    set -a
    # shellcheck disable=SC1090
    . "$ENV_FILE"
    set +a
fi

ANDROID_JAR="${ANDROID_JAR:-build/android.jar}"
if [ ! -f "$ANDROID_JAR" ]; then
    echo "missing Android platform jar: $ANDROID_JAR" >&2
    echo "on Termux put API 28 android.jar at build/android.jar (or set ANDROID_JAR)" >&2
    exit 1
fi

: "${RELEASE_KEYSTORE_PATH:?RELEASE_KEYSTORE_PATH is not set}"
: "${RELEASE_KEYSTORE_PASSWORD:?RELEASE_KEYSTORE_PASSWORD is not set}"
: "${RELEASE_KEY_ALIAS:?RELEASE_KEY_ALIAS is not set}"
: "${RELEASE_KEY_PASSWORD:?RELEASE_KEY_PASSWORD is not set}"

# The env file may contain the desktop path; on Termux use the local copy.
KEYSTORE_PATH="$RELEASE_KEYSTORE_PATH"
if [ ! -f "$KEYSTORE_PATH" ] && [ -f "$HOME/.ssh/secrets/android-release.p12" ]; then
    KEYSTORE_PATH="$HOME/.ssh/secrets/android-release.p12"
fi
if [ ! -f "$KEYSTORE_PATH" ]; then
    echo "keystore not found: $KEYSTORE_PATH" >&2
    exit 1
fi

AAPT2="${AAPT2:-aapt2}"
D8="${D8:-d8}"
APKSIGNER="${APKSIGNER:-apksigner}"
JAVAC="${JAVAC:-javac}"
OUT_APK="build/UnrealDNS.apk"

LIBS=(
    "libs/shizuku/api/classes.jar"
    "libs/shizuku/provider/classes.jar"
    "libs/shizuku/aidl/classes.jar"
    "libs/shizuku/shared/classes.jar"
    "libs/annotation/annotation-1.3.0.jar"
)
for lib in "${LIBS[@]}"; do
    if [ ! -f "$lib" ]; then
        echo "missing library: $lib" >&2
        exit 1
    fi
done

rm -rf build/classes build/dex build/gen build/res.zip build/unsigned.apk "$OUT_APK" "$OUT_APK.idsig"
mkdir -p build/classes build/dex build/gen

CP="$ANDROID_JAR"
for lib in "${LIBS[@]}"; do
    CP="$CP:$lib"
done

"$AAPT2" compile --dir res -o build/res.zip
"$AAPT2" link -o build/unsigned.apk --manifest AndroidManifest.xml \
    -I "$ANDROID_JAR" --java build/gen build/res.zip

"$JAVAC" -source 8 -target 8 -classpath "$CP" -d build/classes \
    $(find src build/gen -name "*.java")

"$D8" --min-api 24 --lib "$ANDROID_JAR" --output build/dex \
    $(find build/classes -name "*.class") \
    "${LIBS[@]}"

python3 - <<'PY'
import glob
import os
import zipfile

with zipfile.ZipFile("build/unsigned.apk", "a", zipfile.ZIP_DEFLATED) as z:
    for dex in sorted(glob.glob("build/dex/classes*.dex")):
        z.write(dex, os.path.basename(dex))
PY

"$APKSIGNER" sign \
    --ks "$KEYSTORE_PATH" \
    --ks-type PKCS12 \
    --ks-key-alias "$RELEASE_KEY_ALIAS" \
    --ks-pass "env:RELEASE_KEYSTORE_PASSWORD" \
    --key-pass "env:RELEASE_KEY_PASSWORD" \
    --out "$OUT_APK" build/unsigned.apk

"$APKSIGNER" verify "$OUT_APK"
ls -lh "$OUT_APK"
