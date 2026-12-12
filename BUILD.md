# Building

The build is a plain shell script that uses the Android command-line tools directly. There is no Gradle project.

## What you need

- Linux x86-64. On macOS or Windows, use WSL2 or a Linux VM. The build scripts do not run on plain Windows.
- `bash`, `curl`, `tar`, `unzip`, `python3`, `sha256sum`.
- About 1 GB of downloads and about 1.4 GB of disk space.

The JDK, Android SDK pieces and libraries are not stored in this repository. `fetch-tools.sh` downloads them and checks each library against a pinned SHA-256.

## Steps

All commands run from the `source/` directory.

```bash
cd source

# 1. Download JDK 25, build-tools 35.0.0, android.jar, D8/R8 and the libraries (into ./tools and ./deps)
./fetch-tools.sh

# 2. Run the unit checks (291 checks, plain JVM, no phone needed)
./test.sh

# 3. Create your own signing key (once)
export PATH="$PWD/tools/jdk25/bin:$PATH"
keytool -genkeypair -v -storetype PKCS12 -keystore my-release.jks -alias oneui10 \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=My One UI 10 spoofer build"

# 4. Build, align and sign
KS_PASS='your-keystore-password' ./build.sh
```

The signed APK is written to `source/release/oneuimodule2-v<version>.apk`, and the script prints its SHA-256 and signer certificate.

## Signing

No signing key is included in this repository, and you should never commit one. `.gitignore` excludes `*.jks`, `*.keystore` and similar files.

`build.sh` reads these environment variables:

| Variable | Meaning | Default |
| --- | --- | --- |
| `KS` | Path to your keystore | `./my-release.jks` |
| `KS_ALIAS` | Key alias in the keystore | `oneui10` |
| `KS_PASS` | Keystore password, also used as the key password. If unset, the script asks | none |
| `EXPECT_CERT` | Optional SHA-256 of the certificate you expect. The build warns if it differs | none |

With a PKCS12 keystore (the default for modern `keytool`) the key password is the same as the keystore password, which is what the script assumes.

### Installing over an existing copy

Android only installs an update when the signature matches and the `versionCode` is higher.

- A build signed with **your** key cannot install over the official v2.8 and v2.9 releases, which are signed with the maintainer's key. Uninstall the official one first (`adb uninstall uk.localresearch.oneuimodule2`). This clears the module's settings.
- Once you have installed your own build, later builds signed with the same key install over it as updates, as long as the `versionCode` goes up.
- The official release certificate SHA-256 is `e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af`. `build.sh` tells you whether your build matches it. Nobody else can match it.

## Bump the version

Edit `app/AndroidManifest.xml`: raise `android:versionCode` (v3.2 is 25, so use 26 or higher) and change `android:versionName`. The output file name follows the version name.

## Install on a phone

```bash
adb install --no-incremental -r release/oneuimodule2-v3.2.apk
```

Always pass `--no-incremental` when installing over ADB. Default ADB incremental installs mount the APK on `incremental-fs` (IncFS), which Vector's daemon cannot read from its isolated mount namespace ("the framework could not find its APK to load").

Then follow the Install, Scope and Restart steps in the [README](README.md).

## Layout

```
source/
  app/            AndroidManifest.xml, resources, Java sources (uk.localresearch.oneuimodule2)
  libs/           api-82.jar, the Xposed API, compile-time only
  tests/          ParseTest.java, the 291 unit checks
  build.sh        compile, dex, package, align and sign
  test.sh         compile and run the unit checks
  fetch-tools.sh  download tools and libraries (not committed)
  tools/          created by fetch-tools.sh
  deps/           created by fetch-tools.sh
licences/         third-party licences
```

## Notes

- The pipeline is arm64-only (`lib/arm64-v8a`), minimum SDK 30, target SDK 34.
- LiteRT-LM 0.20.0 classes are Java 25 bytecode, so JDK 25 is required. The build-tools `d8` is too old for that, which is why D8/R8 9.5.34 is downloaded separately.
- The native libraries are stored uncompressed and 16 KB page aligned. Sign after aligning with `apksigner`; re-signing with an older tool breaks that.
- The Gemma model is not part of the build. See the README for where to get it.
- Tested on a Galaxy S26 Ultra on One UI 9.5 Beta 1 and Beta 2.
- The sample text in the "Test Gemma" prompt in `GemmaRuntime.java` uses a placeholder name ("Hi Sam").
