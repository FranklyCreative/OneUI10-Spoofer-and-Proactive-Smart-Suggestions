#!/bin/bash
# Compiles src/main/java + src/full/java (via Gradle fullDebug) plus tests/ParseTest.java and runs all JVM unit checks.
set -euo pipefail
cd "$(dirname "$0")"
T=${TOOLS_DIR:-$PWD/tools}
export JAVA_HOME=${JAVA_HOME_25:-$T/jdk25}; export PATH=$JAVA_HOME/bin:$PATH
J=$T/json-20250517.jar
L=$PWD/deps/lib
O=$PWD/out-test; rm -rf "$O"; mkdir -p "$O/classes"

./gradlew :app:compileFullDebugJavaWithJavac --quiet

CLASSES="$PWD/app/build/intermediates/javac/fullDebug/compileFullDebugJavaWithJavac/classes"
R_JAR="$PWD/app/build/intermediates/compile_and_runtime_r_class_jar/fullDebug/processFullDebugResources/R.jar"
[ -f "$R_JAR" ] || R_JAR="$PWD/app/build/intermediates/compile_and_runtime_not_namespaced_r_class_jar/fullDebug/processFullDebugResources/R.jar"
SDK_DIR=$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null | tr -d '\r' || true)
AJ="${ANDROID_JAR:-${SDK_DIR}/platforms/android-37.0/android.jar}"
[ -f "$AJ" ] || AJ="$T/sdk/platforms/android-35/android.jar"

CP="$CLASSES:$R_JAR:$J:$AJ:libs/api-82.jar:$L/litertlm-classes-0.20.0.jar:$L/gson-2.14.0.jar:$L/kotlin-stdlib-2.4.0.jar:$L/kotlinx-coroutines-core-jvm-1.11.0.jar:$L/annotations-23.0.0.jar"
javac -Xlint:-options -encoding UTF-8 -cp "$CP" -d "$O/classes" tests/ParseTest.java
java -cp "$O/classes:$CP" uk.localresearch.oneuimodule2.ParseTest | tee "$O/result.txt"
echo "PASS lines: $(grep -c '^PASS' "$O/result.txt"), FAIL lines: $(grep -c '^FAIL' "$O/result.txt")"
! grep -q '^FAIL' "$O/result.txt"

# Exercise payment state without loading an ad SDK or contacting a live service.
javac -encoding UTF-8 -d "$O/classes" app/src/network/java/uk/localresearch/oneuimodule2/CoffeeVerification.java tests/CoffeeVerificationTest.java
java -cp "$O/classes" uk.localresearch.oneuimodule2.CoffeeVerificationTest
