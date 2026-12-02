# Camera Assistant flashlight flag

A small KernelSU (or Magisk) module that turns the torch back on by setting one Camera Assistant flag. It is **not** part of the Vector / LSPosed spoof APK, and it does not change that APK.

## What it fixes

On a Galaxy S26 Ultra running One UI 9.5, the stock `/system/cameradata/camera-feature.xml` does not include:

```xml
<local name="SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT" value="true"/>
```

Without that flag, the flashlight / torch may not work. This module adds the line to a copy of **your phone's own** `camera-feature.xml` and bind-mounts the copy over the system file at boot. Nothing else in the file is changed.

It is a companion to the One UI 10 spoof module, but the spoof APK itself never writes to system files. The flag is also missing on stock One UI 9.5 Beta 1 and Beta 2, so this is not a revert of a line the spoof removed.

## Why bind-mount?

An earlier v1 tried KernelSU magic-mount (`system/cameradata/camera-feature.xml` inside the module). That did not apply on the KernelSU setup this was tested on. v2 bind-mounts the patched file from `post-fs-data.sh` instead, and does not rely on magic-mount or a metamodule. This published v2.1 keeps that bind-mount, but builds the patched file on the device so the same zip can be used on other Galaxy models.

## Install

Use at your own risk. You need a rooted Galaxy phone with KernelSU or Magisk.

1. Use the ready zip, `camera_feature_flashlight-v2.1.zip`, or build it with `./pack.sh`.
2. Copy the zip to the phone.
3. In KernelSU (or Magisk) > Modules, install the zip.
4. Do a **full restart**, not a KernelSU soft reboot.
5. Check the torch.

To remove it, disable or delete the module in KernelSU (or Magisk) and do another full restart. The stock `camera-feature.xml` is then used again.

If you already have `camera_feature_flashlight` v2 installed, v2.1 sets the same flag. The difference is that v2 shipped a patched copy of one S26 Ultra file, while v2.1 patches whatever file is on the phone. You can install v2.1 over v2, or leave v2 as it is.

## Files

- `module/module.prop`, `customize.sh`, `post-fs-data.sh` — the module source
- `pack.sh` — packs those three files into the flashable zip
- `camera_feature_flashlight-v2.1.zip` — ready to install

A log is written to the module directory as `mount.log` after boot, which is useful if the torch still does not work.

Licence: Apache 2.0, the same as the rest of this repository.
