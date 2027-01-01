#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

# Android SDK location. Set ANDROID_HOME (or ANDROID_SDK_ROOT) before building.
ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BUILD_TOOLS_DIR="${BUILD_TOOLS_DIR:-}"
if [ -z "$BUILD_TOOLS_DIR" ] && [ -d "$ANDROID_HOME/build-tools" ]; then
  STABLE="$(ls -1 "$ANDROID_HOME/build-tools" 2>/dev/null \
    | grep -E '^[0-9]+(\.[0-9]+)*$' | sort -V | tail -n 1 || true)"
  [ -n "$STABLE" ] && BUILD_TOOLS_DIR="$ANDROID_HOME/build-tools/$STABLE"
fi
ANDROID_JAR="${ANDROID_JAR:-$ANDROID_HOME/platforms/android-34/android.jar}"
if [ -z "${AAPT2:-}" ]; then
  if [ -n "$BUILD_TOOLS_DIR" ] && [ -x "$BUILD_TOOLS_DIR/aapt2" ]; then
    AAPT2="$BUILD_TOOLS_DIR/aapt2"
  elif command -v aapt2 >/dev/null; then
    AAPT2="aapt2"
  else
    echo "aapt2 not found. Install Android SDK Build-Tools or set AAPT2." >&2
    exit 1
  fi
fi
D8_JAR="${D8_JAR:-$BUILD_TOOLS_DIR/lib/d8.jar}"
if [ -z "${APKSIGNER:-}" ]; then
  if [ -n "$BUILD_TOOLS_DIR" ] && [ -x "$BUILD_TOOLS_DIR/apksigner" ]; then
    APKSIGNER="$BUILD_TOOLS_DIR/apksigner"
  else
    APKSIGNER="apksigner"
  fi
fi
API_JAR="$ROOT/libs/api-82.jar"
BUILD="$ROOT/build"

[ -f "$ANDROID_JAR" ] || {
  echo "android.jar not found: $ANDROID_JAR" >&2
  echo "Install Android platform 34 or set ANDROID_JAR." >&2
  exit 1
}
[ -f "$D8_JAR" ] || {
  echo "d8.jar not found: $D8_JAR" >&2
  echo "Install Android SDK Build-Tools or set BUILD_TOOLS_DIR / D8_JAR." >&2
  exit 1
}
if [ "$AAPT2" = "aapt2" ]; then
  command -v aapt2 >/dev/null || {
    echo "aapt2 not found in PATH." >&2
    exit 1
  }
else
  [ -x "$AAPT2" ] || {
    echo "aapt2 not executable: $AAPT2" >&2
    exit 1
  }
fi
if [ "$APKSIGNER" = "apksigner" ]; then
  command -v apksigner >/dev/null || {
    echo "apksigner not found in PATH." >&2
    exit 1
  }
else
  [ -x "$APKSIGNER" ] || {
    echo "apksigner not executable: $APKSIGNER" >&2
    exit 1
  }
fi
[ -f "$API_JAR" ] || {
  echo "Xposed API jar not found: $API_JAR" >&2
  exit 1
}
command -v javac >/dev/null || {
  echo "javac not found; JDK 17 or newer is required." >&2
  exit 1
}

VERSION_CODE="$(sed -n 's/.*android:versionCode="\([0-9][0-9]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -n 1)"
VERSION_NAME="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/src/main/AndroidManifest.xml | head -n 1)"
[ -n "$VERSION_CODE" ] && [ -n "$VERSION_NAME" ] || {
  echo "Could not read versionCode/versionName from AndroidManifest.xml" >&2
  exit 1
}

KEYSTORE="${KEYSTORE:-$HOME/.android/debug.keystore}"
if [ ! -f "$KEYSTORE" ]; then
  command -v keytool >/dev/null || {
    echo "keytool not found; a JDK is required to create a debug keystore." >&2
    exit 1
  }
  mkdir -p "$(dirname "$KEYSTORE")"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null
fi

rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/gen" "$BUILD/dex"

echo "[1/6] compile resources"
"$AAPT2" compile --dir app/src/main/res -o "$BUILD/res.zip"

echo "[2/6] link resources"
"$AAPT2" link -o "$BUILD/base.apk" -I "$ANDROID_JAR" \
  --manifest app/src/main/AndroidManifest.xml -R "$BUILD/res.zip" \
  --java "$BUILD/gen" -A app/src/main/assets \
  --min-sdk-version 30 --target-sdk-version 34 \
  --version-code "$VERSION_CODE" --version-name "$VERSION_NAME" --auto-add-overlay

echo "[3/6] javac"
find app/src/main/java "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -source 17 -target 17 -encoding UTF-8 \
  -classpath "$ANDROID_JAR:$API_JAR" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "[4/6] d8"
java -cp "$D8_JAR" com.android.tools.r8.D8 --release --min-api 30 \
  --lib "$ANDROID_JAR" --classpath "$API_JAR" \
  --output "$BUILD/dex" $(find "$BUILD/classes" -name '*.class')

ls -l "$BUILD/dex"
echo "[5/6] insert dex"
python3 - "$BUILD/base.apk" "$BUILD/dex" "$BUILD/unsigned.apk" <<'PY'
import sys, zipfile, os
base, dexdir, out = sys.argv[1:4]
with zipfile.ZipFile(base, 'r') as zin, zipfile.ZipFile(out, 'w') as zout:
    for item in zin.infolist():
        data = zin.read(item.filename)
        zi = zipfile.ZipInfo(item.filename, date_time=item.date_time)
        zi.compress_type = item.compress_type
        zi.external_attr = item.external_attr
        zout.writestr(zi, data)
    for name in sorted(os.listdir(dexdir)):
        if name.endswith('.dex'):
            zout.write(os.path.join(dexdir, name), name, compress_type=zipfile.ZIP_DEFLATED)
PY

echo "[6/6] sign"
"$APKSIGNER" sign --ks "$KEYSTORE" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android \
  --v2-signing-enabled true --v3-signing-enabled true \
  --out "$BUILD/FuFolder.apk" "$BUILD/unsigned.apk"
"$APKSIGNER" verify --verbose "$BUILD/FuFolder.apk" | head -n 12 || true
ls -lh "$BUILD/FuFolder.apk"
