#!/bin/bash
# Builds, aligns and signs the APK. Version comes from app/AndroidManifest.xml.
#
# Signing (you supply your own key, none is included in this repository):
#   KS        path to your keystore            (default: ./my-release.jks)
#   KS_ALIAS  key alias inside the keystore    (default: oneui10)
#   KS_PASS   keystore password; the same value is used as the key password.
#             If unset you are asked for it.
#   EXPECT_CERT  optional SHA-256 of a certificate you expect; the build warns if it differs.
# See ../BUILD.md for the keytool command that creates a key.
set -euo pipefail
cd "$(dirname "$0")"
T=${TOOLS_DIR:-$PWD/tools}
export JAVA_HOME=${JAVA_HOME_25:-$T/jdk25}; export PATH=$JAVA_HOME/bin:$PATH
BT=$T/sdk/build-tools/35.0.0; AJ=$T/sdk/platforms/android-35/android.jar
D8="java -cp $T/r8-9.5.34.jar com.android.tools.r8.D8"
L=$PWD/deps/lib; N=$PWD/deps/native/arm64-v8a
KS=${KS:-$PWD/my-release.jks}; ALIAS=${KS_ALIAS:-oneui10}
# Certificate of the official release APKs (public fingerprint). Only a build signed by that
# private key can install over an official release as an update; nobody else's can.
OFFICIAL_CERT=e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af
EXPECT_CERT=${EXPECT_CERT:-}
[ -f "$KS" ] || { echo "Keystore not found: $KS" >&2
  echo "Create one first (see BUILD.md), or point KS at your own keystore. Example:" >&2
  echo "  keytool -genkeypair -v -storetype PKCS12 -keystore my-release.jks -alias oneui10 -keyalg RSA -keysize 2048 -validity 10000" >&2
  exit 1; }

VC=$(sed -n 's/.*android:versionCode="\([0-9]*\)".*/\1/p' app/AndroidManifest.xml | head -1)
VN=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' app/AndroidManifest.xml | head -1)
echo "Building v$VN (versionCode $VC)"
[ -n "${KS_PASS:-}" ] || { read -r -s -p "Keystore password: " KS_PASS; echo; export KS_PASS; }
export KS_PASS

OUT=$PWD/out-apk; rm -rf "$OUT"; mkdir -p "$OUT/classes" "$OUT/dex" "$OUT/stage/lib/arm64-v8a" release
LIBJARS="$L/litertlm-classes-0.20.0.jar $L/gson-2.14.0.jar $L/kotlin-stdlib-2.4.0.jar $L/kotlin-reflect-2.4.0.jar $L/kotlinx-coroutines-core-jvm-1.11.0.jar $L/kotlinx-coroutines-android-1.11.0.jar"
CP="$AJ:libs/api-82.jar:$(echo $LIBJARS | tr ' ' ':'):$L/annotations-23.0.0.jar"

$BT/aapt2 compile --dir app/res -o "$OUT/res.zip"
mkdir -p "$OUT/gen"
$BT/aapt2 link -o "$OUT/unsigned.apk" -I "$AJ" --manifest app/AndroidManifest.xml -A app/assets --java "$OUT/gen" "$OUT/res.zip"
javac -Xlint:-options -source 11 -target 11 -encoding UTF-8 -cp "$CP" -d "$OUT/classes" $(find app/src "$OUT/gen" -name '*.java')
# app + libraries -> native multidex (min-api 30)
$D8 --min-api 30 --release --lib "$AJ" --classpath libs/api-82.jar --classpath "$L/annotations-23.0.0.jar" \
  --output "$OUT/dex" $(find "$OUT/classes" -name '*.class') $LIBJARS 2>&1 | grep -v -i 'warning.*\(module-info\|META-INF/versions\)' || true
ls "$OUT/dex"/classes*.dex >/dev/null

# arm64 native libs (stored uncompressed, page aligned; extractNativeLibs=false)
cp "$N/liblitertlm_jni.so" "$N/libLiteRt.so" "$N/libLiteRtClGlAccelerator.so" "$OUT/stage/lib/arm64-v8a/"

# Java resources Kotlin needs at runtime (service loaders, builtins); no class files, no signatures
python3 - "$OUT/unsigned.apk" "$OUT/dex" "$OUT/stage" $LIBJARS << 'PY'
import sys, zipfile, os, glob
apk, dexdir, stage, jars = sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:]
z = zipfile.ZipFile(apk, "a", zipfile.ZIP_DEFLATED)
have = set(z.namelist())
for d in sorted(glob.glob(os.path.join(dexdir, "classes*.dex"))):
    z.write(d, os.path.basename(d)); have.add(os.path.basename(d))
for so in sorted(glob.glob(os.path.join(stage, "lib/arm64-v8a/*.so"))):
    n = "lib/arm64-v8a/" + os.path.basename(so)
    z.write(so, n, compress_type=zipfile.ZIP_STORED); have.add(n)
for j in jars:
    with zipfile.ZipFile(j) as jz:
        for n in jz.namelist():
            if n.endswith("/") or n.endswith(".class"): continue
            u = n.upper()
            if u.startswith("META-INF/") and not u.startswith("META-INF/SERVICES/"): continue
            if n in have: continue
            z.writestr(n, jz.read(n)); have.add(n)
z.close()
PY
$BT/zipalign -f -P 16 4 "$OUT/unsigned.apk" "$OUT/aligned.apk"
$BT/zipalign -c -P 16 -v 4 "$OUT/aligned.apk" | grep -E 'lib/|Verification' || true
APK="release/oneuimodule2-v$VN.apk"
$BT/apksigner sign --ks "$KS" --ks-key-alias "$ALIAS" --ks-pass env:KS_PASS --key-pass env:KS_PASS --out "$APK" "$OUT/aligned.apk"
$BT/apksigner verify --print-certs "$APK" >"$OUT/certs.txt"
CERT=$(sed -n 's/.*certificate SHA-256 digest: //p' "$OUT/certs.txt" | head -1 || true)
$BT/apksigner verify --verbose "$APK" >"$OUT/verify.txt"
head -4 "$OUT/verify.txt"
$BT/aapt2 dump badging "$APK" >"$OUT/badging.txt"
head -1 "$OUT/badging.txt"
echo "Signer cert SHA-256: $CERT"
if [ -n "$EXPECT_CERT" ] && [ "$CERT" != "$EXPECT_CERT" ]; then
  echo "WARNING: signer certificate differs from EXPECT_CERT ($EXPECT_CERT)."
fi
if [ "$CERT" = "$OFFICIAL_CERT" ]; then echo "Signed with the official release certificate."
else echo "Note: signed with your own certificate. This build will NOT install over an APK signed with a different key, such as the official release; uninstall that first (this clears the module's settings)."; fi
sha256sum "$APK"; stat -c '%s bytes' "$APK"
