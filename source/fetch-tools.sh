#!/bin/bash
# Downloads everything the build needs that is not committed to the repository:
#   ./tools  JDK 25, Android build-tools 35.0.0, android.jar, D8/R8, org.json (Linux x86-64;
#            on macOS or Windows use WSL2 or a Linux VM)
#   ./deps   the Java libraries and arm64 native libraries (LiteRT-LM, LiteRT, Kotlin, gson),
#            each checked against a pinned SHA-256
# Needs: bash, curl, tar, unzip, python3, sha256sum. About 1 GB of downloads, about 1.4 GB on disk.
set -euo pipefail
cd "$(dirname "$0")"
ROOT=$PWD; T=$PWD/tools; mkdir -p "$T"; cd "$T"

# 1. JDK 25 (Eclipse Temurin). LiteRT-LM 0.20.0 classes are Java 25 bytecode, so JDK 25 is required.
if [ ! -x jdk25/bin/java ]; then
  curl -fL -o jdk25.tar.gz "https://api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse"
  mkdir -p jdk25 && tar -xzf jdk25.tar.gz -C jdk25 --strip-components=1 && rm jdk25.tar.gz
fi
export JAVA_HOME=$T/jdk25 PATH=$T/jdk25/bin:$PATH

# 2. Android SDK: build-tools 35.0.0 (aapt2, zipalign, apksigner) and platform android-35 (android.jar)
if [ ! -d sdk/build-tools/35.0.0 ] || [ ! -f sdk/platforms/android-35/android.jar ]; then
  curl -fL -o clt.zip "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"
  mkdir -p sdk/cmdline-tools && unzip -q -o clt.zip -d sdk/cmdline-tools && rm -rf sdk/cmdline-tools/latest \
    && mv sdk/cmdline-tools/cmdline-tools sdk/cmdline-tools/latest && rm clt.zip
  yes | sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root="$T/sdk" --licenses >/dev/null || true
  sdk/cmdline-tools/latest/bin/sdkmanager --sdk_root="$T/sdk" "build-tools;35.0.0" "platforms;android-35"
fi

# 3. D8 / R8 9.5.34 (Google Maven). The build-tools d8 is too old for Java 25 bytecode.
[ -f r8-9.5.34.jar ] || curl -fL -o r8-9.5.34.jar "https://dl.google.com/android/maven2/com/android/tools/r8/9.5.34/r8-9.5.34.jar"

# 4. org.json (tests only; android.jar's copy is a stub)
[ -f json-20250517.jar ] || curl -fL -o json-20250517.jar "https://repo1.maven.org/maven2/org/json/json/20250517/json-20250517.jar"
echo "Tools ready in $T"
cd "$ROOT"

# 5. Libraries and native libraries, fetched from Google Maven and Maven Central and verified.
GM=https://dl.google.com/dl/android/maven2; MC=https://repo1.maven.org/maven2
mkdir -p deps/lib deps/native/arm64-v8a deps/aar
check() { echo "$1  $2" | sha256sum -c --quiet - || { echo "Checksum mismatch for $2" >&2; exit 1; }; }
getjar() { # url sha256 name
  [ -f "deps/lib/$3" ] || curl -fL -o "deps/lib/$3" "$1"; check "$2" "deps/lib/$3"; }
getjar $MC/org/jetbrains/annotations/23.0.0/annotations-23.0.0.jar 7b0f19724082cbfcbc66e5abea2b9bc92cf08a1ea11e191933ed43801eb3cd05 annotations-23.0.0.jar
getjar $MC/com/google/code/gson/gson/2.14.0/gson-2.14.0.jar 2cbd119bf1961c28788310963dc80ba65f58cdeec1dd139c8bdb1240faa2c36f gson-2.14.0.jar
getjar $MC/org/jetbrains/kotlin/kotlin-reflect/2.4.0/kotlin-reflect-2.4.0.jar f0d8e8908624eb4478bb131e9f887366680d2e239741195e548fa5c906963b90 kotlin-reflect-2.4.0.jar
getjar $MC/org/jetbrains/kotlin/kotlin-stdlib/2.4.0/kotlin-stdlib-2.4.0.jar ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c kotlin-stdlib-2.4.0.jar
getjar $MC/org/jetbrains/kotlinx/kotlinx-coroutines-android/1.11.0/kotlinx-coroutines-android-1.11.0.jar c2cb206d27017c7d1bf5ff179787397543d13748dbabb0d7237e1585e0b29044 kotlinx-coroutines-android-1.11.0.jar
getjar $MC/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.11.0/kotlinx-coroutines-core-jvm-1.11.0.jar d1d75aa01dffbb4d1c520e67e4c4e7f5f6174718e7cb4632412503f2f0e604fa kotlinx-coroutines-core-jvm-1.11.0.jar

getaar() { # url sha256 name
  [ -f "deps/aar/$3" ] || curl -fL -o "deps/aar/$3" "$1"; check "$2" "deps/aar/$3"; }
getaar $GM/com/google/ai/edge/litertlm/litertlm-android/0.20.0/litertlm-android-0.20.0.aar 9cd2699d796a7120ff567316de85e797250cc10b2b67cb616c48567b719e7ed8 litertlm-android-0.20.0.aar
getaar $GM/com/google/ai/edge/litert/litert/2.4.0/litert-2.4.0.aar 13926c98f35417b6fe4f104f780ab869747b4a69f08a91ccd224013c6bf71615 litert-2.4.0.aar
getaar $GM/com/google/ai/edge/litert/litert-gpu/2.4.0/litert-gpu-2.4.0.aar 9bf935660d3ba33c45e43345fe77b7f4cc0d8f63ec8e007e45994863254385b2 litert-gpu-2.4.0.aar

python3 - << 'PYEOF'
import zipfile, hashlib, sys
def pull(aar, member, dest, sha):
    data = zipfile.ZipFile("deps/aar/" + aar).read(member)
    if hashlib.sha256(data).hexdigest() != sha:
        sys.exit("Checksum mismatch for " + member + " from " + aar)
    open(dest, "wb").write(data)
pull("litertlm-android-0.20.0.aar", "classes.jar", "deps/lib/litertlm-classes-0.20.0.jar", "41ebcf11e8d4f78075d16ceba910cf4b348dbbc47727d17911680825c150d89c")
pull("litertlm-android-0.20.0.aar", "jni/arm64-v8a/liblitertlm_jni.so", "deps/native/arm64-v8a/liblitertlm_jni.so", "ee16845de713efb03785dc621ebd5c6870b3a2c16a902696239f00182e3aa8a0")
pull("litert-2.4.0.aar", "jni/arm64-v8a/libLiteRt.so", "deps/native/arm64-v8a/libLiteRt.so", "df7fcd5a55a84c5850c256a7f1bcb3c3cc8ee4de4c40426a4fee0d0ef7101cba")
pull("litert-gpu-2.4.0.aar", "jni/arm64-v8a/libLiteRtClGlAccelerator.so", "deps/native/arm64-v8a/libLiteRtClGlAccelerator.so", "0dfc0b9df32eb05905450b6f31648f835cac93a7c2e757479275630258bdf130")
print("Libraries ready in deps/")
PYEOF
