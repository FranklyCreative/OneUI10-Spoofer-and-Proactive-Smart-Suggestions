#!/bin/bash
# Compiles the app sources plus tests/ParseTest.java and runs the unit checks on a plain JVM (109 checks).
set -euo pipefail
cd "$(dirname "$0")"
T=${TOOLS_DIR:-$PWD/tools}
export JAVA_HOME=${JAVA_HOME_25:-$T/jdk25}; export PATH=$JAVA_HOME/bin:$PATH
BT=$T/sdk/build-tools/35.0.0; AJ=$T/sdk/platforms/android-35/android.jar
L=$PWD/deps/lib; J=$T/json-20250517.jar
O=$PWD/out-test; rm -rf "$O"; mkdir -p "$O/classes" "$O/gen"
$BT/aapt2 compile --dir app/res -o "$O/res.zip"
$BT/aapt2 link -o "$O/res.apk" -I "$AJ" --manifest app/AndroidManifest.xml -A app/assets --java "$O/gen" "$O/res.zip"
CP="$J:$AJ:libs/api-82.jar:$L/litertlm-classes-0.20.0.jar:$L/gson-2.14.0.jar:$L/kotlin-stdlib-2.4.0.jar:$L/kotlinx-coroutines-core-jvm-1.11.0.jar:$L/annotations-23.0.0.jar"
javac -Xlint:-options -encoding UTF-8 -cp "$CP" -d "$O/classes" $(find app/src "$O/gen" tests -name '*.java')
java -cp "$O/classes:$CP" uk.localresearch.oneuimodule2.ParseTest | tee "$O/result.txt"
echo "PASS lines: $(grep -c '^PASS' "$O/result.txt"), FAIL lines: $(grep -c '^FAIL' "$O/result.txt")"
! grep -q '^FAIL' "$O/result.txt"
