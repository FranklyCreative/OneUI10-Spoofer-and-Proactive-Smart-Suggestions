# Agent notes

For AI coding agents (Codex, Cursor and similar). Humans can start with the [README](README.md), [BUILD.md](BUILD.md) and [CONTRIBUTING.md](CONTRIBUTING.md).

## What this is

An Xposed / LSPosed / Vector module (**Features Unlocker**, formerly One UI 10 Spoofer) for rooted Samsung phones. For apps the user scopes, it reports One UI 10 (and optionally the SM-S958B / Galaxy S27 Ultra identity). It features a Samsung One UI 9 interface with Features and Apps tabs, real extracted One UI 9.5 sparkles, a Galaxy AI screen-edge aurora glow on app open/save/apply, Writing Assist / Transcript Assist / Photo Assist / Bixby A-series floating-feature flags with early One UI 3.1+ AI-safe version-spoof skipping, built-in live zero-reboot Torch Fix v2.1 manager, optional Samsung Headline in System UI with crash-loop guard, a built-in Spoof Check screen (`:spoofcheck`), auto-save switches with a floating Apply & restart bar, clear real ROM vs spoofed AI display, opt-in bug and installed-APK diagnostic reports, manual GitHub Releases OTA checks, and on-device Gemma 4 reply suggestions inside Samsung Highlights pills. Package: `uk.localresearch.oneuimodule2`. Current release: 2.20 (versionCode 22). Licence: Apache 2.0.

It does not install One UI 10, does not modify system files, and does not unlock features that need newer APKs. A separate KernelSU module for the flashlight lives in [extras/torch-fix](extras/torch-fix/); leave it alone unless the task is about that module.

## Repo layout

```
README.md, BUILD.md, CONTRIBUTING.md, AGENTS.md, LICENSE
source/
  app/            manifest, resources, Java (uk.localresearch.oneuimodule2)
  libs/           Xposed API, compile-time only
  tests/          ParseTest.java (207 unit checks)
  build.sh        compile, dex, package, align, sign
  test.sh         run the unit checks
  fetch-tools.sh  download JDK, SDK pieces and libraries (not committed)
  tools/, deps/   created by fetch-tools.sh; do not commit
licences/         third-party licences
extras/torch-fix/ optional KernelSU flashlight module
```

There is no Gradle project.

## Build

From `source/`, on Linux (or WSL2 / a Linux VM). Plain Windows is not supported.

```bash
cd source
./fetch-tools.sh
./test.sh
# Once: create a local key (never commit it)
export PATH="$PWD/tools/jdk25/bin:$PATH"
keytool -genkeypair -v -storetype PKCS12 -keystore my-release.jks -alias oneui10 \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=My One UI 10 spoofer build"
KS_PASS='your-keystore-password' ./build.sh
```

`build.sh` reads `KS` (default `./my-release.jks`), `KS_ALIAS` (default `oneui10`) and `KS_PASS` (prompted if unset). Optional `EXPECT_CERT` warns if the signer certificate does not match.

A throwaway key is fine for local test builds. It will not install over the official v2.8 / v2.9 APKs, which are signed with the maintainer's key. Uninstall the official app first (`adb uninstall uk.localresearch.oneuimodule2`); that clears settings. See [BUILD.md](BUILD.md).

## Test

```bash
cd source
./test.sh
```

This runs 207 checks in `tests/ParseTest.java` on the JVM. No phone is required. **All 207 must pass.** New logic should add a check in that file.

## Code style

The build is a hand-written `javac` + `d8` pipeline in `build.sh`. Do not add Gradle, Maven or Android Studio project files. Keep spoofing, notifications, and Gemma 4 suggestions completely offline with zero background network calls and zero analytics (`android.permission.INTERNET` is used strictly for manual on-demand GitHub Releases update checks in `UpdateChecker.java`). Spoofing must stay limited to the apps the user ticks, and must never run in Settings, Galaxy Store, or Samsung account and payment apps.

## Key hooks and files

All under `source/app/src/uk/localresearch/oneuimodule2/`:

- `SpoofHooks.java` — One UI / SEP / `getprop` / Samsung AI floating-feature (`SemFloatingFeature` AI version `20271` & `DISABLE_NATIVE_AI=false`) / optional expanded device identity spoof for scoped apps
- `SysUiReplyHooks.java` — Optional Samsung Headline enablement (`persist.debug.sysui.headline=true`, `persist.debug.block_headlin_bixby_automation_effect=false`, `SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION >= 20271`, and `StatusBarHeadline` guard) plus Gemma suggestions inside Samsung Highlights reply pills (System UI only; never spoofs One UI version or device model in System UI); resolves `InflatedSmartReplyViewHolder.smartReplyView` and unclips parents strictly after window attachment so all three pills align together with rounded ends
- `CalendarGate.java` — no suggestion card for calendar, reminder or alarm notifications, with the documented exceptions
- `CardDedupe.java` — identical suggestion cards are shown once
- `GemmaRuntime.java` — on-device Gemma 4 through LiteRT-LM; all native `Engine` and `Conversation` init/run/close calls share one dedicated `gemma-engine` thread with `CloseGuard` deferred release (never interrupt JNI on timeout); sample prompt text uses "Sam"
- `ConversationGate.java` — suggestions only for real conversations
- `SuggestionsListenerService.java` — notification listener
- `Config.java`, `SuggestionsConfig.java` — presets and suggestion settings
- `source/tests/ParseTest.java` — the unit checks

`source/app/assets/xposed_init` is the Xposed entry list.

## Safety

- **Never commit keys, passwords, tokens, models, APKs or personal data** (serial numbers, account names, emails, IP addresses, local Windows user-folder paths). Use **Sam** in sample or test text, not a real name.
- Do not advise a KernelSU soft reboot. It can drop the home screen if Galaxy Labs "Full folders" is on. Prefer a full restart; the user then reloads Dirty Frag and Vector.
- Changes on a rooted device are at the user's risk. Do not install to a phone, or change anything on one, unless the user clearly asked for that.

## Pull requests

- Keep PRs small and focused.
- Run `./test.sh` and make sure all 177 checks pass; add checks for new logic.
- If behaviour changes, update the README changelog (and the README itself when needed).
- In the PR, say what changed and which phone and One UI build you tested on.
