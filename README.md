# Features Unlocker

Formerly *One UI 10 Spoofer and Proactive Smart Suggestions*. An Xposed/Vector module for rooted Samsung phones that makes chosen apps see a newer One UI version and Samsung AI version, enables native Samsung Headline pills in System UI, includes a built-in Spoof Check screen, automatic Yes/No app and System UI restarts, an opt-in bug and installed APK report collector, a manual GitHub Releases OTA update checker, and optional on-device Gemma 4 reply suggestions.

- Package: `uk.localresearch.oneuimodule2` (app label and launcher name: "Features Unlocker"; package ID is unchanged so v2.x installs upgrade cleanly in place)
- Current version: 2.20 (versionCode 22)
- Download: see the [Releases](../../releases) page for the signed APK and its SHA-256
- Licence: [Apache 2.0](LICENSE)

**Use at your own risk.** This is a personal test module, not an official or supported tool, and it is not affiliated with Samsung or Google.

### Diagnostic update in 2.20

The report now includes the Writing/Transcript/Bixby and Photo Assist switch states, both Samsung AI version keys, and system-property Android release and SDK values. It distinguishes a failed package lookup from a missing package and explains that the module's own activation and accessible log lines do not prove target hooks work or include target-app crash traces. A missing AI value is reported as unavailable or unset. These changes help investigate Writing Assist crashes; they do not establish or fix a crash cause on their own. Review reports and any separately collected crash logs before sharing, as sanitization cannot guarantee removal of all personal information.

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

1. Download `oneuimodule2-v2.19.apk` from the [Releases](../../releases) page. Check it against the SHA-256 listed there.
2. Copy it to the phone and tap it to install, or run `adb install -r oneuimodule2-v2.19.apk`. Allow installs from your file manager if asked.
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
8. For in-notification pills, tick System UI in Vector and restart System UI as above.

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
