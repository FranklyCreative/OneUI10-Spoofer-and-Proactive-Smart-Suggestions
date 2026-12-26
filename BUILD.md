# Building

Starting with **v4.0**, Features Unlocker builds as a standard Gradle Android project (`source/`) using **SESL9** (Samsung One UI 9 AndroidX & Material Components from `tribalfs/sesl-androidx` and `tribalfs/sesl-material-components-android`) and official Samsung One UI icons (`io.github.oneuiproject:icons:1.1.0` from Maven Central).

## What you need

- Windows, Linux, or macOS with **JDK 25** (required because `com.google.ai.edge.litertlm:litertlm-android:0.20.0` ships Java 25 bytecode, class file major version 69).
- **Android SDK** with:
  - `platforms;android-37.0` (`compileSdk = 37`, required by `sesl.androidx.appcompat` `minCompileSdk=37`)
  - `build-tools;37.0.0` (includes `zipalign` and `apksigner`)
- A **GitHub Personal Access Token** (classic or fine-grained) with the `read:packages` scope to download the SESL9 artifacts from GitHub Packages (`https://maven.pkg.github.com/tribalfs/sesl-androidx` and `https://maven.pkg.github.com/tribalfs/sesl-material-components-android`).
- Gradle 9.6.1 wrapper (`source/gradlew` / `source/gradlew.bat`) and AGP 9.5.3 are configured in `source/`.

## Configure GitHub Packages (`read:packages`)

Never commit tokens or credentials into the repository. Add your GitHub username and `read:packages` token to your user-level `~/.gradle/gradle.properties`:

```properties
ghUsername=YOUR_GITHUB_USERNAME
ghAccessToken=YOUR_GITHUB_READ_PACKAGES_TOKEN
```

Alternatively, `source/settings.gradle.kts` reads environment variables `GH_USERNAME` (or `GITHUB_ACTOR`) and `GH_ACCESS_TOKEN` (or `GITHUB_TOKEN`).

Point Gradle to your Android SDK by creating `source/local.properties` (gitignored):

```properties
sdk.dir=/path/to/android-sdk
```

## Build steps

Use `./build.sh` from `source/` (Gradle wrapper). `./build.sh` or `./build.sh full` builds the Vector module release. `./build.sh play` builds the Play release. `./build.sh all` builds both. The full variant contains the Vector module. The Play variant is standalone.

All Gradle commands run from the `source/` directory with `JAVA_HOME` set to JDK 25:

### Linux / macOS

```bash
cd source
export JAVA_HOME=/path/to/jdk-25

# 1. Build debug APK
./gradlew :app:assembleFullDebug :app:assemblePlayDebug

# 2. Build unsigned release APK
./gradlew :app:assembleFullRelease
```

### Windows (PowerShell)

```powershell
cd source
$env:JAVA_HOME = 'C:\path\to\jdk-25'

# 1. Build debug APK
.\gradlew.bat :app:assembleFullDebug :app:assemblePlayDebug

# 2. Build unsigned release APK
.\gradlew.bat :app:assembleFullRelease
```

Outputs:
- Debug APK: `source/app/build/outputs/apk/full/debug/app-full-debug.apk`
- Unsigned release APK: `source/app/build/outputs/apk/full/release/app-full-release-unsigned.apk`

## Align and sign a release APK

For an isolated test install, run `./gradlew :app:assembleFullPreview`. The unsigned APK is in `app/build/outputs/apk/full/preview/`. Align and sign it locally with the existing Preview key. The separate package `uk.localresearch.oneuimodule2.preview` has its own bridge permission and Shizuku authorization. Enable only one edition at a time.

Publish Preview as a GitHub prerelease tagged `vX.Y.Z-preview` with the matching `Features-Unlocker-X.Y.Z-Preview.apk` and checksum. Check the signing certificate against the previously published Preview. Preview 4.7.3 and later check the 20 most recent releases for this pattern and offer optional daily alerts. Keep stable releases signed with the original Full key.

No signing key is included in this repository, and you should never commit one (`.gitignore` excludes `*.jks`, `*.keystore`, and `source/local.properties`).

```bash
# For a separate distribution only. Official updates require the original key.
keytool -genkeypair -v -storetype PKCS12 -keystore my-release.jks -alias oneui10 \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Features Unlocker Build"

# 1. Align (preserves uncompressed 16 KB page-aligned arm64-v8a .so libs)
mkdir -p release
zipalign -P 16 -f 4 \
  app/build/outputs/apk/full/release/app-full-release-unsigned.apk \
  app/build/outputs/apk/full/release/app-full-release-aligned.apk

# 2. Sign with apksigner (v2/v3)
apksigner sign \
  --ks my-release.jks \
  --ks-key-alias oneui10 \
  --out release/oneuimodule2-v4.7.1.apk \
  app/build/outputs/apk/full/release/app-full-release-aligned.apk

# 3. Verify signature, alignment, and seven Full permissions (see AGENTS.md)
apksigner verify --print-certs release/oneuimodule2-v4.7.1.apk
zipalign -c -P 16 4 release/oneuimodule2-v4.7.1.apk
aapt2 dump permissions release/oneuimodule2-v4.7.1.apk
```

### Installing over an existing copy

Android only installs an update when the signature matches and `versionCode` is higher.

- A build signed with **your** key cannot install over official releases, which are signed with the maintainer's key (`e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af`). Uninstall the official app first (`adb uninstall uk.localresearch.oneuimodule2`); note that uninstalling clears module settings.
- Once your own signed build is installed, later builds signed with the same key upgrade cleanly in place as long as `versionCode` increases.

## Unit tests

On Linux, run `bash fetch-tools.sh` from `source/` once to populate the local test libraries in `tools/` and `deps/lib/`. Set `ANDROID_JAR` to your SDK’s android.jar if needed. The pure-Java JVM unit test suite lives in `source/tests/ParseTest.java` and runs without a phone:

```bash
cd source
# Point JAVA_HOME_25 at JDK 25. The test harness uses the local test JARs.
export JAVA_HOME_25="$JAVA_HOME"
./test.sh
```

## Bump the version

The current app is 4.7.1 (code 46). Update the Gradle version in `source/app/build.gradle.kts`, the Full manifest’s module description and the release checks in `.github/workflows/android-check.yml`. Keep the README and changelog in sync. The bundled floating-feature ZIP has its own independent version.

## Install on a phone

```bash
adb install --no-incremental -r release/oneuimodule2-v4.7.1.apk
```

Always pass `--no-incremental` when installing over ADB. Default ADB incremental installs mount the APK on `incremental-fs` (IncFS), which Vector's daemon cannot read from its isolated mount namespace ("the framework could not find its APK to load").

Then follow the Install, Scope and Restart steps in the [README](README.md).

## Layout

```text
source/
  settings.gradle.kts    Gradle repos (Google, Maven Central, GitHub Packages SESL9)
  build.gradle.kts       Root AGP 9.5.3 plugin configuration
  gradle.properties      AndroidX & JVM settings
  gradlew / gradlew.bat  Gradle 9.6.1 wrapper
  app/
    build.gradle.kts     App module (compileSdk 37, minSdk 30, targetSdk 34, SESL9 + LiteRT-LM)
    AndroidManifest.xml  Flavor-specific permissions, Xposed metadata, SESL9 theming-meta
    src/                 Java sources (uk.localresearch.oneuimodule2)
    res/                 SESL9 layouts, themes, colors, menus, drawables, meta_998_sesl_app.xml
    src/full/assets/     xposed_init, bundled ai-ff-fix & torch-fix assets
  libs/                  api-82.jar, the Xposed API (compileOnly)
  tests/                 ParseTest.java (pure-Java JVM unit suite)
  release/               Signed release artifacts & SHA256SUMS.txt
licences/                Third-party licences
extras/                  Optional standalone check app & torch-fix module
```

## Notes

- ABI is arm64-only (`lib/arm64-v8a`), `minSdk = 30`, `targetSdk = 34`, `compileSdk = 37`.
- `source/app/build.gradle.kts` excludes official non-SESL duplicate AndroidX/Material artifacts (`androidx.core`, `androidx.appcompat`, `androidx.fragment`, `androidx.preference`, `androidx.recyclerview`, `androidx.coordinatorlayout`, `androidx.drawerlayout`, `androidx.swiperefreshlayout`, `androidx.viewpager2`, `androidx.customview`, `androidx.slidingpanelayout`, `com.google.android.material`) per `tribalfs/sesl-androidx` guidelines.
- LiteRT-LM (`litertlm-android:0.20.0`, `litert:2.4.0`, `litert-gpu:2.4.0`) is wired non-transitively with `useLegacyPackaging = false` so the APK contains strictly the 3 uncompressed arm64-v8a native libraries (`libLiteRt.so`, `libLiteRtClGlAccelerator.so`, `liblitertlm_jni.so`) and zero unwanted Play Asset Delivery / WorkManager permissions.
- `AndroidManifest.xml` strips `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` via `tools:node="remove"` so the final APK declares only the intended permissions for each edition.
- The Gemma model is not part of the build. See the README for where to get it.
- The sample text in the "Test Gemma" prompt in `GemmaRuntime.java` and live test suggestion uses the placeholder name "Sam".

## 5.0 Preview validation

Build the functional pre-release from the source directory with ./gradlew :app:assembleFullPreview. Use the Preview signing key and check its SHA-256 certificate against the previous public Preview. The signed asset name expected by the update checker is Features-Unlocker-5.0.0-Preview.apk, paired with its .sha256 file and the v5.0.0-preview pre-release tag.

Run the existing JVM suite with ./test.sh and the native layout tests with ./gradlew :app:testFullDebugUnitTest. The latter exercise the Full interface, including light and dark layouts, the notification sheet and cover-to-inner-screen transitions. They do not activate device hooks.
