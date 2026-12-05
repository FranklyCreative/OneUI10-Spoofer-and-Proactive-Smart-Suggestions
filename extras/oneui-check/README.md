# One UI version check (`uk.localresearch.oneuicheck`)

A tiny, zero-permission companion test app for verifying that **One UI 10 Spoofer** (`uk.localresearch.oneuimodule2`) is active and spoofing values in scoped processes.

## What v2.0 checks

- **One UI & Platform Version:** `SystemProperties` and `SemSystemProperties` (`ro.build.version.oneui`, `ro.build.version.sep`), `Build.VERSION.SEM_PLATFORM_INT`, `/system/bin/getprop`, and `PackageManager.hasSystemFeature("com.samsung.android.oneui.version.100000")`.
- **Samsung Galaxy AI Floating Features:** `SemFloatingFeature` / `FloatingFeature` readings for `SEC_FLOATING_FEATURE_COMMON_CONFIG_AI_VERSION` (target `20271`) and `SEC_FLOATING_FEATURE_COMMON_DISABLE_NATIVE_AI` (`false`).
- **Device Identity & Optional Model Spoof:** `Build.MODEL`, `ro.product.model`, `getprop ro.product.model`, `ro.product.marketname`, `ro.config.marketing_name`, `Settings.Global`/`Settings.System` `device_name`, `Build.DEVICE`, `Build.PRODUCT`, `ro.boot.em.model`, and `ro.product.model_for_attestation`.
- **Copy report & Refresh:** Copy the full diagnostic readout to the clipboard for troubleshooting or refresh values in place.

## How to use

1. Download `One-UI-version-check-v2.0.apk` from the [Releases](../../releases) page and install it.
2. Open **Vector** (or LSPosed) > **Modules** > **One UI 10 spoof**, and tick **One UI version check** (`uk.localresearch.oneuicheck`) in scope.
3. Open the module settings app, make sure the **Test app (One UI version check)** preset is ticked, and tap **Save**.
4. Force stop **One UI version check** if it was already open, then reopen it.

## Signing certificate note

Version 2.0 is signed with the same official project certificate as `oneuimodule2` (`e10deba638d15a20e197076723431dcf33124bbdded4f5b5b859000c3761a4af`). If you previously installed v1.0, uninstall v1.0 first before installing v2.0.
