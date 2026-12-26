# Agent notes

For AI coding agents (Codex, Cursor, Antigravity and similar). Humans can start with the [README](README.md), [BUILD.md](BUILD.md) and [CONTRIBUTING.md](CONTRIBUTING.md).

## What this is

An Xposed / LSPosed / Vector module (**Features Unlocker**, formerly One UI 10 Spoofer) for rooted Samsung phones. For apps the user scopes, it reports One UI 10, Samsung Galaxy AI `20271` + suite flags, and optionally the SM-S958B / Galaxy S27 Ultra identity. Version **4.0** (versionCode `27`) is a total **SESL9** (Samsung One UI 9) UI rebuild built on `tribalfs/sesl-androidx` and `tribalfs/sesl-material-components-android`, folding in all v3.3 engineering upgrades: zero-`su` `/proc/self/mountinfo` Incremental-FS (IncFS) Vector safeguard, expanded DEX-level AI flags for Now Suite (`smartsuggestions`, `dressroom`, `rubin.app`), Samsung Health (`shealth`), and Voice Recorder (`voicenote`, isolated from Keyboard), and Live XML Patcher v4.0. Package: `uk.localresearch.oneuimodule2`. Current source: **4.8.21 (versionCode 76)**. Licence: Apache 2.0.

It does not install One UI 10, does not modify system files, and does not unlock features that need newer APKs. A separate KernelSU module for the flashlight lives in [extras/torch-fix](extras/torch-fix/); leave it alone unless the task is about that module.

## Repo layout

```text
README.md, BUILD.md, CONTRIBUTING.md, AGENTS.md, LICENSE
source/
  settings.gradle.kts    Gradle repos (Google, Maven Central, GitHub Packages SESL9)
  build.gradle.kts       Root AGP 9.5.3 build file
  gradle.properties      AndroidX & JVM settings
  gradlew / gradlew.bat  Gradle 9.6.1 wrapper
  app/                   build.gradle.kts, AndroidManifest.xml, SESL9 resources, Java (uk.localresearch.oneuimodule2)
  libs/                  api-82.jar (Xposed API, compileOnly)
  tests/                 ParseTest.java (pure-Java JVM unit checks)
  test.sh                Run the JVM unit checks
licences/                Third-party licences
extras/torch-fix/        Optional KernelSU flashlight module
extras/oneui-check/      Optional standalone check app
```

## Build

Runs on Windows, Linux, or macOS from `source/` with **JDK 25**, **Android SDK 37.0** (`platforms;android-37.0` + `build-tools;37.0.0`), and GitHub Packages `read:packages` credentials (`ghUsername` / `ghAccessToken` in `~/.gradle/gradle.properties`, or `GH_USERNAME` / `GH_ACCESS_TOKEN` env vars). Never print or commit credentials!

```bash
cd source
export JAVA_HOME=/path/to/jdk-25
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

For release distribution, align (`zipalign -p -f 4`), sign with `apksigner`, and verify:
- Official release cert SHA-256: `e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af`
- Exact 7 Full permissions (`aapt2 dump permissions`): `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED`, `POST_NOTIFICATIONS`, `INTERNET`, `VIBRATE`, `uk.localresearch.oneuimodule2.permission.SYSUI_BRIDGE`, `moe.shizuku.manager.permission.API_V23` (merged from the Full-only Shizuku provider)
- Exact 3 uncompressed `lib/arm64-v8a/*.so`: `libLiteRt.so`, `libLiteRtClGlAccelerator.so`, `liblitertlm_jni.so`

See [BUILD.md](BUILD.md) for full signing and installation instructions.

## Test

```bash
cd source
./test.sh
```

This runs the unit checks in `tests/ParseTest.java` on the JVM. No phone is required. **All checks must pass.** New logic should add a check in that file.

## Code style & UI architecture

- **Pure SESL9 UI**: Use authentic `tribalfs/sesl-androidx`, `tribalfs/sesl-material-components-android`, and `io.github.oneuiproject:icons:1.1.0` (`@drawable/ic_oui_*`) components (`AppBarLayout`, `CollapsingToolbarLayout`, `Toolbar`, `SeslSwitchBar`, floating `BottomNavigationView`, `PreferenceFragmentCompat` with `seslSetRoundedCorner(true)`, `SwitchPreferenceCompat`, `SeslSwitchPreferenceScreen`, `AlertDialog`, `SeslShapeDrawable`, 26dp Focus Block cards, `FeaturesUnlocker.OneUiPillButton` stadium pills with Android 12+ dynamic accent, native `@color/sesl_*` / `@color/oneui_*` DayNight tokens, and `@animator/sesl_fragment_*` transitions). Keep `Theme.FeaturesUnlocker` and `Theme.FeaturesUnlocker.Sheet` DayNight-safe with `meta_998_sesl_app.xml`.
- **Anti-clutter sub-pages**: Split complex settings sections into dedicated Back-navigable SESL9 sub-fragments rather than stacking walls of controls onto one page.
- **No duplicate AndroidX/Material dependencies**: Keep all official non-SESL exclusions in `source/app/build.gradle.kts` (`configurations.configureEach`).
- **Offline & privacy guarantees**: Keep local suggestions offline, with zero analytics and zero root requests at launch. Full edition GitHub checks may run manually or through the opt-in daily ReleaseAlertJob. Keep the scheduler permissions and service exclusive to Full. Spoofing must stay limited to the apps the user ticks, and must never run in Settings, Galaxy Store, Samsung Pass, or Samsung account and payment apps. Gemini Understander (`com.google.android.apps.agentunderstander`) is a read-only diagnostic target: do not scope it for Samsung floating features, do not patch Phenotype / DeviceConfig, and do not promise that spoofing makes the stub APK work.

## Key hooks and files

All under `source/app/src/uk/localresearch/oneuimodule2/`:

- `SettingsActivity.java` + SESL9 tab/sub-page fragments (`HomeFragment`, `AppsFragment`, `FeatureHubFragments`, `FullToolsSubFragments`, `ToolsPrefsFragment`) - Main SESL9 One UI 9.5 app shell with collapsing `AppBarLayout`, `SeslSwitchBar` (Home only in Full), 3-tab floating `BottomNavigationView` (`Home`, `Features`, `Settings`), auto-collapsing 3-step setup checklist, 9 Samsung-app feature sub-menus with everyday-top / Advanced-bottom layout, 4-category official Download Hub, and clean 5-row Settings hub
- `SuggestionsSettingsActivity.java` + `SuggestionsPrefsFragment.java` — SESL9 Proactive Smart Replies activity (`SeslSwitchBar` master toggle + dedicated sub-pages for Gemma 4 model management, Allowed apps, Rules/Gates/Quiet hours/Rate limiter, and Recent suggestion log)
- `SpoofTestActivity.java` — SESL9 isolated `:spoofcheck` verifier (`static boolean isSelfHooked()` is hooked by `SpoofHooks.java` — never rename/remove!)
- `SuggestionSheetActivity.java` — SESL9 One UI 9 bottom quick-reply sheet (`Theme.FeaturesUnlocker.Sheet`, `singleTop`, `excludeFromRecents`, `EXTRA_ID = "suggest_id"`)
- `OneUiHaptics.java` — Flagship One UI 9.5 HD linear-motor haptics engine (7 semantic cues, `VibrationEffect.Composition` primitives + `VibrationAttributes.USAGE_TOUCH`, API 30-37 safe fallbacks, `K_HAPTICS` preference cache)
- `FloatingFeaturePatchHelper.java` — Live zero-reboot `/system/etc/floating_feature.xml` patcher (safe Galaxy AI tags from `FloatingFeaturePatchHelper.SAFE_AI_TAGS` + optional `sep_basic` boost via DirtyFrag-safe bind-mount, plus persistent KernelSU/Magisk zip `GalaxyAI-FloatingFeature-Fix-v4.0.zip`; read-only probe never invokes `su`)
- `SettingsBackupHelper.java` — Validated JSON settings export/import (including `K_SYSUI_INLINE_REPLIES` and manual overrides)
- `CompatChecker.java` — Device/One UI compatibility evaluator, Port ROM mismatch detector, zero-`su` `/proc/self/mountinfo` IncFS detector (`isIncrementalFsMount`, `probeApkIncrementalFs`), read-only Gemini Understander stub / SDK 37.2 / Personal Context probe, `summarizeForDevice`, 12-item SDK-tailored `companionRequirements`, installed-first `buildScopeChecklist`, `diagnoseIssues`, and 1-tap `computeAutoSetupPrefs`
- `SpoofHooks.java` — One UI / SEP / `getprop` / Samsung AI floating-feature (`SemFloatingFeature` & `FloatingFeature` AI version `20271`, `DISABLE_NATIVE_AI=false`, Writing/Transcript/Bixby/Photo/Health/Now/More AI flags, cloud-safe Honeyboard, SDK<37 SmartCapture AI-safe guard) / optional expanded device identity spoof for scoped apps. Opt-in `gemini_agent` scopes only the Google app, skips One UI / SEP version spoofing there, and never hooks Gemini Understander for Samsung floating features.
- `NowBarGlowHooks.java` - Opt-in Full-edition AGSL glow for the lock-screen Now Bar (`K_NOW_BAR_AGSL_GLOW`, OFF by default, descendant-ranked `848x224` pill fit) and stock-faithful status-bar Headline AI-agent pills (`K_HEADLINE_AGSL_GLOW` off-by-default test toggle for AI agent/automation pills only + `K_HEADLINE_GOOGLE_ENERGY` Google/Gemini fallback only, via ZZLF's Compose `HeadlineEffect` slot with `overContents=false` lifecycle tracker mounting an unclipped `HeadlineOuterGlowOverlayView` behind `ComposeView`; Media, Call, Timer, Sports, and generic pills ALWAYS return `NONE` and preserve stock Samsung `HeadlineAccentRing`). Loads the extracted `agsl_now_bar_roundrect` / optional `agsl_now_bar_squircle` JSON from Full assets (with `XModuleResources` + APK `ZipFile` fallbacks), strips unused `uniform shader composable` for `Paint.setShader`, applies crisp hardware blur (never compiles Pass 2 AGSL with radius 0, never uses the washed-out 45 px blob), updates geometry outside `onDraw` with negative margins, preserves native Gemini/Bixby effects, pauses on screen off / AoD (`Display.STATE_ON` + `DisplayManager` + `StatusBarStateControllerImpl.setIsDozing`) / hidden pill / Reduce Motion, keeps touches pass-through, and auto-disables on fatal errors. Play has no System UI hooks or shader classes/assets.
- `AiGlowButtonFrame.java` + `InAppButtonGlowProvider.java` (Full + Play) + `GlowActionButtonPreference.java` - Reusable in-app outer-aura pill button wrapper (`Style.GEMINI` diffuse Ask Gemini blue/cyan/lavender aura; `Style.MUSIC` real Samsung Music 16.2.47.3 roundrect AGSL in Full vs original `AiPresenceEffectView` in Play), tied to `Config.K_EDGE_GLOW` and automatically pausing on detach, invisibility, screen off, Reduce Motion, and Battery Saver.
- `ProactivePopupController.java` - Full-only System UI-hosted One UI 9.5 glowing floating Proactive Assistance popup (`K_PROACTIVE_FLOATING_POPUP`, OFF by default, zero new manifest permissions, zero API keys/network in System UI). Renders a `26dp` DayNight frosted floating pill card with diffuse Ask Gemini / GoogleColors AGSL outer aura, up to 3 real actionable chips, swipe/outside-tap/8 s auto-dismiss, and strict suppression on Keyguard, AoD/screen-off, active IME keyboard, and blocked source/foreground apps (Settings, Galaxy Store, Samsung Pay/Wallet, Samsung Pass, banking/auth).
- `SysUiReplyHooks.java` - Optional Samsung Headline enablement (`persist.debug.sysui.headline=true`, `SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION >= 20271`, `FF_SYSUI_BRIEF_NOTIF`, `StatusBarHeadline` + deferred `BarRune.STATUS_BAR_HEADLINE` guard), opt-in Gemma inline reply pills (`K_SYSUI_INLINE_REPLIES`, OFF by default), opt-in Gemini-powered Proactive Assistance native ZZLF `NudgeEnergyEffectView` 16-stop `GoogleColors` AGSL chips (`K_PROACTIVE_ASSISTANCE`, OFF by default, bounded `PROACTIVE_MAP` max 24 isolated from `MAP`, signature-guarded `SysUiBridge` `STATE_PROACTIVE` delivery, `Ranking.getNudgeActions` real `PendingIntent` actions + private `RECEIVER_NOT_EXPORTED` copy receiver with zero network/keys in System UI), opt-in Now Bar / Headline AGSL glow (`NowBarGlowHooks`), and opt-in Gemini Live in Headline (`headline_gemini_live`, OFF by default; works independently of `sysui_headline_v2`, overrides `SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT`, defers `NotiRune.NOTI_ONGOING_GEMINI_DEMO` / `NOTI_ONGOING_ACTIVITY_AGENT_EFFECT` + `BarRune.STATUS_BAR_HEADLINE` checks until after `SystemUIInitializer.init` with `BasicRune` primed first, hooks `OngoingActivityDataHelper.isExceptionalOngoingActivity` for Google id 100/101 on `convmode_notification_channel_id`, and hooks `AllowedOngoingActivityListManager.isRonAgentApp` for Google/Gemini); installs zero hooks when off, respects `SysUiCrashGuard`, runs `BroadcastReceiver` on daemon `oneui10-sysui-rx` thread, preloads <=6 sparkle frames asynchronously, coalesces invalidation, caps `MAP` and `PROACTIVE_MAP` to 24 each, and never spoofs One UI version or device model in System UI. In-app Headline lighting preview (`AiPresenceEffectView`, `headline_lighting_preset`, default Off) does not hook System UI pills.
- `CalendarGate.java` — No suggestion card for calendar, reminder or alarm notifications, with the documented exceptions
- `CardDedupe.java` — Identical suggestion cards are shown once
- `GemmaRuntime.java` — On-device Gemma 4 through LiteRT-LM; dedicated daemon `gemma-engine` thread with `CloseGuard` deferred release (never interrupt JNI on timeout), 2.2 GB free-RAM gate, 60 s idle unload, 2-failure 15-min `CircuitBreaker`, and Auto/CPU/GPU backend selector with GPU auto-demotion; sample prompt text uses "Sam"
- `ConversationGate.java` — Suggestions only for real conversations
- `SuggestionsListenerService.java` — Notification listener (no eager charging warmup, releases Gemma on `TRIM_MEMORY_UI_HIDDEN`, runs when either standalone Smart Replies or opt-in Proactive Assistance is enabled, enforces hard-deny + quiet hours + rate limits + bounded content-hash dedupe, and bridges validated replies / proactive Gemini chips to System UI via signature-protected `SysUiBridge`)
- `Config.java`, `SuggestionsConfig.java` — Presets, URL constants, and suggestion settings
- `source/tests/ParseTest.java` — JVM unit checks

`source/app/assets/xposed_init` is the Xposed entry list.

## Safety

- **Never commit keys, passwords, tokens, models, APKs or personal data** (serial numbers, account names, emails, IP addresses, local Windows user-folder paths). Use **Sam** in sample or test text, not a real name.
- Do not advise a KernelSU soft reboot. It can drop the home screen if Galaxy Labs "Full folders" is on. Prefer a full restart; the user then reloads Dirty Frag and Vector.
- Changes on a rooted device are at the user's risk. Do not install to a phone, or change anything on one, unless the user clearly asked for that. When installing over ADB, always use `adb install --no-incremental -r` (never plain `adb install -r`): default ADB incremental installs mount the APK on `incremental-fs` (IncFS), which Vector's daemon cannot see from its isolated mount namespace.

## GitHub sync

After making requested project changes, test them, commit the relevant source and documentation, push to the project’s GitHub repository and verify the remote commit. Keep unrelated local work private. Publishing a release or uploading an APK is a separate action.

## Pull requests

- Keep PRs small and focused.
- Run `./test.sh` and `./gradlew :app:assembleDebug` and make sure all unit checks and builds pass; add checks for new logic.
- If behaviour changes, update the README changelog (and the README itself when needed).
- In the PR, say what changed and which phone and One UI build you tested on.
