#!/bin/bash
# Build signed iPlay APK with LibVLC Universal Codec Engine (multi-ABI)
set -euo pipefail
P=$(cd "$(dirname "$0")" && pwd)
EDITION=${IPLAY_EDITION:-pro}
SDK_JAR=${SDK_JAR:-$HOME/android-sdk/android-36/android.jar}
KEYDIR=$HOME/.buddy/keys
OUT=$P/build

cleanup_edition() {
  cat > "$P/res/values/edition.xml" <<'XMLEOF'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="iplay_edition">pro</string>
</resources>
XMLEOF
}
trap cleanup_edition EXIT

cat > "$P/res/values/edition.xml" <<XMLEOF
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <string name="iplay_edition">${EDITION}</string>
</resources>
XMLEOF

prop() { [ -f "$P/app.properties" ] && sed -n "s/^$1=//p" "$P/app.properties" | head -1 || true; }
VCODE=$(prop versionCode); VCODE=${VCODE:-1}
VNAME=$(prop versionName); VNAME=${VNAME:-1.0}
MINSDK=$(prop minSdk); MINSDK=${MINSDK:-26}
TARGETSDK=$(prop targetSdk); TARGETSDK=${TARGETSDK:-36}

[ -f "$SDK_JAR" ] || { echo "android.jar missing at $SDK_JAR" >&2; exit 1; }
LIB_JAR="$P/libs/libvlc-core.jar"
[ -f "$LIB_JAR" ] || { echo "Missing $LIB_JAR" >&2; exit 1; }

mkdir -p "$OUT"
rm -rf "$OUT/gen" "$OUT/classes" "$OUT/dex" "$OUT/res.zip" "$OUT/base.apk" "$OUT/aligned.apk" "$OUT/app.apk" "$OUT/app.apk.idsig"
mkdir -p "$OUT/gen" "$OUT/classes" "$OUT/dex"

if [ -f "$P/fastlane/metadata/android/en-US/changelogs/${VCODE}.txt" ]; then
  cp "$P/fastlane/metadata/android/en-US/changelogs/${VCODE}.txt" "$P/assets/whats_new.txt"
fi

echo "1/5 Resources"
RES=()
if [ -d "$P/res" ] && [ -n "$(ls -A "$P/res")" ]; then
  aapt2 compile --dir "$P/res" -o "$OUT/res.zip"
  RES=("$OUT/res.zip")
fi
ASSETS=()
[ -d "$P/assets" ] && ASSETS=(-A "$P/assets")
aapt2 link -I "$SDK_JAR" --manifest "$P/AndroidManifest.xml" \
  --min-sdk-version "$MINSDK" --target-sdk-version "$TARGETSDK" \
  --version-code "$VCODE" --version-name "$VNAME" \
  "${ASSETS[@]}" --java "$OUT/gen" -o "$OUT/base.apk" "${RES[@]}"

echo "2/5 Java"
javac --release 8 -classpath "$SDK_JAR:$LIB_JAR" -Xlint:-options -encoding UTF-8 -nowarn \
  -d "$OUT/classes" $(find "$P/java" "$OUT/gen" -name '*.java')

echo "3/5 Dex"
d8 --release --min-api "$MINSDK" --lib "$SDK_JAR" --output "$OUT/dex" \
  $(find "$P/build/classes" -name '*.class') "$LIB_JAR"

echo "4/5 Package"
python3 - "$OUT/base.apk" "$OUT/dex/classes.dex" "$P/libs" "$OUT/aligned.apk" <<'EOF'
import sys, os, zipfile
src, dex, libsroot, dst = sys.argv[1:]
with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w") as zout:
    entries = [(i, zin.read(i.filename)) for i in zin.infolist()]
    entries.append((zipfile.ZipInfo("classes.dex"), open(dex, "rb").read()))
    entries[-1][0].compress_type = zipfile.ZIP_DEFLATED
    if os.path.isdir(libsroot):
        for abi in sorted(os.listdir(libsroot)):
            abidir = os.path.join(libsroot, abi)
            if not os.path.isdir(abidir):
                continue
            for fn in sorted(os.listdir(abidir)):
                if fn.endswith(".so"):
                    zi = zipfile.ZipInfo(f"lib/{abi}/{fn}")
                    zi.compress_type = zipfile.ZIP_DEFLATED
                    entries.append((zi, open(os.path.join(abidir, fn), "rb").read()))
    for info, data in entries:
        out = zipfile.ZipInfo(info.filename, date_time=info.date_time)
        out.compress_type = info.compress_type
        if info.filename == "assets/ambient/dolby_71_test.wav":
            out.compress_type = zipfile.ZIP_DEFLATED
        out.external_attr = info.external_attr
        if out.compress_type == zipfile.ZIP_STORED:  # align stored resources.arsc to 4 bytes
            start = zout.fp.tell() + 30 + len(out.filename.encode())
            out.extra = b"\0" * ((-start) % 4)
        zout.writestr(out, data, compresslevel=9 if out.compress_type == zipfile.ZIP_DEFLATED else None)
EOF

echo "5/5 Sign"
if [ -n "${IPLAY_KEYSTORE_B64:-}" ] && [ -n "${IPLAY_KEYSTORE_PASS:-}" ]; then
  mkdir -p "$KEYDIR"; chmod 700 "$KEYDIR"
  printf '%s' "$IPLAY_KEYSTORE_B64" | base64 -d > "$KEYDIR/apps.jks"
  printf '%s' "$IPLAY_KEYSTORE_PASS" > "$KEYDIR/password"
  chmod 600 "$KEYDIR/apps.jks" "$KEYDIR/password"
elif [ ! -f "$KEYDIR/apps.jks" ]; then
  mkdir -p "$KEYDIR"; chmod 700 "$KEYDIR"
  head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24 > "$KEYDIR/password"
  chmod 600 "$KEYDIR/password"
  keytool -genkeypair -keystore "$KEYDIR/apps.jks" -alias apps -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$(cat "$KEYDIR/password")" -keypass "$(cat "$KEYDIR/password")" -dname "CN=Buddy apps" >/dev/null 2>&1
fi
apksigner sign --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true \
  --ks "$KEYDIR/apps.jks" --ks-key-alias apps --ks-pass "file:$KEYDIR/password" \
  --out "$OUT/app.apk" "$OUT/aligned.apk"
apksigner verify "$OUT/app.apk"
if [ "$EDITION" = "tv" ]; then
  cp "$OUT/app.apk" "$OUT/iPlay-TV-v${VNAME}.apk"
  echo "Built $OUT/iPlay-TV-v${VNAME}.apk (edition=tv)"
else
  cp "$OUT/app.apk" "$OUT/iPlay-v${VNAME}.apk"
  echo "Built $OUT/iPlay-v${VNAME}.apk (edition=pro)"
fi
echo "Built $OUT/app.apk"
ls -lh "$OUT/app.apk"
