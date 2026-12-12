# Features Unlocker

Formerly *One UI 10 Spoofer and Proactive Smart Suggestions*. An Xposed/Vector module for rooted Samsung phones that makes chosen apps see a newer One UI version and Samsung AI version, enables native Samsung Headline pills in System UI, includes a built-in Spoof Check screen, automatic Yes/No app and System UI restarts, an opt-in bug and installed APK report collector, a manual GitHub Releases OTA update checker, and optional on-device Gemma 4 reply suggestions.

- Package: `uk.localresearch.oneuimodule2` (app label and launcher name: "Features Unlocker"; package ID is unchanged so v2.x installs upgrade cleanly in place)
- Current version: 3.2 (versionCode 25)
- Download: see the [Releases](../../releases) page for the signed APK and its SHA-256
- Licence: [Apache 2.0](LICENSE)

**Use at your own risk.** This is a personal test module, not an official or supported tool, and it is not affiliated with Samsung or Google.

### What's new in 3.2

- **Bixby 5.0.10.86 & Galaxy A-Series `AWESOME_INTELLIGENCE` `getInt()` Fix**: Intercepts `SemFloatingFeature.getInt("SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE")` returning `0` across all four Galaxy AI suites so Galaxy A-series Awesome Intelligence integers no longer leak into Bixby, Health, Now Suite, or Call/Video AI.
- **Live Ask Bixby 3-Gate Diagnostics**: Adds an `[Ask Bixby 3-Gate Diagnostics]` section to **Bug & APK Report** (zero `su`, zero extra permissions) showing AI version readiness, Bixby install tier (`system/priv-app` vs `user /data/app`), `LaunchBixbyProvider` / `SettingsPublicProvider` status, SmartCapture/Bixby signature match, and `LAUNCH_BIXBY_VOICE` + `READ_PUBLIC_SETTINGS` grants. When tapping **Include root crash logs (su)**, also runs live `getVersion` and `bixby_provision_completed` probes and captures `BixbyUtils` / `LaunchBixbyProvider` logs.
- **Galaxy A-Series `sep_lite` / `sep_lite_new` Auto-Detection & Scope Completeness**: Detects `sep_lite` / `sep_lite_new` ROMs, warns when the Live AI XML Patcher is not yet active, automatically enables the `sep_basic` boost in 1-tap Auto-Setup on `sep_lite` phones, adds `com.samsung.android.rubin.app`, `com.samsung.android.callassistant`, and `com.samsung.android.incallui` to the Scope Checklist, and updates AI Select & Live XML Patcher UI labels (27 safe Galaxy AI tags, live XML status, and Bixby install tier).

### Samsung apps checked on 12 Dec 2026

The module does not keep a versionCode allowlist. Spoof hooks attach to framework classes (`Build`, `SystemProperties`, `SemFloatingFeature` / `FloatingFeature`), not to classes inside these apps, so a Samsung app update cannot remove the hooked methods. Newer version names are accepted. A version string that does not parse is treated as below a minimum gate (Ask Bixby stays off) and does not crash Settings.

| Package | Installed | How the module treats it |
| --- | --- | --- |
| Samsung Account `com.osp.app.signin` 15.8.01.1 | was 15.8.00.27 | Hard-blocked. Never hooked. |
| Samsung Contacts `com.samsung.android.app.contacts` 16.4.50.3 | was 16.4.00.50 | Not in a preset. Call-back suggestions use `ACTION_DIAL`, not this package. |
| Samsung Phone `com.samsung.android.dialer` 16.4.50.3 | was 16.4.00.50 | Not in a preset. Call Assist stays on `telephonyui`, `callassistant`, and `incallui`. |
| Samsung Notes `com.samsung.android.app.notes` 4.4.51.5 | was 4.4.49.78 | Samsung apps preset (off by default). One UI / SEP spoof still applies when that preset is on. |
| Galaxy Enhance-X `com.samsung.android.imageenhancer` 17.5.00.21 | was 17.5.00.12 | Not hooked. Photo Assist stays on Gallery, Photo Editor, Remaster, Sketchbook, Visual Cloud Core, and AI Core. |
| SmartThings `com.samsung.android.oneconnect` 1.8.55.25 | was 1.8.55.6 | Not hooked. |
| Samsung Studio `com.sec.android.app.vepreload` 7.6.00.47 | was 7.6.00.44 | Call / Browsing / Video AI preset. AI-safe (One UI / SEP spoof skipped). Video clipping flag unchanged. |
| Samsung Health `com.sec.android.app.shealth` 7.2.0.061 | — | Health Assist. AI-safe. Still above the 6.30 companion minimum. `AWESOME_INTELLIGENCE` `getInt()` still returns 0. |
| Expert RAW `com.samsung.android.app.galaxyraw` 6.0.04.1 | 6.0.04.4 was not kept | Not hooked unless "any other app I scope" is on. Leave it out of the Vector scope. Model spoof is off by default; Camera is still the only package that skips model spoof. |

Unchanged and still covered: Calendar 12.8.05.36, Clock 12.6.50.51, Samsung Internet 31.0.2.58, Voice Recorder 21.5.96.15, Smart Suggestions 7.4.02.9, Bixby 5.0.20.6 (above 5.0.10.86). Camera Assistant is only force-stopped by the torch helper. The exact 12 Dec builds were not on APKMirror yet (closest published builds are Notes 4.4.49.78, Health 7.2.0.042, Studio 7.6.00.31, Phone 16.4.00.50, Account 15.8.00.27, Enhance-X 17.5.00.12, SmartThings 1.8.55.6, Expert RAW 6.0.04.1). Dex inspection of those exact APKs still needs a phone or a copy of the APK.

### What's new in 3.1

- **One UI 9.5 HD Linear-Motor Haptics Engine**: Replaced silent `CONTEXT_CLICK` touch-down feedback with a dedicated `OneUiHaptics` engine using Android HD vibration primitives (`PRIMITIVE_CLICK`, `PRIMITIVE_TICK`, `PRIMITIVE_QUICK_RISE`) and `VibrationAttributes.USAGE_TOUCH`, with clean fallbacks down to API 30. Delivers 7 distinct cues (Tap, Tick, Toggle On, Toggle Off, Confirm, Reject, and a 3-beat rising Galaxy AI pulse), keeps scrolling silent, adds a **Haptic feedback** switch (on by default, preserved in JSON backups) and a **Test haptics** showcase in Gear > Settings & Updates, and declares the normal `VIBRATE` permission so haptics work cleanly even when system Touch Interactions is off.
- **Expanded Call Assist, Live Translate, Customization Service & Video/Audio AI**: Added `com.samsung.android.callassistant`, `com.samsung.android.incallui`, and `com.samsung.android.rubin.app` to presets, scope, and AI-safe hooks; expanded `Live Galaxy AI XML Patcher` to 27 safe Galaxy AI tags (adding Audio Eraser `MULTISOURCE_SEPARATOR` and `VIDEO_CLIPPING_MODE`); and added a 1-tap **Live XML Patcher + Scope Checklist** prerequisite banner on Health Assist, Now Suite, and Call/Browsing/Video AI detail pages when the ROM lacks built-in AI XML tags.
- **Button Alignment Polish**: Fixed uneven side-by-side button heights on Scope Checklist (smart single-line `Open Vector` / `Open LSPosed` / `Open manager` label), Live Logs, and Support & Community.

### What's new in 3.0 (Major Release)

- **One-Tap Setup, Beginner Walkthrough & One-Stop Downloads**: Personalized **"What works on your phone"** readiness card, 1-tap **Auto-set up for my phone** (enables only compatible installed safe switches and never turns on Camera, Store, Settings, or unsupported Headline), a **3-step Quick Walkthrough**, an installed-only **LSPosed / Vector Scope Checklist** (with 1-tap copy), a device-tailored **Companion APK Compatibility Matrix**, and a **One-Stop Setup & Downloads** page with official links to KernelSU, Magisk, ZygiskNext, Vector, LSPosed, bundled Live Modules, and Gemma 4 E2B (zero background downloads).
- **Live Zero-Reboot Galaxy AI XML Patcher**: Built-in `floating_feature.xml` patcher that updates 25 verified Safe Galaxy AI tags (plus optional A-series / Bixby `sep_basic` boost) on a copy of your phone's own `/system/etc/floating_feature.xml` and bind-mounts it live with **zero reboot** (safe for DirtyFrag and temporary root), unlocking **Settings > Galaxy AI** without hooking Android Settings. Also supports persistent KernelSU/Magisk boot module install, live unmount/removal, and standalone zip export (`GalaxyAI-FloatingFeature-Fix-v3.0.zip`).
- **Expanded Galaxy AI Suites & Dimmed Unsupported Features**: Adds **Health Assist** (Samsung Health), **Now Brief, Now Nudge & Ambient Wallpaper** (Smart Suggestions & Dressroom), **Call, Browsing, Interpreter & Video AI**, **Samsung Core Services (SCS)**, **Bixby Voice Wakeup**, **Creative Studio (Sketchbook)**, **Photo Remaster**, and the **Ask Bixby A-series fix** (`COMMON_SUPPORT_BIXBY`). Unsupported features on your ROM are cleanly dimmed with a plain-English reason and an opt-in **Manual override (advanced)** inside their detail screens. Accurate Port ROM detection catches spoofed Android/One UI labels on older SDKs.
- **5-Part System UI ANR, Keyboard, Screenshot & Gemma Stability Overhaul**:
  1. **Zero System UI hooks by default for Smart Replies**: Proactive Smart Replies now uses safe standalone cards by default (`sysui_inline_replies` OFF) and installs zero System UI hooks unless explicitly opted in. Removed `FLAG_RECEIVER_FOREGROUND`, moved System UI broadcast handling onto a dedicated daemon `HandlerThread`, removed recycled-row `OnLayoutChangeListener` leaks, moved sparkle decoding off the UI thread (`inSampleSize = 4`, max 6 frames), coalesced invalidations, and capped the state map to 24 entries.
  2. **Gemma 4 RAM & Freeze Protection**: Added a 2.2 GB free-RAM gate before loading Gemma, cut idle unload from 5 minutes to 60 seconds, added a 2-failure 15-minute rules-only circuit breaker, added **Auto (GPU -> CPU fallback) / CPU Safe Mode / GPU** hardware selector chips with automatic GPU demotion on timeout/error, removed eager charging warmup, and released memory earlier on `TRIM_MEMORY_UI_HIDDEN`.
  3. **Samsung Keyboard (`Honeyboard`) Freeze Fix**: Stopped forcing `FF_GENAI_OFFLINE_LLM` and `FF_GENAI_FOUNDATION_MODEL=3B` inside Samsung Keyboard so devices without local Gauss/AICore keep smooth cloud Writing Assist without keyboard freezes.
  4. **Screenshot (`SmartCapture`) Protection on Android 15/16 & Port ROMs**: Added SDK-aware version-spoof protection so `com.samsung.android.app.smartcapture` stays in AI-safe mode on `SDK < 37` while keeping Ask Bixby and AI `20271` active.
  5. **Subprocess & Thread Hardening**: Bounded `su` and `logcat` subprocess timeouts with forced cleanup, daemon worker pools, and lifecycle-safe double-tap guards.
- **One UI 9.5 Visual & Usability Upgrade**: New Nano Banana 3D brand icon & hero emblem, 180 ms smooth page transitions & tactile press haptics (Reduce-Motion safe), focus-safe **Apps** tab live search & `All / Installed / Enabled` filter chips, **Live Interactive Hook Log Viewer** (with opt-in root logs), **JSON Settings Backup & Restore**, per-feature Quick Actions (Galaxy AI settings, companion app shortcut, per-feature restart), scroll position preservation, and a tasteful **Support & Community** section.

## What it does

1. **Version spoofing.** For apps you scope in Vector, it reports One UI 10 instead of One UI 9.5: `ro.build.version.oneui` 90500 becomes 100000, and SEP / `SEM_PLATFORM_INT` 180500 becomes 190000. It also answers One UI feature checks and `getprop` queries for those values, and spoofs Samsung AI floating features via `SemFloatingFeature` / `FloatingFeature` (`SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION` -> `20271`, `SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI` -> `false`, matching Galaxy Labs, on by default and editable in settings). Only the ticked apps see the change. The system itself is never changed.
2. **Optional model and identity spoof (off by default).** When switched on, it reports the model as SM-S958B (Galaxy S27 Ultra) across `Build.MODEL`, `ro.product.*.model` (including `system_dlkm`, `vendor_dlkm`, `ro.boot.em.model`, and `ro.product.model_for_attestation`), marketing name properties and Samsung `device_name` settings, plus optional device codename and `Build.PRODUCT`. Leave this off unless you need it.
3. **Presets.** Test app, AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`, on by default), Writing Assist (`com.samsung.android.honeyboard`, `com.samsung.android.intellivoiceservice`, opt-in), Transcript Assist (`com.sec.android.app.voicenote`, opt-in), Bixby Agent (`com.samsung.android.bixby.agent`, opt-in A-series `sep_basic` & AI Agent flags), Photo Assist & Photo Editor (`com.sec.android.mimage.photoretouching`, `com.samsung.android.visual.cloudcore`, `com.samsung.android.aicore`, opt-in), Good Lock and its modules, Samsung apps (Tips, Notes, Members, Gallery, SoundAlive), and Clock and Weather (on by default). Writing Assist, Transcript Assist, Bixby, Photo Editor, Visual Cloud Core, and AI Core run in **early-One-UI AI-safe mode**, which automatically skips One UI / SEP version spoofing to reduce framework compatibility risks on older builds; this does not guarantee that every feature or app is crash-free. Samsung Camera (`com.sec.android.app.camera`) is a separate experimental opt-in preset (off by default, with model/device spoofing skipped inside Camera). Galaxy Store and Settings presets exist but are off, and should stay off.
4. **Optional Gemma suggestions.** Gemma 4 E2B runs on the phone through LiteRT-LM (GPU first, CPU fallback) and writes up to three short reply suggestions for chat notifications. With System UI in scope, they appear in Samsung's own Highlights smart-reply pills. Spoofing, notifications, and Gemma suggestions remain 100% on-device with no background network calls, no account, and no analytics; `android.permission.INTERNET` is used strictly when you manually tap **Check for updates (GitHub OTA)** to query GitHub Releases. Nothing is sent without you tapping a suggestion.
5. **All-in-one Spoof Check, Galaxy AI Edge Glow, Auto-Restart Prompt & Diagnostics.** Features Unlocker includes a Samsung One UI 9 interface with Features and Apps tabs, a Galaxy AI screen-edge aurora glow when opening the app, saving switches, or applying resets, a clear real ROM vs spoofed AI display in Settings & Updates, a built-in **Spoof Check** screen (`:spoofcheck` process), built-in live zero-reboot **Torch Fix v2.1**, automatic Yes/No force-stops via root (`su`), an opt-in **Collect bug & APK report** tool (review before sharing), and a manual **Check for updates (GitHub OTA)** button.

## What it does not do

Spoofing only changes what the ticked apps read. It does not install One UI 10 and does not unlock features that need newer APKs or newer system code. For example, spoofing AI version `20271` unlocks version-gated settings switches such as Audio Eraser's "Show as Now nudge" in SoundAlive, while live auto-nudging during playback still needs Samsung's `com.samsung.android.audioaiservice` APK if your firmware build does not include it. An app that checks the version will be told 10.0, but if the feature itself is not in your build it will still not work.

A separate KernelSU module that can restore the flashlight is in [extras/torch-fix](extras/torch-fix/). It is not part of this APK.

## Requirements

- A rooted Samsung phone on One UI 9.x (Android 17). Minimum Android is 11 (API 30), but the module was built and tested for One UI 9.5.
- 64-bit ARM (arm64-v8a) only.
- KernelSU or Magisk, with ZygiskNext (or another Zygisk provider).
- Vector or LSPosed (Zygisk version).
- For Gemma suggestions: about 2.6 GB free for the model file, plus room for the copy the app makes (see below).

## Install

1. Download `oneuimodule2-v3.2.apk` from the [Releases](../../releases) page. Check it against the SHA-256 listed there.
2. Copy it to the phone and tap it to install, or run `adb install --no-incremental -r oneuimodule2-v3.2.apk`. Allow installs from your file manager if asked. Always include `--no-incremental` when installing over ADB: default ADB incremental installs mount the APK on `incremental-fs` (IncFS), which Vector's daemon cannot see from its isolated mount namespace ("the framework could not find its APK to load").
3. Open **LSPosed** (or **Vector**) > **Modules** and switch on **Features Unlocker**.

If you would rather build it yourself, see [BUILD.md](BUILD.md). A build signed with your own key will not install over the official release without uninstalling the official one first.

## Choose the scope

Still in Vector, tap the module and tick the apps it may act on. Vector's scope list and the module's own preset ticks should match (the module's settings screen lists the packages for each preset).

Recommended scope:
- The One UI test or check app (`uk.localresearch.oneuicheck`, source in [extras/oneui-check](extras/oneui-check/), signed `One-UI-version-check-v2.0.apk` on the [Releases](../../releases) page).
- AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`) is on by default in the module and unlocks the Ask Bixby top pill, the My Collection bottom button (when Bixby and My Collection onboarding are completed), and the top Edit button via the `20271` AI version spoof.
- Good Lock and its modules (`com.samsung.android.goodlock`, `qstuner`, `app.homestar`, `multistar`, `systemui.lockstar`)
- Samsung Notes (`com.samsung.android.app.notes`)
- Gallery (`com.sec.android.gallery3d`) and SoundAlive (`com.sec.android.app.soundalive`)
- Clock and Weather (`com.sec.android.app.clockpackage`, `com.sec.android.daemonapp`) are on by default in the module. Samsung Camera (`com.sec.android.app.camera`) is off by default in a separate experimental preset because spoofing One UI 10 or AI 20271 inside Camera can crash on non-S26 devices and older One UI builds.

Optional: **System UI** (`com.android.systemui`). Tick it if you want native **Samsung Headline** status bar live-activity pills (via `persist.debug.sysui.headline=true` and AI version `20271` inside System UI only, without running terminal `setprop`) and/or Gemma suggestions inside notifications. The version and model spoof never runs in System UI.

Do **not** spoof Galaxy Store or Settings. Settings can crash, and Galaxy Store may then offer apps that will not run. Samsung Account, Pay, Wallet, Knox, Find My Mobile and Google Play services are always blocked by the module, even if scoped.

Open the module's own screen (the launcher icon) after enabling it in Vector. It should say "Settings sharing: OK". If it says "NOT available", enable the module in Vector and reopen the screen. Then tick the presets you want and tap **Save**.

Testing with a third-party checker such as DevCheck:
- DevCheck is not in a preset, so tick DevCheck in Vector/LSPosed scope AND tick **Allow any other app I scope in Vector** in the module's settings (plus **Spoof model as a Galaxy S27** if you want SM-S958B / Galaxy S27 Ultra). Tap **Save**, then force stop DevCheck and reopen it.
- Check DevCheck's **System** tab for One UI version and model. DevCheck's Dashboard tab reads hardware/SoC details, not the One UI version.

## Restart the scoped apps

After changing anything, force stop each ticked app (Settings > Apps > the app > Force stop) and open it again. For a quick check, the module logs `[OneUI10Spoof] <package>: ACTIVE ...` in Vector's logs.

If you ticked System UI, restart System UI once. From a root shell this is `killall com.android.systemui`. This restarts the interface, not the phone. It can interrupt wireless debugging. If Samsung Headline pills do not appear, check Good Lock > QuickStar to ensure ongoing indicator chips are not hidden, and make sure the source app has Live updates / promoted notifications allowed.

## Set up Gemma suggestions (optional)

1. Download `gemma-4-E2B-it.litertlm` (about 2.6 GB) from the litert-community page on Hugging Face: https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm (open "Files and versions"). The model is not part of this repository. Its listed licence is Apache 2.0. Use that exact file, not the other variants.
2. Put it in `/sdcard/Download/` (the phone's Downloads folder).
3. Open the module's screen > **Proactive suggestion settings**.
4. Switch on **Enable proactive suggestions**, then tap **Open notification access settings** and allow it for the module. Tap **Allow suggestion notifications** too.
5. Tap **Import Gemma .litertlm model from storage** and pick the file from Downloads. The app copies it into its own storage. After that you can delete the copy in Downloads. Files over about 5 GB are refused.
6. Tick the apps whose notifications may be read, then tap **Save suggestion settings**.
7. Tap **Test Gemma**. The first load can take 10 to 60 seconds. If Gemma fails or takes over 8 seconds, simple rules are used instead.
8. By default, suggestions appear as safe **standalone cards** with zero System UI hooks. If you want in-notification Galaxy AI pills, turn on **Show replies inside the notification (System UI hook)** in Proactive Smart Replies, tick System UI in Vector/LSPosed, and restart System UI once. Use **CPU Safe Mode** if your phone's GPU driver struggles with Gemma 4.

Suggestions only appear for real conversations. You can turn them off at any time with the same switch, or by removing the notification access.

## Battery

Gemma suggestions run in the background, so set the app to **Unrestricted**: Settings > Apps > Suggestions > Battery > Unrestricted. Without it, Android may stop the listener and suggestions will go quiet. You can also limit use with quiet hours, a per-hour cap and "only while charging" in the suggestion settings.

## Caveats

- **Use at your own risk.** Always keep a way to undo it (see Uninstall).
- **Tested on a Galaxy S26 Ultra on One UI 9.5 Beta 1 and Beta 2.** Other devices and One UI builds may differ. Always restart System UI once after updating the APK so System UI loads the new hook code.
- **Avoid a KernelSU soft reboot while Galaxy Labs "Full folders" is on.** Turn that off first.
- Spoofing does not unlock features that need newer APKs.
- Do not spoof Galaxy Store or Settings.
- Model spoofing can upset Samsung Account, Galaxy Store, Wearable, Pay and warranty checks. Keep it off, or limit it to the test app and Good Lock.
- The official release is signed with the maintainer's key. Updates only install over a build if they are signed with the same key, so a build you sign yourself needs the official one uninstalled first. Uninstalling clears the module's settings.

## Uninstall

1. In Vector, untick the module (or untick System UI and the other scoped apps).
2. Force stop each scoped app. If System UI was ticked, restart System UI.
3. Remove the notification access grant if you gave it.
4. Uninstall the app: Settings > Apps > Features Unlocker > Uninstall, or `adb uninstall uk.localresearch.oneuimodule2`.
5. Delete any copy of the Gemma model you no longer want.

The module does not modify any system files, so removing it returns everything to normal.

## Optional flashlight / torch fix

Version 2.17 includes a built-in **Camera Assistant Torch Fix** manager right inside the app (`Camera Assistant Torch Fix` card). It checks your phone's `/system/cameradata/camera-feature.xml` read-only (no surprise root prompt on launch) and lets you **apply or remove the bind-mount live with zero reboot** in the global mount namespace, keeping DirtyFrag and temporary root intact. Permanent-root users can also install the persistent KernelSU/Magisk boot module or save the zip to flash manually. The standalone source and zip remain in [extras/torch-fix](extras/torch-fix/).

## Galaxy Phone & One UI Compatibility

Requires an unlocked bootloader, `arm64-v8a` CPU, Android 11+ (SDK 30+), KernelSU or Magisk, Zygisk, and a maintained LSPosed fork (such as JingMatrix LSPosed) or Vector.

| Device & One UI | Core Spoof & AI 20271 | Ask Bixby (AI Select) | My Collections | Samsung Headline | Gemma 4 Replies |
| --- | --- | --- | --- | --- | --- |
| Galaxy S26 series (One UI 9.5 Beta, Android 17) | Works | Works | Works with Samsung Memory APK + Memory Gemini | Works | Works |
| Galaxy S26, S25, S24, S23, Z Fold/Flip (One UI 9.0, Android 16) | Works | Needs Capture 6.3.50 + Bixby 5.0.10.86 (note: S26U Capture 6.3.50 can crash Screen Recorder on One UI 9.0) | Needs Android 17 (SDK 37) | Needs One UI 9.5 System UI | Works (8 GB+ RAM) |
| Galaxy S25, S24, S23, Fold/Flip, A-series (One UI 8 / 8.5 / 7.0) | Works | Capture 6.3.50 meets minSdk 35 (ROM quirks / Screen Recorder crash possible) | Needs Android 17 | Needs One UI 9.5 | Works (8 GB+ RAM) / rules fallback |
| Galaxy S23, S22, S21 (One UI 6.1, Android 14) | Works | Unavailable (Capture 6.3.50 requires Android 15 / SDK 35) | Needs Android 17 | Needs One UI 9.5 | Rules fallback / Gemma if 8 GB+ RAM |

## Changelog

- **3.0 (code 23)**: Major usability, Galaxy AI coverage, and System UI stability release. Added 1-tap **Auto-set up for my phone**, **3-step Quick Walkthrough**, **One-Stop Setup & Downloads**, installed-only **Scope Checklist**, **Companion APK Compatibility Matrix**, dimmed unsupported rows with opt-in **Manual override (advanced)**, accurate **Port ROM mismatch detection**, built-in **Live Zero-Reboot Galaxy AI XML Patcher** (25 safe AI tags + optional `sep_basic` boost), **Health Assist**, **Now Brief / Now Nudge / Ambient Wallpaper**, **Call / Browsing / Interpreter / Video AI**, **Samsung Core Services (SCS)**, **Bixby Voice Wakeup**, **Creative Studio (Sketchbook)**, **Photo Remaster**, **Ask Bixby A-series fix**, focus-safe **Apps** live search & filters, **Live Hook Log Viewer**, **JSON settings backup & restore**, new Nano Banana 3D brand visuals, smooth One UI 9.5 animations & tactile haptics, and a **Support & Community** section. Fixed reported System UI ANRs, frozen Samsung Keyboard (`Honeyboard`), broken screenshots (`SmartCapture` on Android 15/16 / Port ROMs), and Gemma 4 RAM/GPU stalls via default-OFF opt-in System UI inline replies, non-foreground broadcast handling on a daemon `HandlerThread`, async sparkle preloading, 2.2 GB RAM gate, 60 s idle release, 2-failure 15-min circuit breaker, Auto/CPU/GPU selector, cloud-safe Honeyboard flags, and bounded subprocess timeouts. Expanded JVM unit suite to **269 passing checks**.
- **2.20 (code 22)**: Enhanced Bug & APK Diagnostic Report logging both `COMMON_CONFIG_AI_VERSION` and `FRAMEWORK_CONFIG_AI_VERSION`, Writing/Transcript/Bixby and Photo Assist switch states, system-property Android release/SDK values, missing vs failed package lookup distinction, and clearer scope/log caveats.
- **2.19 (code 21)**: Added Writing Assist, Transcript Assist & Bixby A-series AI-safe floating-feature flags, Photo Assist & Object Eraser (`Visual Cloud Core` & `AI Core`), earliest One UI 3.1+ (`minSdk 30`) AI-safe version-spoof protection, Galaxy AI screen-edge aurora glow on open/save/apply, and clear Real ROM vs Spoofed AI status display (207 JVM checks).
- **2.18 (code 20)**: Replaced the top `Available / Unavailable` tabs with **Features** and **Apps** tabs so both tabs are always full and useful on every phone. **Features** shows every unlock card directly with quiet inline status hints (never hiding features in a second tab), while **Apps** puts safe app presets, experimental Camera, risky options, the permanent safety blocklist, and the Galaxy Phone & One UI Compatibility guide one tap away without an extra sub-page.
- **2.17 (code 19)**: Complete Samsung One UI 9 Galaxy Labs inspired redesign with automatic Light and Dark AMOLED themes, 26dp Focus Blocks, Samsung squircle category icons, a new soft-3D One UI 9.5 adaptive launcher icon, the extracted 45-frame One UI 9.5 Galaxy AI sparkle animation (`sparkle_anim`), and an ocean-wave AGSL aurora border on active AI cards. Switches now auto-save immediately with a floating Samsung blue **Apply & restart** bar whenever a restart is needed. Fixed System UI flashing/crash loops reported on v2.15/v2.16 by making **Samsung Headline** opt-in (off by default under a fresh preference key), removing premature `StatusBarHeadline` static initialization, and adding an automatic **System UI crash-loop circuit breaker** (`SysUiCrashGuard`) that auto-pauses Headline if System UI restarts 3 times within 30 seconds. Added a built-in **Camera Assistant Torch Fix v2.1** manager that applies and removes the bind-mount **live with zero reboot** (keeping DirtyFrag and temporary root intact), plus optional persistent boot module install and Save zip export. Added an optional **Galaxy AI Object Eraser** toggle (spoofing Samsung's `SEC_FLOATING_FEATURE_GENAI_SUPPORT_OBJECT_ERASER` and companion eraser flags in Gallery and Photo Editor) plus a Photo Editor preset. Added live device-aware **Available / Unavailable** tabs, an in-app Phone & One UI Compatibility Matrix, and updated copy for both **LSPosed** and **Vector**. Added 17 new JVM unit tests (194 total).
- **2.16 (code 18)**: Renamed app and launcher display name to **Features Unlocker** (keeping package ID `uk.localresearch.oneuimodule2` for seamless in-place upgrades). Fixed Samsung Camera crashes on non-S26 devices and older One UI builds by moving `com.sec.android.app.camera` out of default `xposed_scope` and into a separate opt-in **Samsung Camera (experimental)** preset (off by default, with model/device spoofing skipped inside Camera for hardware safety). Added an all-in-one built-in **Spoof Check** screen (`SpoofTestActivity` in the isolated `:spoofcheck` process) so no separate test APK is required, plus `uk.localresearch.oneuimodule2` in default `xposed_scope`. Added an automatic **Yes / No** restart prompt after saving changes (plus an **Apply & restart scoped apps now** button) that force-stops affected scoped apps and restarts System UI via root (`su`) when confirmed, without ever doing a soft reboot. Added an opt-in **Collect bug & APK report** tool that inventories installed target Samsung/module APK versions and sanitized module logs with a full preview before Copy, Share, or GitHub Issue. Added a manual on-demand **Check for updates (GitHub OTA)** button and direct latest-release links (`android.permission.INTERNET` is used strictly on user tap to query GitHub Releases; spoofing, notifications, and Gemma remain 100% on-device). Added 28 new JVM unit tests (177 total).
- **2.15 (code 17)**: Added a native **Enable Samsung Headline in System UI** toggle (on by default). When System UI is ticked in Vector, the module hooks `persist.debug.sysui.headline=true`, `persist.debug.block_headlin_bixby_automation_effect=false`, and `SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION=20271` (plus `StatusBarHeadline`) inside `com.android.systemui` only—turning on Samsung's Headline status bar pills and 20271/Bixby visuals without root `setprop` commands or spoofing One UI version or device model in System UI. Added live Headline property display in Settings and 12 new JVM unit tests (149 total).
- **2.14 (code 16)**: Added AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`) as a dedicated default-on preset and default `xposed_scope` entry so the `20271` Samsung AI spoof unlocks Ask Bixby, My Collection, and the top Edit button inside AI Select without enabling "Allow any other app I scope in Vector" (once Bixby and My Collection onboarding are complete).
- **2.13 (code 15)**: Added built-in Samsung AI floating-feature spoofing (`SemFloatingFeature` / `FloatingFeature`: `SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION` -> `20271` and `SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI` -> `false`, on by default and editable in settings). Added `com.sec.android.app.soundalive` to the Samsung apps preset to expose `20271`-gated Audio Eraser settings UI. Added offline-safe browser buttons (`Intent.ACTION_VIEW`, no `INTERNET` permission) for the GitHub setup guide and Hugging Face Gemma 4 E2B download page.
- **2.12 (code 14)**: Fixed One UI 9.5 Beta 2 Highlights pill alignment by targeting `InflatedSmartReplyViewHolder.smartReplyView` after window attachment, unclipping `SmartReplyView` and its ancestors up to the row, aligning all three pills' rounded start edges cleanly with the message text column, and slightly tightening sparkle start padding. Fixed the native `GemmaRuntime` `Conversation.close` race crash by serialising all LiteRT-LM engine and conversation lifecycle operations on one dedicated thread with a deferred-release close guard and no JNI thread interruption on timeout. Added current-time awareness to the reply prompt so replies respect travel and prep times. Expanded optional device identity spoofing to cover `system_dlkm`/`vendor_dlkm` model properties, `ro.boot.em.model`, `ro.product.model_for_attestation`, optional `Build.PRODUCT`, marketing name properties, and Samsung `Settings` `device_name`, plus 3-argument `getprop` calls. Updated version strings and System UI log wording.
- **2.11 (code 13)**: Interim build attempting multi-pill LCA container lookup and parent unclipping for Beta 2 reply pills (superseded by 2.12 post-attach `SmartReplyView` fix).
- **2.10 (code 12)**: Initial smart-reply pill horizontal alignment experiment for Beta 2 Highlights cards.
- **2.9 (code 11)**: Calendar, reminder and alarm notifications no longer get a suggestion card, because the source app already shows the event. The exceptions are an event that names a person (up to two message actions) and a nearby event with a location (Navigate). "Add to calendar" is never offered for something that already comes from a calendar. Identical suggestion cards are now shown once instead of repeating.
- **2.8 (code 10)**: Suggestions only for real conversations. Skip reasons are logged. System UI hook is guarded so it only runs inside System UI.
- **2.7 (code 9)**: Brief-style sheet in blue and teal, animated sparkle stars, shimmer while thinking.
- **2.6 (code 8)**: Fixed sending a reply. In-notification suggestions in Samsung's smart-reply pills via System UI. New icon and card layout.
- **2.5 (code 7)**: Gemma writes three short chat replies. Tap to send through the source app's own reply. Galaxy AI-style sparkle.
- **2.4 (code 6)**: Real on-device Gemma 4 through LiteRT-LM, GPU first with CPU fallback.
- **2.3 (code 5)**: Optional local suggestions from notifications (off by default).
- **2.2**: Camera, Clock and Weather added to the default scope.
- **2.1**: LockStar preset.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and [BUILD.md](BUILD.md). If you are an AI coding agent, start with [AGENTS.md](AGENTS.md). Third-party licences are in [licences/](licences/).
