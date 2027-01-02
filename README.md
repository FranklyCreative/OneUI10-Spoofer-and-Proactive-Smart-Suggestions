# OneUi Pro

Hidden Features unlocker

**Optional support** · In the Full app, open **Settings → About & Credits → [Buy Me a Coffee](https://buymeacoffee.com/frankonedigital)**. It opens in your browser. All features remain available without a tip.

Formerly *One UI 10 Spoofer and Proactive Smart Suggestions*. An Xposed/Vector module for rooted Samsung phones with a native **Samsung One UI 9 (SESL9)** interface that makes chosen apps see a newer One UI version and Samsung AI version, enables native Samsung Headline pills in System UI, includes a built-in Spoof Check screen, automatic Yes/No app and System UI restarts, an opt-in bug and installed APK report collector, optional automatic GitHub release notifications and manual update checks, and optional on-device Gemma 4 reply suggestions.

- Package: `uk.localresearch.oneuimodule2` (app label and launcher name: "OneUi Pro"; package ID is unchanged so v2.x/v3.x installs upgrade cleanly in place)
- Source version 4.9.9 (versionCode 89)
- Full follows stable GitHub releases. Preview 4.7.3 and later check for Preview prereleases separately. Older Preview versions need one manual Preview update. Each edition offers a manual check and optional daily alerts.
- Download: see the [Releases](../../releases) page for the signed APK and its SHA-256
- Licence: [Apache 2.0](LICENSE)

**Use at your own risk.** This is a personal test module, not an official or supported tool, and it is not affiliated with Samsung or Google.

### Navigation in Full 4.9.9

On a long swipe, the bottom tabs, search button and shading move together. Pause or reverse the swipe to bring them back. Power saving keeps the controls in place. The Home checklist stays open when setup or a restart is still needed.

### Call features introduced in Full 4.9.8

- **Features → Phone, Media & Health → Call features** opens the saved-settings check. Samsung Call settings opens only on a tap. The three entries show the available Android switches and whether the regular WhatsApp package appears on each list. Private or absent values stay unknown. The page neither starts audio processing nor changes a setting. The Quick panel is controlled by Samsung during the call. Scam detection additionally depends on a supported regional provider and language. A saved setting cannot confirm eligibility.
- **Features → Smart Suggestions & Proactive → Galaxy Labs features** checks the installed Content Credentials service and each app’s service permission for Camera and Voice Recorder. These checks cannot prove that a file will receive credentials. Data to use opens directly only when Samsung allows it. Otherwise the page offers the public Galaxy AI settings screen if available.
- **Galaxy Labs** remains responsible for its own options. Where the companion is present the pages list caller device checks, greetings, web automation, hearing health, powered-off alarms, destination weather, the assistant flashlight and perimenopause. Only explicit Boolean selections visible to the existing overlap reader get a status. Open Galaxy Labs to review its actual controls. OneUi Pro has its own switches for the caller check and both greetings (below). It does not duplicate the other options or grant access to restricted screens. See the [companion release notes](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases).
- **Features → Phone, Media & Health** adds three experimental switches, all off by default. **Scam detection and caller check** fills an empty `CscFeature_VoiceCall_ConfigScamDetectionSolution` with Google’s solution for a supported phone language. It leaves any value set by Samsung or the carrier alone. **Call screening greeting** and **Voicemail greeting** were matched to Samsung Phone 18.5.00.186 and do nothing if the app’s menu code differs. These switches only affect menu availability. They have not been tested in a live call and do not prove that scam detection is running.
- **Features → Camera → Auto portrait in Photo mode** is experimental and off by default. The opt-in from the [Auto portrait branch](https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/commit/d284864fff29bc85ef85cb49ca1acab270a62b60) is limited to SM-S948B on S948BXXU7ZZLF with Camera 17.5.02.1 and AI 20271. Leave it off if the system or Galaxy Labs already supplies it. To undo, switch it off and restart Camera. It does not change Portrait video or Suggest framing. Live subject detection is unverified.

### Find a feature (Full and Preview)

**[Animated installation guide](INSTALL-GUIDE.md)** · See all six steps after installation, or open **Home → Restart & Verify → Replay 6-step installation tour**. Tap the magnifying glass in the toolbar to search across **Features** and **Settings**. Choose a result to highlight its setting without changing it. **Enabled only** filters saved switches and does not prove a feature is working.

The Full edition uses three focused bottom tabs with zero duplicate overlap: **Home** (live status card, global Module hooks switch, auto-collapsing 3-step setup checklist, Download Hub, Managed Apps, Restart & Verify, and Gemini setup helper), **Features** (all switches grouped by Samsung app name, everyday options on top, technical toggles in Advanced, contextual Download or update rows, plus a single bottom **System Patches & Advanced** sub-menu), and **Settings** (a clean 5-row hub for Backup & Reset, Logs & Diagnostics, Appearance & Haptics, Updates & Privacy, and About & Credits).

- **Apps → Gallery** checks Gallery, Photo Editor, Studio and the relevant presets. **Zoom Enhancer** is off by default with a crash-risk confirmation warning because Samsung disabled it in Gallery 16.0.00.46 (forcing it crashes on timeline load with `SQLiteException: no such column: AI.zoom_enhancer`; live XML `ZOOM_2K` does not verify database compatibility). Turn it off here and tap **Restart Gallery and Photo Editor** without opening Gallery. **Recompose** (`Photo assist → Adjust → Move/Recompose`) uses AI `20271` and `3DPHOTO_GS` (no model spoof needed; restart Photo Editor after applying live XML). **Shorts region override** is opt-in and off by default. The restart action targets only Gallery and Photo Editor. Save your edits first.
- **Shorts** belongs to **Galaxy Labs → Photo Editor → Enable Shorts** (or the opt-in **Shorts region override** above). On One UI 9.5, Shorts appears in **Discover → Shorts → Create** and the 5–30 item selection bar, not the bottom Menu. The independent Gemini provider in Galaxy Labs can send images to Google when you use it. Check its costs and settings before generating anything.
- **Apps → Calls, Browser & Video** adds an opt-in **Record calls in other apps (CSC)** switch (off by default) hooking `CscFeature_VoiceCall_ConfigRecording` to `RecordingAllowedByMenu` for Phone, Call settings, In-Call UI, Call Services and Voice Recorder on AI `20271`. Consent announcements and Knox restrictions remain untouched; follow local call-recording laws.
- **Apps → Gemini Live** checks the saved Samsung Headline setting and links to Google notifications. A saved setting does not establish that Google has posted a compatible ongoing notification. Agent access also depends on Google's rollout. The same page reports Gemini Understander (`com.google.android.apps.agentunderstander`) read-only. The current Google package is a 20 KB stub (`IS_STUB_VERSION=true`) and cannot run Gemini. A later non-stub APK still needs Android SDK 37.2+, the Personal Context framework, Google server-side gates, and a Google-signed priv-app install. The opt-in **Google app model spoof** switch is off by default. When it is on, OneUi Pro can spoof `SM-S958B` for the Google app only if identity spoof is also on. One UI 10 and SEP version spoofing stay skipped for that app. Spoofing does not make the stub work. An in-app **Headline lighting preview** defaults to Off and can show Now Nudge, Now Bar, an approximation of the Google Headline glow, an in-app Guiding Light simulation, or approximate Google nudge energy dots. These previews stay inside OneUi Pro. The opt-in **Now Bar AGSL glow** switch is off by default. When it is on, Full-edition System UI draws Samsung’s extracted Now Bar shader around the lock-screen Now Bar. The opt-in **Gemini Live in Headline** switch is also off by default. When it and the Headline hook are both on, System UI is asked for `SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT`, `NotiRune.NOTI_ONGOING_GEMINI_DEMO` is forced on, and the Google Live notification (id 100, `convmode_notification_channel_id`) is treated as an exceptional ongoing activity. `mobile_control_channel_id` is reported separately and does not drive the pill. The Google app model spoof does not control the Headline pill.
- Use the **Galaxy Store** build of **Expert RAW** offered for your device. Camera profiles vary by device family even when the signature and package name match.

### OneSU and Shizuku in 4.5.0 (Full edition)

Open **Tools → Setup & verification → Setup & downloads** to check the installed manager. OneSU Samsung 3.3.1 shares the KernelSU package ID. Features Unlocker uses its app label to show OneSU and opens the installed manager so you can grant root access. Root actions still check for a working `su` grant. Persistent module installation also needs a compatible `ksud` or Magisk command.

For optional app stops, start [Shizuku](https://shizuku.rikka.app/download/) 13 or later. Review pending restarts, choose **Stop apps with Shizuku** and approve the permission prompt. Reopen the listed apps for changes to take effect. When System UI is also listed, **Stop apps only with Shizuku** leaves it pending. Failed stops can be retried. Denying permission or losing the service never switches the action to root.

The companion list checks Android requirements separately from installed versions. An older version is an advisory. Disabled apps are excluded from restart actions and scope recommendations. The scope checklist now checks each selected Edge panel individually.

Keep banking and authentication apps out of the module scope. The built-in exclusions cover specific system and payment packages, including Samsung Pay, Samsung Wallet and Google Wallet. Other apps may have their own device requirements even when no module hooks run in them. **Allow any other scoped app** is off by default.

### Permanent unlocks

**Testing alongside the current app** — Features Unlocker Preview installs separately and starts with module hooks off. Its settings and grants are independent. One UI settings changed through either app affect the same phone. Use one version at a time for hooks and restore any device changes from the version that saved the original values.

In the Full edition, open **System → Permanent unlocks** on the main Samsung profile. Opening the page reads current values without requesting root. Review each change before applying it. The app saves the first original value privately and offers a per-setting restore. Restore changes before uninstalling or clearing app data, which deletes the backups.

- **Permanent** uses authorized Shizuku to edit eight existing Android settings covering multi-window gestures, resize support, the full-screen menu, Always On Display wallpaper, vibrate icon, one-handed mode and Multi Control. Absent or non-binary keys stay disabled. Saved settings normally survive reboot without Shizuku running.
- **One-time root** writes the Headline, Bixby automation effects and wireless display properties. Enabling Bixby effects sets the block flag to false. Use **Check flags with root** if firmware hides a value. Restoring a default property writes an empty value. The separate Headline hook can override a saved value and its crash guard cannot undo a device-wide property. Restart System UI separately if needed.
- **Root required** links to the hooks and live XML patches. Hooks still depend on Vector or LSPosed. Live mounts expire at reboot unless a working root setup reapplies them.

Verification checks the stored value. A firmware update can reset it, and a saved flag alone cannot provide missing Samsung functionality. Bixby effects and the wireless display flag are experimental. Shizuku cannot write these properties from this app. The Play edition has no Shizuku dependency or permission.

### Features Unlocker 4.4.2

Unfolded and tablet windows use a Samsung SESL9 responsive drawer with icons and a rounded selection highlight. Use the menu icon to expand or collapse the labels. Compact windows retain the existing floating bottom bar.

### Features Unlocker 4.4.1

The Full edition offers **Automatic update alerts** on first launch and in **Tools → Updates & about**. Opting in schedules a daily check of the public GitHub Releases API when connected. GitHub receives normal request metadata such as your IP address. No personal content, settings or credentials are sent. Android can defer checks to conserve battery. Tap an alert to review a stable release and choose whether to install it. Turning alerts off cancels the job. The Play edition has no GitHub alert service.

### Features Unlocker 4.4.0

Home now offers automatic setup with a confirmation step and direct access to the guide. Tools groups actions by task and includes search. Wider windows gain adaptive spacing and side navigation from 840dp. System includes Edge panel controls. The optional Galaxy AI XML patch adds the Stella support flag. Device and service requirements still apply.

### Features Unlocker 4.3.1

- **One UI 9.5 SESL9 Redesign & Frosted Glass UI**: Unified all Home, Galaxy AI, System, Tools, diagnostics, checklist, companion matrix, logs, and Smart Replies screens on Samsung SESL9 with adaptive Home readiness states, contextual collapsing toolbars, dynamic contrast checks, refined `AiEdgeGlowOverlay` choreography, and subtle frosted glass on popup menus, dialogs, bottom sheets, pending-restart bar, and the floating bottom navigation pill.
- **Concept C Flat One UI 9.5 Adaptive Icon**: Updated the app launcher (`ic_launcher`, including monochrome themed-icon layer) and Home emblem to a flat geometric unlocked padlock with subtle shading and Samsung One UI 9.5 palette harmony.
- **Samsung APK compatibility and Gallery Live Wallpapers**. Use the companion list to check installed versions and app availability. Check the device model separately for camera apps.
- **My Collections AI Bridge**: Added a dedicated Full-edition `Galaxy AI → AI connections → My Collections AI` screen supporting Gemini, OpenAI, Claude, and custom OpenAI-compatible endpoints backed by Android Keystore credential storage and Galaxy Labs / external module overlap checks.

### Features Unlocker 4.1.1

Now Suite → More Now brief options adds separate experiments for Audio brief, weather in the 4×2 widget and scrolling to a selected card. All three default to off. Under **Apps → Samsung Health**, choose **Open Mood summary**, **Check in** or **Samsung Health settings**. If Samsung keeps the destination private or immediately returns, OneUi Pro shows the manual steps. In Samsung Health, choose More options → Settings → Health assist → Mood analysis on supported builds. The page can appear even when the on-device service is unavailable.

### Features Unlocker 4.1

- In Galaxy AI → Now Brief, Now Nudge & Ambient, enable **PAC Daily Brief** for Smart Suggestions 7.4.02.9. This only changes the feature check. PAC must still supply the brief.
- In Galaxy AI → Writing & Transcript Assist, enable **Scheduled recording** for Voice Recorder 21.5.96.15 on One UI 9.5 or later. The scheduling check is also used by Samsung’s backup logic. Permissions and recording controls stay with Voice Recorder.
- Settings and Galaxy Store remain excluded even when the broad scope option is selected.
- Both switches default to off. Enable the master, suite, app preset and matching Vector scope, then restart the target app. Avoid enabling duplicate Galaxy Labs hooks. On incompatible versions a missing method is skipped.
- **Memory AI settings** opens the separate app. Scope Memory AI to My Collection, choose one provider, then use its connection test. ChatGPT plan limits apply and the external provider can process future captures. Features Unlocker never handles its login or tokens.
- For offline text, import Gemma 4 E2B under System → Proactive Smart Replies → Gemma 4. Now Suite can summarise a short note. Health Assist can label the tone of a note (80–900 characters). Both run manually inside Features Unlocker with no saving or cloud fallback. Neither reads Samsung app content. These labels are separate from Samsung Health and provide no medical assessment.
- Scoped Health Assist and Weather processes log the first observed mood availability and PDE boolean respectively. These diagnostics leave Samsung's return values intact.

### What's new in 4.0 (Major SESL9 One UI 9 Rebuild)

- **Complete Native Samsung One UI 9 (SESL9) UI Rebuild**: Rebuilt every screen from the ground up on `tribalfs/sesl-androidx`, `tribalfs/sesl-material-components-android` (SESL9), and `io.github.oneuiproject:icons` (official Samsung One UI `@drawable/ic_oui_*` icons) with native One UI 9 Color Palette (`theming-meta` / `meta_998_sesl_app.xml`), automatic DayNight Light & OLED Dark theming, collapsing `AppBarLayout` + `CollapsingToolbarLayout` large headers, authentic `SeslSwitchBar` master toggles, floating `BottomNavigationView` tabs (`Home`, `Galaxy AI`, `System`, `Tools`), 26dp One UI Focus Block cards, dynamic Android 12+ accent stadium pill buttons, grouped One UI 9 `PreferenceFragmentCompat` rounded cards, and dedicated Samsung Settings sub-pages with native SESL9 fragment transitions across `SettingsActivity`, `SuggestionsSettingsActivity`, `SpoofTestActivity`, and `SuggestionSheetActivity`.
- **Anti-Clutter Modular Settings Architecture**: Replaced long stacked single-page lists with calm grouped cards and dedicated Back-navigable sub-pages — including dedicated sub-screens inside Proactive Smart Replies for **Gemma 4 on-device model** (status, SAF `.litertlm` import, download link, benchmark test, RAM unload, Auto/CPU/GPU hardware mode), **Allowed apps**, **Rules, gates & quiet hours** (24-hour time pickers, hourly cap, debounce, retention, live gate summaries), and **Recent suggestion log** (plus 1-tap live test notification & One UI 9 reply sheet preview).
- **Zero-`su` Incremental-FS (IncFS) Vector Safeguard**: Detects when the APK is mounted on Android ADB `incremental-fs` via `/proc/self/mountinfo` (zero `su`, zero extra permissions), surfaces a high-priority Home recovery card with the exact zero-reboot reinstall command (`adb install --no-incremental -r FeaturesUnlocker-v4.1.1.apk`), and logs a privacy-safe `APK filesystem` status line in **Bug & APK Report**.
- **Expanded Smart Suggestions, Health Assist & Voice Recorder AI Flags**: Adds the 5 verified DEX-level flags (`LLM_VERSION=0.81`, `FOUNDATION_MODEL=3B`, `OFFLINE_LANGUAGEMODEL=TRUE`, `SUPPORT_GENAI=TRUE`, `SEP_CATEGORY=sep_basic`) to Now Suite (`smartsuggestions`, `dressroom`, `rubin.app`), adds `OFFLINE_LANGUAGEMODEL=TRUE` to Samsung Health (`shealth`), and adds Audio Eraser `AUDIO_CONFIG_MULTISOURCE_SEPARATOR` strictly to Samsung Voice Recorder (`voicenote`, isolated from Samsung Keyboard).
- **Gradle 9.6 / AGP 9.5 / SESL9 Build Pipeline & Strict 4-Permission Manifest**: Migrated the APK build to Gradle with `tribalfs` SESL9 packages, non-transitive LiteRT-LM 0.20.0 AAR wiring, `GalaxyAI-FloatingFeature-Fix-v4.0.zip` (`module.prop` `v4.0`, `versionCode=40`), and stripped auto-merged AndroidX dynamic-receiver permissions so the APK keeps the exact same 4 permissions (`POST_NOTIFICATIONS`, `INTERNET`, `VIBRATE`, `SYSUI_BRIDGE`).

### What's new in 3.2

- **Bixby 5.0.10.86 & Galaxy A-Series `AWESOME_INTELLIGENCE` `getInt()` Fix**: Intercepts `SemFloatingFeature.getInt("SEC_FLOATING_FEATURE_COMMON_CONFIG_AWESOME_INTELLIGENCE")` returning `0` across all four Galaxy AI suites so Galaxy A-series Awesome Intelligence integers no longer leak into Bixby, Health, Now Suite, or Call/Video AI.
- **Live Ask Bixby 3-Gate Diagnostics**: Adds an `[Ask Bixby 3-Gate Diagnostics]` section to **Bug & APK Report** (zero `su`, zero extra permissions) showing AI version readiness, Bixby install tier (`system/priv-app` vs `user /data/app`), `LaunchBixbyProvider` / `SettingsPublicProvider` status, SmartCapture/Bixby signature match, and `LAUNCH_BIXBY_VOICE` + `READ_PUBLIC_SETTINGS` grants. When tapping **Include root crash logs (su)**, also runs live `getVersion` and `bixby_provision_completed` probes and captures `BixbyUtils` / `LaunchBixbyProvider` logs.
- **Galaxy A-Series `sep_lite` / `sep_lite_new` Auto-Detection & Scope Completeness**: Detects `sep_lite` / `sep_lite_new` ROMs, warns when the Live AI XML Patcher is not yet active, automatically enables the `sep_basic` boost in 1-tap Auto-Setup on `sep_lite` phones, adds `com.samsung.android.rubin.app`, `com.samsung.android.callassistant`, and `com.samsung.android.incallui` to the Scope Checklist, and updates AI Select & Live XML Patcher UI labels (27 safe Galaxy AI tags, live XML status, and Bixby install tier).

### What's new in 3.1

- **One UI 9.5 HD Linear-Motor Haptics Engine**: Replaced silent `CONTEXT_CLICK` touch-down feedback with a dedicated `OneUiHaptics` engine using Android HD vibration primitives (`PRIMITIVE_CLICK`, `PRIMITIVE_TICK`, `PRIMITIVE_QUICK_RISE`) and `VibrationAttributes.USAGE_TOUCH`, with clean fallbacks down to API 30. Delivers 7 distinct cues (Tap, Tick, Toggle On, Toggle Off, Confirm, Reject, and a 3-beat rising Galaxy AI pulse), keeps scrolling silent, adds a **Haptic feedback** switch (on by default, preserved in JSON backups) and a **Test haptics** showcase, and declares the normal `VIBRATE` permission so haptics work cleanly even when system Touch Interactions is off.
- **Expanded Call Assist, Live Translate, Customization Service & Video/Audio AI**: Added `com.samsung.android.callassistant`, `com.samsung.android.incallui`, and `com.samsung.android.rubin.app` to presets, scope, and AI-safe hooks; expanded `Live Galaxy AI XML Patcher` to 27 safe Galaxy AI tags (adding Audio Eraser `MULTISOURCE_SEPARATOR` and `VIDEO_CLIPPING_MODE`); and added a 1-tap **Live XML Patcher + Scope Checklist** prerequisite banner on Health Assist, Now Suite, and Call/Browsing/Video AI detail pages when the ROM lacks built-in AI XML tags.

### What's new in 3.0

- **One-Tap Setup, Beginner Walkthrough & One-Stop Downloads**: Personalized **"What works on your phone"** readiness card, 1-tap **Auto-set up for my phone** (enables only compatible installed safe switches and never turns on Camera, Store, Settings, or unsupported Headline), an installed-only **LSPosed / Vector Scope Checklist** (with 1-tap copy), and a device-tailored **Companion APK Compatibility Matrix**.
- **Live Zero-Reboot Galaxy AI XML Patcher**: Built-in `floating_feature.xml` patcher that updates 27 verified Safe Galaxy AI tags (plus optional A-series / Bixby `sep_basic` boost) on a copy of your phone's own `/system/etc/floating_feature.xml` and bind-mounts it live with **zero reboot** (safe for DirtyFrag and temporary root), unlocking **Settings > Galaxy AI** without hooking Android Settings. Also supports persistent KernelSU/Magisk boot module install, live unmount/removal, and standalone zip export (`GalaxyAI-FloatingFeature-Fix-v4.0.zip`).
- **Expanded Galaxy AI Suites & Dimmed Unsupported Features**: Adds **Health Assist** (Samsung Health), **Now Brief, Now Nudge & Ambient Wallpaper** (Smart Suggestions, Customization Service & Dressroom), **Call, Browsing, Interpreter & Video AI**, **Samsung Core Services (SCS)**, **Bixby Voice Wakeup**, **Creative Studio (Sketchbook)**, **Photo Remaster**, and the **Ask Bixby A-series fix** (`COMMON_SUPPORT_BIXBY`). Unsupported features on your ROM are cleanly dimmed with a plain-English reason and an opt-in **Manual override (advanced)** inside their detail screens. Accurate Port ROM detection catches spoofed Android/One UI labels on older SDKs.
- **5-Part System UI ANR, Keyboard, Screenshot & Gemma Stability Overhaul**:
  1. **Zero System UI hooks by default for Smart Replies**: Proactive Smart Replies uses safe standalone cards by default (`sysui_inline_replies` OFF) and installs zero System UI hooks unless explicitly opted in. Non-foreground broadcast handling on a daemon `HandlerThread`, async sparkle preloading (`inSampleSize = 4`, max 6 frames), coalesced invalidations, and state map capped at 24 entries.
  2. **Gemma 4 RAM & Freeze Protection**: 2.2 GB free-RAM gate before loading Gemma, 60-second idle unload, 2-failure 15-minute rules-only circuit breaker, **Auto (GPU -> CPU fallback) / CPU Safe Mode / GPU** hardware mode selector with automatic GPU demotion on timeout/error, and early release on `TRIM_MEMORY_UI_HIDDEN`.
  3. **Samsung Keyboard (`Honeyboard`) Freeze Fix**: Avoids forcing `FF_GENAI_OFFLINE_LLM` and `FF_GENAI_FOUNDATION_MODEL=3B` inside Samsung Keyboard so devices without local Gauss/AICore keep smooth cloud Writing Assist.
  4. **Screenshot (`SmartCapture`) Protection on Android 15/16 & Port ROMs**: SDK-aware version-spoof protection keeps `com.samsung.android.app.smartcapture` in AI-safe mode on `SDK < 37` while keeping Ask Bixby and AI `20271` active.
  5. **Subprocess & Thread Hardening**: Bounded `su` and `logcat` subprocess timeouts with forced cleanup, daemon worker pools, and lifecycle-safe double-tap guards.

## OneUi Pro 4.9.7

- The bottom tabs and search button cast separate rounded shadows at Samsung’s floating navigation elevation. A highlight along the top of each control helps distinguish the glass in dark mode. Reduce transparency keeps a solid surface.
- Both Buy Me a Coffee rows in About & Credits use the yellow cup badge. The browser opens only when you tap the link.

## OneUi Pro 4.9.6

Choose **Theme** in More to follow the phone, use Light or use Dark. The selection applies to OneUi Pro only. **Settings → Appearance & Haptics** also has an app language chooser, touch vibration and a vibration test. Cancelling a chooser preserves the current selection. The edge glow preview explains when power saving or reduced motion pauses it.

On pages with several labelled groups, open **More → Jump to section**. Search accepts translated feature names and English aliases. The language picker offers English, Persian, Arabic, Hindi, Bengali, Marathi, Telugu and Tamil. Some technical details and warnings still use English. Existing module options, feature keys and backups stay unchanged.

Returning to a scrolled tab keeps its place and shows a single compact title. Tap the same tab again to return to the large heading.

On phones, a long swipe down the list moves the floating tabs and Search out of the way. Swipe back or pause to bring them back. Search stays in reach while it is active, and a pending restart keeps the controls visible. Long pages have Samsung’s Go to top button above the last row.

The floating controls use Samsung’s live blur on supported devices. Reducing transparency keeps the controls solid. Dialogs give text more room, and wide windows can use up to 860dp for the content column. The tabs stay in place when touch exploration is on or system animations are off.

## OneUi Pro 4.9.5

Home stays centred when you return from search or switch tabs while a settings page is opening. The same fix applies to right-to-left layouts.

## OneUi Pro 4.9.4

On compact screens, tap the floating search button beside the navigation bar to find a feature. On wider screens, keep the app list in view while you switch between settings. Dialogs adapt to the available width. Selected navigation, Camera and Settings screens now have Arabic and Hindi labels.

## OneUi Pro 4.9.3

Twelve fireworks now light up the screen in just over four seconds, ending in a gold burst between two smaller ones. Tap anywhere to skip the display. The existing New Year fireworks switch and the 6 January end date stay the same.

## OneUi Pro 4.9.2

From 31 December 2026 through 6 January 2027, the Full app plays a short, silent fireworks display when you open the app or return to it. Tap anywhere to end the effect and use the app normally. You can switch it off under **Appearance & Haptics**. It respects reduced motion and power saving.

## OneUi Pro 4.9.1

Rows fade as they scroll beneath the toolbar. The bottom navigation pill loses its grey outline. Switching tabs quickly or pressing Back as a page opens now returns to the expected screen. The glow preview respects changes to Android’s motion setting.

The launcher uses the rear of the Galaxy S27 Ultra concept and the original gradient. Setup and Quick access use colour tiles. Home now keeps optional diagnostic text collapsed, omits installation paths and keeps actionable warnings visible.

In December, the snowflake sits beside More on the main screens. On smaller screens and detail pages, open More to find it. Snow falls more heavily for the first ten seconds, then continues lightly. Scrolling clears settled flakes so they cannot leave outlines across labels. Battery saver and reduced motion stop the effect. The Galaxy AI summary now counts all seven groups.

## OneUi Pro 4.9.0

Open **Settings → My setup** to save a group of Camera or Gallery choices and compare it with your current settings before applying it. In **Features**, press and hold a search result to add it to your favourites.

- Replay the four-step tour from **Settings → What’s new**. The toolbar now keeps text clear of the gap between its buttons while you scroll.
- Search for **Check my setup** to see which switches are on, whether the module is active and what still needs testing. You can inspect a Samsung APK or check a recording’s dimensions and frame rate locally.
- Set different weekday and weekend reminders for notification summaries. Pause a conversation when you need a break.
- Review pending restarts and the Wallet warning before making system-wide changes. A saved setting alone cannot confirm that Samsung’s services will work.
- Full checks the downloaded APK and hands it to Android for confirmation. If Android asks whether OneUi Pro may install apps, you can decline or return to the update screen later.

### Menu changes

- Scroll down to see the title and actions settle onto separate rounded backgrounds. Reverse the swipe to pull them back. The buttons stay in place, and the list stays clear of fixed switches and search fields.
- Tab changes fade the previous labels out before the next page appears. Opening a tool and going back use the SESL 9 page transitions in the current reading direction.
- Fast taps keep one copy of a page. Returning through search keeps the selected text and highlighted result in place when the display changes size.
- The overflow menu keeps its readable background. Menu styling and updates to the space above the navigation bar stop repeating once the layout has settled.

## OneUi Pro 4.8.24

Apply actions line up in equal columns or stack when text needs more room. Setup and Apply results stay visible without a lighting animation.

Automatic setup and ordinary Edge panel switches leave system XML options alone. Review the Google Wallet warning before applying a live patch, installing a startup module or exporting one. Cancel leaves the phone unchanged. A previous patch stays active until removed. Contactless payments can still be unavailable on rooted devices.

## OneUi Pro 4.8.23

Completely removes the floating blue-glow Proactive Assistance popup overlay (`ProactivePopupController`, `proactive_floating_popup`, and `Test proactive popup` button) from System UI, the System UI bridge, backup/report schemas, and Full settings. In-notification Proactive Assistance chips (`ProactiveSysUiChips`, `Ranking.getNudgeActions`, `SuggestionsListenerService`, Gemini API key integration), native Samsung SmartSuggestions / Now Nudge lift, cleaner non-glowing restart and Home setup buttons, and the 3-tab Full navigation remain intact. Exact 7 Full permissions are unchanged.

## OneUi Pro 4.8.22

Removes the animated outer glow wrapper (`AiGlowButtonFrame` / `GlowActionButtonPreference`) from all Restart and generic setup utility buttons (floating `Restart now` bar in `SettingsActivity`, Home primary setup CTA and pending-restart card's `Apply changes now` / `Review & apply` button in `FlavorUiBridge`, and `Restart System UI now` rows in `FeatureHubFragments` and `HeadlineSubFragment`), keeping in-app button glows strictly on genuine Gemini/AI controls (`Open Gemini Live`, `Connect Gemini API key`, `Test proactive popup`) and the `Glow Preview` button. Exact 7 Full permissions are unchanged.

## OneUi Pro 4.8.21

Redesigns the Full edition around three clear bottom tabs (**Home**, **Features**, and **Settings**) with zero duplicate overlap. **Home** keeps the `44sp` bold expanded **OneUi Pro** hero title and global `Module hooks` `SeslSwitchBar`, pairs a compact status card with a 3-step setup checklist (`1. Root & Hook Manager`, `2. Enable & Tick Scope`, `3. Restart Apps & Verify`) that auto-collapses into a 1-row `Setup complete · Tap to review` summary once hooks are active, and links directly to **Download Modules & Tools** (with live Installed/Missing counts), **Managed Apps (Scope Checklist)**, **Restart & Verify**, and **Gemini setup helper**. **Features** unifies every switch under nine clear Samsung app sub-menus (**System UI & Lock Screen**, **Smart Suggestions & Proactive**, **Gallery**, **Camera**, **Samsung Keyboard & Writing**, **Bixby & Samsung Internet**, **Phone, Media & Health**, **Other Samsung Apps**, and a single bottom **System Patches & Advanced** menu), keeping everyday switches on top, technical toggles tucked into **Advanced**, a contextual **Download or update required apps & modules** row on every app page, and full `FeatureSearch` row highlighting. **Download Modules & Tools** organises official browser-only HTTPS links into four focused sub-menus (**Root Managers**, **Hook Frameworks & Shizuku**, **AI Models & Gemini Key**, and **Companion APKs & Built-in Modules**) with live Installed and Missing badges. **Settings** becomes a clean 5-row hub (**Backup & Reset**, **Logs & Diagnostics**, **Appearance & Haptics**, **Updates & Privacy**, and **About & Credits**) paired with a slim toolbar showing **Search**, **Buy Me a Coffee**, and only **December snow** and **Diagnostics & bug report** in overflow. Exact 7 Full permissions are unchanged.

## OneUi Pro 4.8.20

Adds an opt-in device-wide One UI 9.5 glowing **Floating Proactive popup** (`ProactivePopupController`, `K_PROACTIVE_FLOATING_POPUP`, off by default, Full-only, zero new manifest permissions) hosted inside already-scoped `com.android.systemui` so allowlisted notifications and Gemini suggestions float above apps in a `26dp` frosted card with a diffuse Ask Gemini / GoogleColors outer aura, actionable Calendar, Maps, Link, Dial, Copy, and direct `RemoteInput` Reply chips, swipe/outside-tap/8 s auto-dismiss, and strict suppression on Keyguard, AoD, active IME keyboard, and blocked/banking foreground apps. Locks `sysui_nudge_gus_test` strictly to OneUi Pro's `GUS_SELF_TEST_ID` (`4815`) notification with a private `RECEIVER_NOT_EXPORTED` self-test ACK receiver (removing dummy `ACTION_MAIN/HOME` pills from third-party notifications) and adds a one-tap **Test proactive popup** button in Proactive Assistance. Upgrades December snow (`DecemberSnow` + `SnowDrift`) to continuous 120 FPS interactive micro-snow (`12,000-24,000` flakes rendered via 6 batched `drawPoints` calls, touch vortex wake, drift carving + powder puffs, angle-of-repose avalanche relaxation, app-wide ledge discovery, and a `26dp` floor snowbank; 100% Play-safe). Polishes OneUi Pro navigation with a bolder `44sp` expanded **OneUi Pro** hero title, beginner-friendly Home sub-menus (**Start here**, **AI, Glows & Proactive**, **Camera, Gallery & Apps**, **System & Advanced**), and a complete official **Modules & downloads** hub (Full-only links for OneUi Pro Releases, KernelSU, KernelSU Next, Magisk, ZygiskNext, Vector, LSPosed, Shizuku, built-in zero-reboot modules, Galaxy Labs, Companion Matrix, Gemma 4, and Google AI Studio). Fixes Samsung Internet `31.0.2.63` `com.samsung.android.sbrowser.automation.API_VERSION` detection, Bixby `5.0.20.14` browser bridge class paths (`SDeviceControlCompat`, `AutomationAgentSdk`, `vendor.sec.n`/`e`, `SDeviceControlExtensionsImpl`) and `modelBrandName`, `updateTaskAutomationMode()`, and `SmartSuggestionsAiLift` `NOW_NUDGE_VERSION >= 3`. Play stays 100% isolated and exact 7 Full / 3 Play permissions are unchanged.

## OneUi Pro 4.8.19

Makes status-bar **Headline glow** 100% stock-faithful to Samsung's `AgentAutomationEffect` design: Music, Call, Timer, Sports, and generic ongoing pills NEVER receive injected glow effects and keep Samsung's native `1.3dp` Media and Call `HeadlineAccentRing` untouched (`SecHeadlineAccentStrokeKt` is never hooked). `Google Energy glow (Gemini & Nudge)` targets Proactive/Now Nudge `NudgeEnergyEffectView` chips and Google/Gemini Headline chips only, while the off-by-default **Headline pill AGSL glow (test)** option mounts an unclipped outer halo (`HeadlineOuterGlowOverlayView` at index 0 behind `ComposeView`, `3.8dp` clearance, `0.042` thickness, `3.0-5.5px` blur) strictly on AI agent and automation Headline pills with full AoD/Doze/screen-off pausing. Inside OneUi Pro, primary Gemini and Proactive Assistance buttons now glow with a soft, diffuse **Ask Gemini** blue, icy cyan, and soft lavender outer aura (`AiGlowButtonFrame.Style.GEMINI`), while primary Apply, Restart System UI, and Glow Preview buttons glow with the Samsung Music 16.2.47.3 `agsl_now_bar_roundrect` outer halo in Full (`InAppButtonGlowProvider`) and OneUi Pro's original `AiPresenceEffectView` in Play. In-app glows honour `K_EDGE_GLOW` and pause automatically on screen off, Reduce Motion, and Battery Saver. Proactive Assistance also adds a direct one-tap button to save or test your Gemini API key. Play stays 100% free of Samsung shader assets and System UI hooks, and the exact 7 Full / 3 Play permission lists are unchanged.

## OneUi Pro 4.8.18

Opt-in **Proactive Assistance** now links allowlisted notifications (both chats like Instagram, WhatsApp, and Messages and non-chat notifications) to your saved **Gemini API key** in `GeminiAuthStore` via `AiRouter.generateReplies()` and `AiRouter.generateActions()` (with on-device Gemma 4 / instant extractor / rules fallback and per-notification content-hash dedupe so identical updates never burn duplicate API calls). Validated chips (`reply`, `route`, `link`, `event`, `reminder`, `copy`, `dial`) are sent over the signature-protected `SysUiBridge` into a bounded `PROACTIVE_MAP` inside System UI and rendered natively via `Ranking.getNudgeActions` with OneUi Pro's `sparkle_vec` icon inside Samsung's `NudgeEnergyEffectView` 16-stop `GoogleColors` AGSL chip row (tapping a reply pill sends directly via `RemoteInput` with clean clipboard fallback, plus `ProactiveSysUiChips` fallback). Your Gemini key stays exclusively inside Android Keystore in OneUi Pro with zero network calls or credentials in System UI, and Settings, Galaxy Store, Samsung Pay/Wallet, Samsung Pass, and banking apps stay hard-blocked on both sides. Also fixes lock-screen **Now Bar AGSL glow** pill geometry (walking descendants inside `now_bar_rootview` to hug the centred `nowbar_cardview_background` / `NowBarMediaCardView` / `card_stack_container` pill instead of the full-width wrapper, while skipping fullscreen expanded panels and `MediaLightingView`), tightens status-bar **Headline AGSL glow** (`overContents=false` behind icons/text matching `GoogleShader`, `1.5dp` inset, `0.038` rim thickness, `<=3.5px` blur so the rim traces the rounded pill edge without clipping or obscuring text), and enforces AoD/Doze visibility pause (`Display.STATE_ON` + `DisplayManager` listener + `StatusBarStateControllerImpl.setIsDozing`). The Play edition remains free of System UI hooks and shader assets, and the Full permission list is unchanged.

## OneUi Pro 4.8.17

Apps → Gemini Live adds opt-in Music 16.2.47.3 AGSL glow for both the lock-screen **Now Bar** and status-bar **Headline pills**, plus an opt-in **Google Energy glow on all Headline pills** switch and updated One UI 10 ZZLF Gemini Live System UI hooks (`BarRune.STATUS_BAR_HEADLINE`, `NotiRune.NOTI_ONGOING_ACTIVITY_AGENT_EFFECT`, and `AllowedOngoingActivityListManager.isRonAgentApp`). System UI `*Rune` checks are strictly deferred until after `SystemUIInitializer.init` (priming `BasicRune` first) so System UI boots cleanly without `<clinit>` crashes. All new switches default to off and respect `SysUiCrashGuard`. Pass 1 strips unused `uniform shader composable`, Pass 2 blur never compiles with radius 0 and uses crisp feathered blur tuned from Pass 2's `0.015` uniform radius (never the raw 45 px blob), touches pass through, and animation pauses on screen off, Always On Display, Reduce Motion, and hidden pills. The Play edition remains free of System UI hooks and shader assets. Tick `com.android.systemui` in Vector and restart System UI. Never use a KernelSU soft reboot while Galaxy Labs Full folders is on. The Full permission list is unchanged.

## OneUi Pro 4.8.15

Smart Replies adds an opt-in **Gemini fallback**. You type your own Gemini API key on the phone. The switch is off by default. Gemma 4 still runs first. If no key is saved, Gemini requests fail with a clear message. OneUi Pro never ships a key.

Apps → Gemini Live adds an opt-in **GUS nudge test hook**, also off by default. It can attach `nudge_action_gus` or `nudge_recall_gus` chips for System UI `NudgeEnergyEffectView`. The Headline lighting preview adds in-app Guiding Light and Google nudge glow simulations. Those previews are not a stock System UI or PDI capture. PAC Gemini readiness now reports install state, AI_VERSION 20271, and that a PAC key is still required.

Apps → One UI 9.5 adds an opt-in **Bixby browser bridge**, off by default, scoped only to `com.samsung.android.bixby.agent`. It leaves a live platform `sdevicecontrol` library in place and uses a stub fallback only when that extension is null. Separate default-off switches can report `ACCESS_SDEVICE_CONTROL`, One UI 95000, or Galaxy S27 Ultra inside Bixby. Samsung Internet consent stays honest unless a warned consent spoof is turned on. Obfuscated hooks target Bixby 5.0.20.14 and skip if signatures differ. The custom Quick Panel tile is labelled **Proactive assistance**. On One UI 10 / `S948BXXU7ZZLF`, Samsung already ships a native System UI ProactiveAssistance tile. The Full permission list is unchanged.

## OneUi Pro 4.8.14

Apps → One UI 9.5 adds opt-in **Proactive Assistance (OneUi Pro)** for on-device suggestion chips. The switch is off by default. Allowed messaging apps can share notification text. Banking apps, Samsung Pay/Wallet, Samsung Pass, Settings and Galaxy Store stay blocked. A Quick Panel tile can turn the feature on or off. Optional Bixby web automation and PAC Gemini provider switches are also off by default. OneUi Pro stores no API key. Persian strings are included.

## OneUi Pro 4.8.13

Apps → Gemini Live adds an in-app Headline lighting preview, Off by default, and an opt-in Gemini Live in Headline switch. When that switch and the Headline hook are both on, System UI is asked for the Gemini Live ongoing activity. The Full permission list is unchanged.

## OneUi Pro 4.8.12

On the first launch after updating, **What’s new** summarises the main changes. Close it with **Close**, Back or a tap outside. It stays dismissed for this version. New installations start with the installation guide.

December snow now has about 50% more flakes when you open or return to OneUi Pro. The smaller, lighter flakes fall more slowly and build up on controls, even behind the update summary. The snow fades after ten seconds. Use **⋮ → December snow** to switch it off. Reduced motion and Power saving still apply.

## OneUi Pro 4.8.11

Open **Tools → Setup & verification → Setup & downloads** to check ZygiskNext and Vector automatically. If Android hides their status, enable **Check modules with root** on that page. The check only reads module details and checks whether the daemons are running.

## OneUi Pro 4.8.10

December snow now falls again when you reopen the app from Home or Recents. Rotating the screen or closing a dialogue won’t restart it. The snow switch, reduced motion and Power saving still apply.

## 4.8.9

On phones, tap the selected tab again to return to the top. Wide landscape windows and unfolded devices can show side navigation. Labels expand when there is enough room for the settings alongside them.

Search, setup and restart controls stack when text or the available space calls for it. On detail pages with long titles, look in the three-dot menu for actions that no longer fit. Everyday haptics follow the phone’s touch settings. The Galaxy AI sparkle settles after two passes and respects reduced motion.

## 4.8.8

The expanded OneUi Pro title has illustrated O and P capitals through Boxing Day 2026. The regular title returns on 27 December using the phone’s local date. The launch snow now uses smaller round flakes and a smaller off icon with a 48 dp touch target. The rest of the app uses the usual lettering.

## 4.8.7

**Apps → Now Brief → Notification summaries** brings together active notification previews from WhatsApp, Telegram and the other apps you pick. **Try an example** uses fictional messages. **Summarise now** groups previews by conversation and picks out requests, dates and recent lines on the phone. Dismissed messages and hidden previews are unavailable. The summary feature doesn't upload or save message text.

Android labels OneUi Pro’s notification listener **Proactive suggestions**. Granting access lets the app see notifications across apps. **Choose apps** controls which ones the summaries use. The optional **Daily reminder** contains no message text. Battery settings may delay it.

**Samsung Now Brief cards** opens Samsung’s settings. Samsung chooses which cards and sources to support. On the tested S26 Ultra beta, Android prevented embedding a custom notification summary in Now Brief. The local summaries do not change Samsung’s supported apps.

Samsung Internet Beta now has a separate compatibility check and Vector entry. The developer menu option works independently of the stable browser install.

## 4.8.3

- **⋮ → Installation guide** shows how to grant OneUi Pro access on an already rooted phone. On the first page, tap **Check root access** to check the current session without collecting logs. You can skip it. Vector activation is separate.
- The Photo Assist step and **Tools → Setup & verification → Setup & downloads** link to [Galaxy Labs](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/latest). It is optional. Use one module per feature.
- **Special thanks** includes Eddie and the Galaxy Labs project.
- The tap indicator follows the rounded corners of each row in all six illustrated steps.

## 4.8.2

Open **Tools → Credits** or **About OneUi Pro** to find everyone who helped. Thanks to [Fahad Ali Javed](https://github.com/fahadalijaved), [Josh Skinner](https://github.com/thatjoshguy67), [DaManMikey](https://web.telegram.org/a/#-1003155530643) and [Project Cipher](https://web.telegram.org/a/#-1003155530643). Telegram may ask you to sign in or join the group.

On X, find [Fahad Ali Javed](https://x.com/fahadalijaved), [Josh Skinner](https://x.com/thatjoshguy) and [DaManMikey](https://x.com/DaRealManMikey). [Eddie](https://github.com/erikhoevik) publishes [Galaxy Labs](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/latest) on GitHub.

## 4.8.1

- **Apps → Camera** groups ProScan, Open Gate, Portrait video at 24 fps and Cinematic look. See the [Camera setup steps](INSTALL-GUIDE.md#camera).
- The Apps directory groups unavailable apps behind one row. Search still includes them and takes you to the matching control. Tools groups credits and update information by topic.
- Menu shortcuts use installed app artwork when available and rounded colour icons for the other destinations.

### Apps → Camera

The four rows are **Enable ProScan**, **Open Gate**, **24 fps in Portrait video** and **Cinematic look in Portrait video**. Use Samsung Document Scan for ProScan and Samsung Camera for the video options in Vector. Avoid selecting unrelated apps.

On the supported S26 Ultra build, turn off overlapping Galaxy Labs options, select **Camera** in Vector for OneUi Pro and restart Camera. The two video switches use Samsung Camera’s existing rear profiles inside the app. They leave Camera Assistant, the system XML and the separate flashlight module alone.

- **Open Gate** targets rear 1× Pro video at 1920 × 1440 and 30 fps. Check the saved clip for a 4:3 frame.
- **24 fps in Portrait video** adds the 24 fps choices alongside the standard 30 fps sizes. Use the rear camera and check **Video size**. The extra **Cinematic look** option requires FHD 24 and HDR video off.

Only SM-S948B, firmware S948BXXU7ZZLF and Samsung Camera 17.5.02.1 (1750201000) qualify for these video switches. The older live camera XML tool is separate. Leave it alone when using the in-app controls.

On the supported S26 Ultra, two short rear-camera recordings with Galaxy Labs outside Camera’s Vector scope measured 1920 × 1440 at 30.03 fps in Pro video and 1920 × 1080 at 24.002 fps in Portrait video. These measurements verify the saved video dimensions and frame timing. They do not verify Cinematic look filters or compatibility with other firmware.

## 4.8.0 development

- **Gallery → Share → OneUi Pro • Gemini** opens a photo and video panel over Gallery. Choose **Edit photo** or **Make video**, describe the result, then tap the matching action. OneUi Pro sends a re-encoded JPEG (up to 1600 px) and the prompt to Google with your own saved Gemini key. Generation may cost credit. Copies go to **Gallery → OneUi Pro**. No Gallery-wide access, root, Vector or Galaxy Labs is required for sharing.
- Save the key in **Apps → My Collection → Gemini → API key** first. Editing uses Gemini 2.5 Flash Image. Video uses Gemini Omni 1.2 Flash for five seconds and follows the orientation of your photo. Check pending videos under **Apps → Gallery → Create video**. Samsung’s built-in Generate, Shorts and Recompose retain their own behaviour.

- **Apps → Gallery** puts **Photo Assist**, **Shorts button** and **Gen video tab** together. These are independent choices. Save your edits and tap **Restart Gallery and Photo Editor** directly below the switches.
- Use **Create video** for OneUi Pro’s own tools. **More Gallery features** has 3D Live effect, wallpaper and experimental controls. **Settings and help** contains Samsung shortcuts, app versions and troubleshooting. Search opens the right page directly.

- New users get six illustrated steps from installing the Full APK through finding Photo Assist. A static explanation accompanies each animation. The original setup checklist and download links are still available.
- The yellow cup opens optional support. There is no support popup at launch. [Buy Me a Coffee](https://buymeacoffee.com/frankonedigital) opens in a browser.
- Gallery’s own video tools can check a pending Gemini generation without making a second paid submission. Recovery depends on receiving a usable job ID or file reference. A timeout without an ID cannot be recovered automatically. Check usage before retrying.
- Tools → Setup & verification → Gemini setup helper offers optional guidance. Review the question before sending. Google receives the question and a device and module status summary. API charges can apply. The illustrated guide works offline.
- Samsung’s Gallery Create, Recompose and Generate actions use separate services. The changes above do not confirm that those services are available on a given phone.

## 4.7.9

Gallery starts with three Galaxy AI switches. Samsung shortcuts and OneUi Pro creation tools are separate. Open Help and troubleshooting → Who handles Shorts? for provider details.

## 4.7.8

Search the Apps directory, filter enabled features and jump to a highlighted setting. Replay the illustrated introduction under Tools → Setup & verification → Getting started. Optional Buy Me a Coffee support is under Updates & about.

## 4.7.7

AI Select → Check root access tests the current session without reading logs. Setup lists BakaSU and OneSU separately when both are installed. A failed root probe leaves Bixby onboarding unverified.

Features Unlocker is now **OneUi Pro**. Download **OneUi-Pro-v4.7.7.apk**. The second APK is the identical file under the earlier name for older update checkers. Install just one. The package ID, signature and settings stay the same.

## 4.7.6

Apps → More → Feature sources compares all 17 tracked Galaxy Labs options with Unlocker. Private settings show as unknown. A selected option alone cannot establish which module supplied a feature at runtime.

Apps → Gallery → Create video → Arrange with Gemini sends one JPEG preview per selected photo (maximum 256 px on the long edge) to Gemini Flash after confirmation. Charges may apply. Only a complete ordering of the 5–30 photos is accepted. Unlocker renders the silent slideshow locally. Create from photos stays offline. Gallery’s own Create action continues to use Samsung’s service.

Start Shizuku uses root from the restart sheet or Permanent unlocks. Unlocker checks the installed manager’s signing certificate and ARM64 launcher path, then waits for a service connection. If unavailable, open Shizuku for wireless debugging. Starting the service leaves pending apps untouched. Root diagnostics now distinguish a missing command, timeout and failed identity check.

## 4.7.5

### Apps → One UI 9.5

The compatibility work follows [Eddie’s Galaxy Labs 0.8.8 release notes](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/tag/v0.8.8). The reference APK is build 200133. No Galaxy Labs APK or wallpaper is bundled.

- **Cinematic look** is experimental and off by default. Only SM-S948B, firmware S948BXXU7ZZLF and Camera 17.5.02.1 (1750201000) qualify. Keep one owner for both Portrait video options. If Galaxy Labs provides 24 fps or Cinematic look, leave the Unlocker switch off. Private settings may prevent automatic conflict detection. With Camera in the module scope, restart Camera, try Portrait video at rear FHD 24 fps and check Quick controls. Samsung still chooses compatible modes, filters and frame rates. If 24 fps or filters are absent, turn the switch off.
- **Proactive assistance** opens Android’s personal context page when available. The checked beta disables it. In that case the app offers the assistant settings and Galaxy Labs. The separate Allowed apps page affects Unlocker notification replies only. App labels now fall back to package names and a failed save shows a warning.
- **Galaxy S27 wallpapers** uses the [publisher’s optional v1 ZIP](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/tag/wallpapers-s27-v1). Import the 452 MB ZIP once. The app checks its exact size and SHA-256 before accepting it. Choose one of five phone images, five DeX images or five Infinity videos. You can remove the private pack copy later.

### Apps → Gallery

- **Create video** offers independent ways to create a file when Samsung’s editor fails. Create a 720 × 1280 silent MP4 offline from 5–30 photos. Each photo lasts two seconds. Originals stay untouched.
- **Gen video with Gemini** uses [Gemini Omni Flash](https://aistudio.google.com/docs/omni). A five-second request sends your description and optional selected image directly to Google after confirmation. Your project needs video access and may be charged. No automatic retries. Check usage before resubmitting a timed-out request. Keep the page open until it finishes. Both tools save to Movies/Features Unlocker.
- **Home screen video** previews a silent loop in Android’s live wallpaper picker. Choose a local video up to 150 MB or an imported Infinity video. Applying it keeps a private copy. The device controls available destinations.

### Setup fixes

- **Samsung Health** can open Mood and Check in directly when the installed app exposes these screens. Diary analysis remains a separate Samsung feature. Unlocker does not read health records.
- **My Collection** supports Android text sharing to Unlocker where the source offers Share or text selection. Review the text and provider before sending. Charges may apply. Samsung’s own background analysis needs its own provider setup.

- Ask Bixby keeps the last explicit onboarding result for up to 24 hours on the same Bixby installation. The timestamp distinguishes a saved check from a live query. Recheck after changing setup. A failed check clears the result. Only the outcome, time and install identifiers are saved privately.
- My Collection shows manual AI tools and a separate Memory AI setup path. Testing a provider in Unlocker cannot configure Samsung’s app. Inactive collection switches are hidden and existing credentials are unchanged.
- Gallery guidance separates menu visibility from video generation, Shorts creation and the wallpaper destinations offered by Samsung. Health lists the Samsung Core Services version alongside the Health version.

## What it does

1. **Version spoofing.** For apps you scope in Vector or LSPosed, it reports One UI 10 instead of One UI 9.5: `ro.build.version.oneui` 90500 becomes 100000, and SEP / `SEM_PLATFORM_INT` 180500 becomes 190000. It also answers One UI feature checks and `getprop` queries for those values, and spoofs Samsung AI floating features via `SemFloatingFeature` / `FloatingFeature` (`SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION` -> `20271`, `SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI` -> `false`, matching Galaxy Labs, on by default and editable in settings). Only the ticked apps see the change. The system itself is never changed.
2. **Optional model and identity spoof (off by default).** When switched on, it reports the model as SM-S958B (Galaxy S27 Ultra) across `Build.MODEL`, `ro.product.*.model` (including `system_dlkm`, `vendor_dlkm`, `ro.boot.em.model`, and `ro.product.model_for_attestation`), marketing name properties and Samsung `device_name` settings, plus optional device codename and `Build.PRODUCT`. Leave this off unless you need it.
3. **Presets.** Test app, AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`, on by default), Writing Assist (`com.samsung.android.honeyboard`, `com.samsung.android.intellivoiceservice`, `com.samsung.android.scs`, opt-in), Transcript Assist (`com.sec.android.app.voicenote`, opt-in), Bixby Agent & Voice Wakeup (`com.samsung.android.bixby.agent`, `com.samsung.android.bixby.wakeup`, opt-in A-series `sep_basic` & AI Agent flags), Photo Assist & Creative Studio (`com.sec.android.mimage.photoretouching`, `com.samsung.android.photoremasterservice`, `com.samsung.android.app.sketchbook`, `com.samsung.android.visual.cloudcore`, `com.samsung.android.aicore`, opt-in), Health Assist (`com.sec.android.app.shealth`, opt-in), Now Brief / Now Nudge / Ambient Wallpaper (`com.samsung.android.smartsuggestions`, `com.samsung.android.app.dressroom`, `com.samsung.android.rubin.app`, opt-in), Call / Browsing / Interpreter / Video AI (`sbrowser`, `telephonyui`, `callassistant`, `incallui`, `interpreter`, `vepreload`, `video`, `audioaiservice`, opt-in), Good Lock and its modules, Samsung apps (Tips, Notes, Members, Gallery, SoundAlive), and Clock and Weather (on by default). AI suites run in **early-One-UI AI-safe mode**, skipping One UI / SEP version spoofing to avoid framework compatibility issues on older builds. Samsung Camera (`com.sec.android.app.camera`) is a separate experimental opt-in preset (off by default, with model/device spoofing skipped inside Camera). Galaxy Store and Settings presets exist but are off and should stay off.
4. **Optional Gemma 4 suggestions.** Gemma 4 E2B runs locally on the phone through LiteRT-LM (Auto GPU -> CPU fallback, CPU Safe Mode, or GPU) and writes up to three short reply suggestions for real chat notifications. By default, suggestions appear as safe standalone cards and a native One UI 9 bottom reply sheet with zero System UI hooks; opt-in inline Highlights pills are available when System UI is scoped. Local rules and on-device Gemma processing do not need network access. Optional update checks are independent of reply processing.
5. **All-in-one Spoof Check, Galaxy AI Edge Glow, Auto-Restart Prompt & Diagnostics.** Features Unlocker includes a native SESL9 One UI 9 interface (`Home`, `Galaxy AI`, `System`, `Tools`), an optional Galaxy AI screen-edge aurora glow, a built-in **Spoof Check** screen (`:spoofcheck` process), built-in live zero-reboot **Galaxy AI XML Patcher** and **Torch Fix v2.1**, automatic Yes/No force-stops via root (`su`), an opt-in **Collect bug & APK report** tool (zero `su` by default, review before sharing), JSON settings backup/restore, and a manual **Check for updates (GitHub OTA)** button.

## What it does not do

Spoofing only changes what the ticked apps read. It does not install One UI 10 and does not unlock features that need newer APKs or newer system code. For example, spoofing AI version `20271` unlocks version-gated settings switches such as Audio Eraser's "Show as Now nudge" in SoundAlive, while live auto-nudging during playback still needs Samsung's `com.samsung.android.audioaiservice` APK if your firmware build does not include it.

A separate KernelSU module that can restore the flashlight is in [extras/torch-fix](extras/torch-fix/). It is not part of this APK.

## Requirements

- A rooted Samsung phone on One UI 9.x (Android 17). Minimum Android is 11 (API 30), built and tested primarily for One UI 9.5.
- 64-bit ARM (arm64-v8a) only.
- OneSU, KernelSU or Magisk, with ZygiskNext (or another Zygisk provider). [1Root by jonrazta89](https://github.com/jonrazta89/1Root-S26/releases) can root the Galaxy builds it lists, including some S26 models, with [OneSU](https://github.com/jonrazta89/OneSU/releases) and Shizuku. Its root ends when the phone restarts. Use it at your own risk.
- Vector or LSPosed (Zygisk version).
- For Gemma suggestions: about 2.6 GB free for the model file, plus room for the copy the app makes (see below).

## Install

1. Download the signed APK from the [Releases](../../releases) page. Check it against the SHA-256 listed there.
2. Copy it to the phone and tap it to install, or run:
   ```bash
   adb install --no-incremental -r oneuimodule2-v4.3.1.apk
   ```
   Always include `--no-incremental` when installing over ADB: default ADB incremental installs mount the APK on `incremental-fs` (IncFS), which Vector's daemon cannot see from its isolated mount namespace ("the framework could not find its APK to load").
3. Open **LSPosed** (or **Vector**) > **Modules** and switch on **Features Unlocker**.

If you would rather build it yourself, see [BUILD.md](BUILD.md). A build signed with your own key will not install over the official release without uninstalling the official one first.

## Choose the scope

Still in Vector or LSPosed, tap **Features Unlocker** and tick the apps it may act on. Vector's scope list and the module's own preset ticks should match (use **Tools > Scope Checklist** inside the app to see only installed targets on your phone).

Recommended scope:
- Features Unlocker (`uk.localresearch.oneuimodule2`, enable "Show modules" in Vector/LSPosed if hidden) to power the built-in **Spoof Check** screen (`:spoofcheck`), or the standalone check app (`uk.localresearch.oneuicheck`, source in [extras/oneui-check](extras/oneui-check/)).
- AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`) is on by default in the module and unlocks the Ask Bixby top pill, the My Collection bottom button (when Bixby and My Collection onboarding are completed), and the top Edit button via the `20271` AI version spoof.
- Good Lock and its modules (`com.samsung.android.goodlock`, `qstuner`, `app.homestar`, `multistar`, `systemui.lockstar`).
- Samsung Notes (`com.samsung.android.app.notes`), Gallery (`com.sec.android.gallery3d`), and SoundAlive (`com.sec.android.app.soundalive`).
- Clock and Weather (`com.sec.android.app.clockpackage`, `com.sec.android.daemonapp`) are on by default. Samsung Camera (`com.sec.android.app.camera`) is off by default in a separate experimental preset because spoofing One UI 10 or AI 20271 inside Camera can crash on non-S26 devices and older One UI builds.

Optional: **System UI** (`com.android.systemui`). Tick it if you want native **Samsung Headline** status bar live-activity pills (via `persist.debug.sysui.headline=true` and AI version `20271` inside System UI only, without running terminal `setprop`) and/or opt-in inline Gemma suggestions inside notifications. The version and model spoof never runs in System UI.

Do **not** spoof Galaxy Store or Settings. Settings can crash, and Galaxy Store may then offer apps that will not run. Samsung Account, Pay, Wallet, Knox, Find My Mobile and Google Play services are always blocked by the module, even if scoped.

## Restart the scoped apps

After changing anything, tap **Apply & restart** or force stop each ticked app (Settings > Apps > the app > Force stop) and open it again. For a quick check, the module logs `[OneUI10Spoof] <package>: ACTIVE ...` in Vector's logs.

If you ticked System UI, restart System UI once (`killall com.android.systemui` from a root shell). This restarts the interface, not the phone, and can interrupt wireless debugging. If Samsung Headline pills do not appear, check Good Lock > QuickStar to ensure ongoing indicator chips are not hidden, and make sure the source app has Live updates / promoted notifications allowed.

## Set up Gemma suggestions (optional)

1. Download `gemma-4-E2B-it.litertlm` (about 2.6 GB) from the litert-community page on Hugging Face: https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm (open "Files and versions"). The model is not part of this repository. Its listed licence is Apache 2.0. Use that exact file, not the other variants.
2. Put it in `/sdcard/Download/` (the phone's Downloads folder).
3. Open Features Unlocker > **System** > **Proactive Smart Replies & Gemma 4**.
4. Turn on the top **On / Off** master switch bar, tap **Notification access** to allow it, and tap **Suggestion notifications** to grant `POST_NOTIFICATIONS`.
5. Tap **Gemma 4 on-device model** > **Import .litertlm model from storage** and pick the file from Downloads. The app copies it into its own private storage (files over ~5 GB are refused). After that you can delete the copy in Downloads.
6. Go back and open **Allowed apps** to tick the chat apps whose notifications may be read.
7. Open **Gemma 4 on-device model** > **Test & benchmark Gemma** (first load can take 10 to 60 seconds; if Gemma fails or takes over 8 seconds, instant rules are used instead). You can also tap **Send live test notification** on the main Proactive Smart Replies screen to preview the One UI 9 quick-reply sheet right away.
8. By default, suggestions appear as safe **standalone cards** with zero System UI hooks. If you want in-notification Galaxy AI pills, enable **Inline notification replies (System UI hook)**, tick System UI in Vector/LSPosed, and restart System UI once. Use **CPU Safe Mode** if your phone's GPU driver struggles with Gemma 4.

## Battery

Gemma suggestions run in the background, so set the app to **Unrestricted**: Settings > Apps > Features Unlocker > Battery > Unrestricted. You can also limit use with quiet hours, a per-hour cap, debounce window, and "Only suggest while charging" under **Rules, gates & quiet hours**.

## Caveats

- **Use at your own risk.** Always keep a way to undo it (see Uninstall).
- **Tested on a Galaxy S26 Ultra on One UI 9.5 Beta.** Other devices and One UI builds may differ. Always restart System UI once after updating the APK so System UI loads the new hook code.
- **Avoid a KernelSU soft reboot while Galaxy Labs "Full folders" is on.** Turn that off first.
- Spoofing does not unlock features that need newer APKs.
- Do not spoof Galaxy Store or Settings.
- Model spoofing can upset Samsung Account, Galaxy Store, Wearable, Pay and warranty checks. Keep it off, or limit it to the test app and Good Lock.
- The official release is signed with the maintainer's key. Updates only install over a build if they are signed with the same key, so a build you sign yourself needs the official one uninstalled first. Uninstalling clears the module's settings.

## Uninstall

1. In Vector or LSPosed, untick the module (or untick System UI and the other scoped apps).
2. Force stop each scoped app. If System UI was ticked, restart System UI.
3. Remove the notification access grant if you gave it.
4. Uninstall the app: Settings > Apps > Features Unlocker > Uninstall, or `adb uninstall uk.localresearch.oneuimodule2`.
5. Delete any copy of the Gemma model you no longer want.

The module does not modify any system files, so removing it returns everything to normal.

## Optional flashlight / torch fix

Features Unlocker includes a built-in **Camera Assistant Torch Fix** manager under **System**. It checks your phone's `/system/cameradata/camera-feature.xml` read-only (no surprise root prompt on launch) and lets you **apply or remove the bind-mount live with zero reboot** in the global mount namespace, keeping DirtyFrag and temporary root intact. Permanent-root users can also install the persistent KernelSU/Magisk boot module or save the zip to flash manually. The standalone source and zip remain in [extras/torch-fix](extras/torch-fix/).

## Galaxy Phone & One UI Compatibility

Requires an unlocked bootloader, `arm64-v8a` CPU, Android 11+ (SDK 30+), KernelSU or Magisk, Zygisk, and a maintained LSPosed fork (such as JingMatrix LSPosed) or Vector.

| Device & One UI | Core Spoof & AI 20271 | Ask Bixby (AI Select) | My Collections | Samsung Headline | Gemma 4 Replies |
| --- | --- | --- | --- | --- | --- |
| Galaxy S26 series (One UI 9.5 Beta, Android 17) | Works | Works | Works with Samsung Memory APK + Memory Gemini | Works | Works |
| Galaxy S26, S25, S24, S23, Z Fold/Flip (One UI 9.0, Android 16) | Works | Needs Capture 6.3.50 + Bixby 5.0.10.86 (note: S26U Capture 6.3.50 can crash Screen Recorder on One UI 9.0) | Needs Android 17 (SDK 37) | Needs One UI 9.5 System UI | Works (8 GB+ RAM) |
| Galaxy S25, S24, S23, Fold/Flip, A-series (One UI 8 / 8.5 / 7.0) | Works | Capture 6.3.50 meets minSdk 35 (ROM quirks / Screen Recorder crash possible) | Needs Android 17 | Needs One UI 9.5 | Works (8 GB+ RAM) / rules fallback |
| Galaxy S23, S22, S21 (One UI 6.1, Android 14) | Works | Unavailable (Capture 6.3.50 requires Android 15 / SDK 35) | Needs Android 17 | Needs One UI 9.5 | Rules fallback / Gemma if 8 GB+ RAM |

## Changelog

- **4.9.9 (code 89)** Adapted bottom navigation to the visible list height and reduced motion during power saving. Fixed conflicting setup messages on Home and kept pending restarts visible.
- **4.9.8 (code 88)** Added read-only Call features and Galaxy Labs checks, translated search terms and the opt-in Auto portrait preview. Removed Samsung Internet’s developer menu from call search results. Added opt-in switches for call menus that depend on region: scam detection and caller check, call screening greeting and voicemail greeting. Added 1Root and OneSU by jonrazta89 to the root downloads, credits and setup notes. Moved the snow switch to the end of the toolbar menu.

- **4.9.7 (code 87)** Added independent shadows to the floating tabs and search button, improved their edges in dark mode and updated the Buy Me a Coffee icons.
- **4.9.6 (code 86)** Added per-app themes, a language picker, translated search, section shortcuts and clearer feedback when power saving or reduced motion pauses edge glow. Refined tab scrolling and Samsung blur on supported devices.
- **4.9.5 (code 85)** Fixed Home shifting sideways after search or a quick tab change.
- **4.9.4 (code 84)** Added floating search, two-pane app settings and adaptive dialogs.
- **4.9.3 (code 83)** Tripled the New Year fireworks and added a gold finale.
- **4.9.2 (code 82)** Added optional New Year fireworks for the opening week of 2027. They stop automatically on 7 January.
- **4.9.1 (code 81)** The title and menu gain rounded backgrounds as you scroll through settings, Smart Replies, compatibility checks and logs. They follow the current page when you go back or change log views.

- **4.9.0 (code 80)** adds saved setups, favourite switches, a feature tour, local file checks and verified APK installation through Android. Full requests the Android package installer permission for this action.
- **4.8.24 (code 79)** aligns Apply and restart actions and adds context to the warnings for system-wide XML changes.

- **4.8.23 (code 78)**: Completely deletes the floating Proactive Assistance popup overlay (`ProactivePopupController.java`, `proactive_floating_popup` preference/backup/bug-report plumbing, `EXTRA_PROACTIVE_POPUP` bridge extras, and `Test proactive popup` UI button), keeping in-notification Proactive Assistance chips (`ProactiveSysUiChips`, `Ranking.getNudgeActions`, Gemini API key integration), native SmartSuggestions / Now Nudge lift, cleaner `v4.8.22` restart buttons, and 3-tab Full navigation intact. Play stays isolated and exact 7 Full / 3 Play permissions are unchanged.
- **4.8.22 (code 77)**: Removes the animated outer glow from all Restart and generic Home setup utility buttons (`SettingsActivity` floating bar, `FlavorUiBridge` Home pending-restart and primary setup buttons, `FeatureHubFragments` and `HeadlineSubFragment` `Restart System UI now` rows), keeping in-app glows strictly on genuine Gemini/AI controls and `Preview glow`.
- **4.8.21 (code 76)**: Simplifies the Full edition into three bottom tabs (`Home`, `Features`, `Settings`) with an auto-collapsing 3-step setup checklist on Home, 9 Samsung-app feature sub-menus with everyday-top / Advanced-bottom layout and contextual download rows, a 4-category official HTTPS Download Hub, a slim top toolbar, and a clean 5-row Settings hub.
- **4.8.20 (code 75)**: Adds opt-in System UI-hosted One UI 9.5 glowing **Floating Proactive popup** (`ProactivePopupController`, `K_PROACTIVE_FLOATING_POPUP`, off by default, zero extra permissions, Full-only, Keyguard/AoD/IME/blocked-app suppressed) + one-tap `Test proactive popup` button; locks `sysui_nudge_gus_test` strictly to `GUS_SELF_TEST_ID` (`4815`) with private `RECEIVER_NOT_EXPORTED` ACK toast; upgrades December snow to continuous 120 FPS touch-interactive micro-snow (`12,000-24,000` flakes via batched `drawPoints`, touch vortex, drift carving, avalanche relaxation, app-wide ledges + floor snowbank); polishes navigation with a bolder `44sp` OneUi Pro hero title, beginner-friendly Home sub-menus (**Start here**, **AI, Glows & Proactive**, **Camera, Gallery & Apps**, **System & Advanced**), and complete official Full-only **Modules & downloads** links; fixes `com.samsung.android.sbrowser.automation.API_VERSION` lookup, all 5 Bixby `5.0.20.14` browser bridge class targets + `modelBrandName`, `updateTaskAutomationMode()`, and `SmartSuggestionsAiLift` `NOW_NUDGE_VERSION >= 3`. Play purity and exact 7 Full / 3 Play permission lists are unchanged.
- **4.8.19 (code 74)**: Scopes status-bar Headline glow strictly to Samsung's `AgentAutomationEffect` AI-agent design (Media, Call, Timer, Sports, and generic pills ALWAYS return `NONE` and preserve stock Samsung `1.3dp` `HeadlineAccentRing`; `Google Energy glow (Gemini & Nudge)` targets Proactive/Now Nudge chips and Google/Gemini Headline pills only; off-by-default `Headline pill AGSL glow (test)` mounts `HeadlineOuterGlowOverlayView` behind `ComposeView` with `3.8dp` pad, `0.042` thickness, `3.0-5.5px` blur strictly on AI agent/automation pills); adds in-app glowing hero pill buttons (`AiGlowButtonFrame` + flavor-isolated `InAppButtonGlowProvider`) with soft diffuse Ask Gemini blue/cyan/lavender outer aura (`Style.GEMINI`) on Gemini/Proactive AI actions and Samsung Music 16.2.47.3 AGSL outer glow (`Style.MUSIC`, Full; original `AiPresenceEffectView` in Play) on Apply / Restart System UI / Preview buttons, honouring `K_EDGE_GLOW` and pausing on screen off, Reduce Motion, and Battery Saver; adds a one-tap Gemini API key button inside Proactive Assistance. Play purity and exact 7 Full / 3 Play permission lists are unchanged.
- **4.8.18 (code 73)**: Links opt-in Proactive Assistance chips to your saved Gemini API key (via `GeminiAuthStore`, `GeminiFallbackClient`, `AiRouter.generateReplies` / `generateActions`, and signature-protected `SysUiBridge`, with on-device Gemma 4 / extractor / rules fallback and content-hash dedupe), rendering real Gemini-assisted reply and action chips (`reply`, `route`, `link`, `event`, `reminder`, `copy`, `dial`) with OneUi Pro's `sparkle_vec` icon natively via `Ranking.getNudgeActions` in One UI 10 ZZLF `NudgeEnergyEffectView` 16-stop `GoogleColors` AGSL glow (direct `RemoteInput` send on reply tap with clipboard fallback, plus `ProactiveSysUiChips` fallback); also fixes lock-screen Now Bar AGSL glow to hug the centred `nowbar_cardview_background` / `NowBarMediaCardView` / `card_stack_container` pill instead of the full-width wrapper and hide immediately during AoD/Doze (`Display.STATE_ON` + `StatusBarStateControllerImpl.setIsDozing`). Zero keys or network calls inside System UI, hard-deny enforced on both sides, Play edition stays zero-hook, and the exact 7 Full / 3 Play permission lists are unchanged.
- **4.8.17 (code 72)**: Adds opt-in Music 16.2.47.3 AGSL glow for the lock-screen Now Bar and status-bar Headline pills (with crisp Pass 2 feathered blur tuned from `0.015`, optional squircle path, touch pass-through, and screen-off / AoD / Reduce Motion / hidden-pill pausing), opt-in native Google Energy (`AutomationEnergyEffectView`) glow on active Headline pills and native Gemini/Google 4-colour glow on Proactive Assistance / Now Nudge chips (`NudgeEnergyEffectView` + `ProactiveSysUiChips`), fixes `Ranking.getTextNudges` to return `Notification.Action`, updates One UI 10 ZZLF Gemini Live System UI hooks (`BarRune`, `NotiRune` agent effect, `AllowedOngoingActivityListManager.isRonAgentApp`, working independently of the Headline hook switch), and fixes the System UI `*Rune` startup `<clinit>` cycle by deferring checks until after `SystemUIInitializer.init` with `BasicRune` primed first. All switches default to off. The Play edition stays free of System UI hooks and shader assets. The Full permission list is unchanged.
- **4.8.15 (code 70)**: Adds an opt-in Gemini API fallback for Smart Replies using only a user-supplied key, an opt-in System UI GUS nudge test hook with selectable `nudge_type`, in-app Guiding Light and Google nudge glow preview presets, clearer PAC Gemini readiness copy, an opt-in Bixby browser bridge scoped to `com.samsung.android.bixby.agent`, and a sentence-case Proactive assistance Quick Panel tile. New switches default to off. The Full permission list is unchanged.
- **4.8.14 (code 69)**: Adds opt-in Proactive Assistance (OneUi Pro) on-device suggestion chips, a Quick Panel tile, Bixby web automation reporting, PAC Google provider policy, and Persian localisation. The three new switches default to off. The Full permission list is unchanged.
- **4.8.13 (code 68)**: Apps → Gemini Live now reports Gemini Understander read-only, including the 20 KB stub, SDK 37.2 and Personal Context checks. An opt-in Google app model spoof preset (`gemini_agent`) defaults to off, skips One UI 10 / SEP version spoofing for the Google app, and never scopes Understander for Samsung floating features. Samsung Pass stays blocked. The same page adds an in-app Headline lighting preview (Off by default) and an opt-in Gemini Live in Headline switch that asks System UI for `SEC_FLOATING_FEATURE_COMMON_SUPPORT_AI_AGENT`, forces `NotiRune.NOTI_ONGOING_GEMINI_DEMO`, and matches the Google Live ongoing notification when the Headline hook is also on. The Headline hook also forces `NotiRune.NOTI_ONGOING_ACTIVITY_BIXBY_AUTOMATION_EFFECT` on, while `persist.debug.block_headlin_bixby_automation_effect=false` stays unchanged. System UI Headline pills stay untouched. The Full permission list is unchanged.
- **4.8.12 (code 67)** — Added a one-time update summary. Increased December snowfall by about 50%, with a limit of 450 falling flakes on wide screens.
- **4.8.11 (code 66)** — Setup & downloads now checks ZygiskNext and Vector automatically when opened. On phones that hide module information, turn on **Check modules with root** and approve the read-only check in your root manager. This option defaults to off. The check reads the two modules' metadata and flags and looks for their daemons. A running daemon alone does not confirm that hooks are working in a particular app. Unknown status is not a reason to reinstall.

- **4.7.1 (code 46)** uses brighter Samsung blues for primary actions, lengthens sparkle cycles and adds links in About. My Collections AI can send a manually entered text prompt to Gemini, Claude or OpenAI with your own provider key. This is separate from Gallery and does not read collection items. Special thanks to [Fahad Ali Javed](https://x.com/fahadalijaved) and [Josh Skinner](https://x.com/thatjoshguy).
- **4.7.0 (code 45)** adapts headings, navigation labels and list clearance to the visible window, keyboard and font size. Floating controls refresh Samsung live blur when you return to the app. Reduce transparency and unsupported devices get opaque surfaces. See [interface guidelines](DESIGN.md).
- **4.6.6 (code 44)** adds an optional Gen video tab in Apps → Gallery for Samsung Photo Editor 4.0.12.0 (401200100). Restart Photo Editor and open a photo in Gallery → Photo assist. The tab uses the existing editor controls and leaves collage mode and service eligibility unchanged. Generation may incur charges.
- **4.6.5 (code 43)** restores both enabled and visible states for the Shorts button in Gallery 16.0.00.47. Switch on Apps → Gallery → Gallery selection menu, restart Gallery, then select 5–30 items. Recompose is inside Photo assist → Adjust. The Gen video link opens Samsung’s settings page. This Gallery build always reports its video list action unavailable, so the ineffective list flag has been removed.
- **4.6.4 (code 42)** adds an optional **Gallery selection menu** to Apps → Gallery. The first test on Gallery 16.0.00.47 exposed the Shorts icon. See 4.6.5 for the button fix and Gen video result. Other Gallery versions keep their original behaviour. The same screen adds Galaxy AI links. Shorts opens the Samsung AI list. Gen video opens the editor’s own settings page when available. Recompose opens Gallery and shows where to look in Photo assist. Search recognises Gen video and GenVideo. These links do not change Samsung Settings, grant service access or start generation.
- **4.6.3 (code 41)** adds three opt-in switches (all off by default): **Samsung Internet developer menu** (`shouldDisableDebugSettings` hook in `com.sec.android.app.sbrowser`, with `GalaxyLabsOverlapHelper` monitoring for `browser.developer`), **Create Movie (experimental)** (`SEC_FLOATING_FEATURE_GALLERY_SUPPORT_STORYEDITOR=3` in Gallery for `SUPPORT_CREATE_MOVIE`, separate from Zoom Enhancer), and **Weather Personal Data Engine (PDE)** (`ProfileFeaturesInfo.getSupportPDE()` in `com.sec.android.daemonapp`, requiring Personal Data Intelligence). HoneyBoard Refine voice input, Samsung Health Mood Analysis, and carrier-gated Scam / Fake Call Detection remain held safely pending gate verification.

- **4.6.2 (code 40)** adds opt-in **Camera Open Gate (`1920×1440` normal lens)** merged into `TorchFixHelper`'s single `/system/cameradata/camera-feature.xml` bind-mount alongside the opt-in `SUPPORT_OPEN_GATE` Camera hook (zero mount collision, model spoof stays off), **Document Scan Pro Scan** (`com.samsung.android.app.vex.scanner`), experimental Gallery **`SUPPORT_SMART_LASSO_AND_ERASER`** and **`SUPPORT_SEARCH_RESULT_SUMMARY`** switches (all off by default, separate from Zoom Enhancer), and `GalaxyLabsOverlapHelper` monitoring for `camera.opengate` / `camera.proscan`. Samsung Keyboard Refine voice input remains on hold pending visibility-gate verification.

- **4.6.1 (code 39)** adds Zoom Enhancer crash-risk warnings, restore prompt and independent Gallery recovery; safe Beta 3 XML/hook parity (61 tags including `STELLA`, `3DPHOTO_GS`, `FRAMEWORK_CONFIG_AI_VERSION`, `BIXBY_BARGEIN_FUNC`); opt-in **Record calls in other apps (CSC)** and **Shorts region override** switches (both off by default, Dialer kept AI-safe); deduplicated Galaxy-Labs-simple menus; and hardened local Apps search (null-safe word-prefix matching, saved filter state, fixed `Selected` cross-highlighting).

- **4.6.0 (code 38)** opens with an app directory, moves advanced controls off the main screen, adds Gallery and Gemini Live checks and removes the universal minimum version for Expert RAW. The Full and Preview app IDs and saved settings are unchanged.

- **4.5.0 (code 37)** recognizes OneSU Samsung and adds optional Shizuku app stops and verified, reversible Permanent unlocks in the Full edition.

- **4.1.1 (code 29, local)** adds a Samsung Health route guide and three off-by-default switches in Now Suite → More Now brief options for audio, weather in the large widget and navigation to the selected card.

- **4.1 (code 28, local)** adds two optional app switches, Memory AI and Vector shortcuts, offline Gemma note tools and passive capability diagnostics.

- **4.0 (code 27)**: Complete **SESL9 (Samsung One UI 9)** total UI rebuild on `tribalfs/sesl-androidx` + `tribalfs/sesl-material-components-android` with Gradle 9.6.1 / AGP 9.5.3 / Android SDK 37.0, native One UI 9 Color Palette (`meta_998_sesl_app.xml`), collapsing `AppBarLayout` + `CollapsingToolbarLayout`, `SeslSwitchBar`, floating `BottomNavigationView`, `PreferenceFragmentCompat` rounded groups, and anti-clutter Samsung Settings sub-pages across `SettingsActivity`, `SuggestionsSettingsActivity`, `SpoofTestActivity`, and `SuggestionSheetActivity`. Folds in all v3.3 engineering upgrades: zero-`su` `/proc/self/mountinfo` Incremental-FS (IncFS) Vector safeguard with `adb install --no-incremental -r` recovery, expanded DEX-level AI flags for Now Suite (`smartsuggestions`, `dressroom`, `rubin.app`), Samsung Health (`shealth`), and Voice Recorder (`voicenote`), Live XML Patcher v4.0 (`GalaxyAI-FloatingFeature-Fix-v4.0.zip`), and strict 4-permission manifest enforcement.
- **3.2 (code 25)**: Fixed `AWESOME_INTELLIGENCE` `getInt()` leakage for Bixby 5.0.10.86 on Galaxy A-series, added zero-`su` Live Ask Bixby 3-Gate Diagnostics, and added Galaxy A-series `sep_lite` / `sep_lite_new` auto-detection & Scope Checklist completeness.
- **3.1 (code 24)**: Added One UI 9.5 HD Linear-Motor Haptics Engine (`OneUiHaptics`), expanded Call Assist / Live Translate / Customization Service / Video AI coverage and 27-tag Live XML Patcher, and aligned dialog/checklist button rows.
- **3.0 (code 23)**: Major usability, Galaxy AI coverage, and System UI stability release. Added 1-tap **Auto-set up for my phone**, **One-Stop Setup & Downloads**, installed-only **Scope Checklist**, **Companion APK Compatibility Matrix**, dimmed unsupported rows with opt-in **Manual override (advanced)**, accurate **Port ROM mismatch detection**, built-in **Live Zero-Reboot Galaxy AI XML Patcher**, **Health Assist**, **Now Brief / Now Nudge / Ambient Wallpaper**, **Call / Browsing / Interpreter / Video AI**, **Samsung Core Services (SCS)**, **Bixby Voice Wakeup**, **Creative Studio (Sketchbook)**, **Photo Remaster**, **Ask Bixby A-series fix**, **Live Hook Log Viewer**, **JSON settings backup & restore**, and the 5-part System UI ANR / Honeyboard / SmartCapture / Gemma 4 RAM stability overhaul.
- **2.20 (code 22)**: Enhanced Bug & APK Diagnostic Report logging both `COMMON_CONFIG_AI_VERSION` and `FRAMEWORK_CONFIG_AI_VERSION`, Writing/Transcript/Bixby and Photo Assist switch states, system-property Android release/SDK values, missing vs failed package lookup distinction, and clearer scope/log caveats.
- **2.19 (code 21)**: Added Writing Assist, Transcript Assist & Bixby A-series AI-safe floating-feature flags, Photo Assist & Object Eraser (`Visual Cloud Core` & `AI Core`), earliest One UI 3.1+ (`minSdk 30`) AI-safe version-spoof protection, Galaxy AI screen-edge aurora glow, and clear Real ROM vs Spoofed AI status display.
- **2.18 (code 20)**: Replaced top tabs with **Features** and **Apps** tabs.
- **2.17 (code 19)**: Complete One UI 9 visual redesign, opt-in **Samsung Headline** with `SysUiCrashGuard` crash-loop circuit breaker, built-in **Camera Assistant Torch Fix v2.1**, and optional **Galaxy AI Object Eraser**.
- **2.16 (code 18)**: Renamed to **Features Unlocker**, isolated experimental Samsung Camera preset, added built-in **Spoof Check** (`:spoofcheck`), auto-restart prompt, opt-in Bug & APK Report collector, and manual GitHub Releases OTA checker.
- **2.15 (code 17)**: Added native **Samsung Headline** System UI toggle (`persist.debug.sysui.headline=true`, AI `20271` inside System UI).
- **2.14 (code 16)**: Added AI Select / Samsung Capture (`com.samsung.android.app.smartcapture`) default-on preset.
- **2.13 (code 15)**: Added Samsung AI floating-feature spoofing (`20271`) and SoundAlive preset.
- **2.12 (code 14)**: Fixed One UI 9.5 Beta 2 Highlights pill alignment, Gemma `CloseGuard` lifecycle race, time-aware reply prompts, and expanded optional device identity spoofing.
- **2.9 (code 11)**: Added `CalendarGate` and `CardDedupe`.
- **2.8 (code 10)**: Added `ConversationGate` and System UI process guard.
- **2.4–2.7 (codes 6–9)**: On-device Gemma 4 via LiteRT-LM, direct reply sending, Highlights smart-reply pills, and quick-reply bottom sheet.

## Contributing

Issues and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md) and [BUILD.md](BUILD.md). If you are an AI coding agent, start with [AGENTS.md](AGENTS.md). Third-party licences (including `tribalfs/sesl-androidx`, `tribalfs/sesl-material-components-android`, and LiteRT-LM) are noted in [licences/](licences/).

Special thanks to [Project Cipher and DaManMikey](https://web.telegram.org/a/#-1003155530643).
