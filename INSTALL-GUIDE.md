# Set up OneUi Pro

[Get the latest Full APK](https://github.com/FranklyCreative/OneUI10-Spoofer-and-Proactive-Smart-Suggestions/releases/latest)

Start here after installing Full. Updates use the same Full package. Keep it installed to preserve settings. Preview is a separate app.

## 1. Check root access

For actions that need root, use the active root manager on an already rooted phone. Only grant Superuser to a build you trust. It gives the app broad, persistent access until revoked.

### Using 1Root

[1Root by jonrazta89](https://github.com/jonrazta89/1Root-S26/releases) supports specific Samsung builds, including some Galaxy S26 models. It can crash, wipe or damage a phone, so back up first and use it at your own risk.

1. Install [OneSU](https://github.com/jonrazta89/OneSU/releases), Shizuku and 1Root.
2. Start Shizuku and allow 1Root when asked.
3. Open 1Root and keep the **Auto** profile. Only pick a profile yourself if it matches your exact build.
4. Start the process, then check OneSU for root access. If 1Root shows **PARKED**, check OneSU before restarting.
5. In OneSU, grant Superuser to OneUi Pro.

Root from 1Root ends when the phone restarts, so run it again after each restart.

### Grant access

In BakaSU, tap **Superuser → Search Apps → OneUi Pro**. Check for `uk.localresearch.oneuimodule2`, without `.preview`. On **App Profile**, turn on **Superuser**. Confirm if prompted. You can revoke it on this same screen.

Return to the first page of **⋮ → Installation guide** and tap **Check root access**. Your manager may ask you to approve the request. The check reads only the app’s current user ID. It collects no logs. On older versions use **Apps → AI Select → Check root access**.

- **Root access verified** means OneUi Pro has root in this session. Continue to Vector separately.
- **Root check incomplete** means you should check the active manager for a pending request, the Full app grant and a running root session. If BakaSU shows only **Home** and **Settings**, check manager compatibility first. Return here and tap **Check again**.
- **Skip** the check with **Next** if you only need the module. Opening the guide never requests access or roots your phone.

<img width="420" alt="Superuser, app selection and permission switch in BakaSU" src="source/app/src/full/res/drawable-nodpi/tour_install.gif">

## 2. Enable OneUi Pro

In a working Vector installation, tap **Modules → OneUi Pro** and turn on the switch at the top right. For manager information see **Tools → Setup & verification → Setup & downloads**.

<img width="420" alt="Open the module and enable OneUi Pro" src="source/app/src/full/res/drawable-nodpi/tour_module.gif">

## 3. Choose the apps you need

Tap the filter beside **Search apps**. Show **System apps** and **Other modules**. If necessary clear **What the module asks for**. Select **OneUi Pro** for the built-in check. For Photo Assist also select **Gallery** and **Photo Editor**. Leave banking and sign-in apps out.

<img width="420" alt="Filter the app list and select the apps required by the feature" src="source/app/src/full/res/drawable-nodpi/tour_scope.gif">

## 4. Verify the module

Reopen OneUi Pro and tap **Tools → Setup & verification → Verify module**. Look for **Built-in Hook Active: YES**. If it says NO, check the module switch and the OneUi Pro entry in Vector. This check covers OneUi Pro itself. It cannot confirm that another app supports a particular feature.

<img width="420" alt="Open Verify module in Tools" src="source/app/src/full/res/drawable-nodpi/tour_setup.gif">

## 5. Try one feature

Open **Apps → Gallery → Photo Assist**. Use one module per feature. Save your edits before restarting Gallery and Photo Editor.

[Download Galaxy Labs from Eddie’s GitHub releases](https://github.com/erikhoevik/Galaxy-Labs-Releases/releases/latest). This companion is optional. Expand **Assets** and select **app-release.apk**. If you use both apps, check **Apps → Feature sources** before enabling the same feature twice.

<img width="420" alt="Choose Photo Assist in Gallery settings" src="source/app/src/full/res/drawable-nodpi/tour_switch.gif">

### Camera

In **Vector → Modules → OneUi Pro**, select **Camera** for video or **Samsung Document Scan** for ProScan. If another module manages Camera, turn its overlapping options off first.

1. Open **OneUi Pro → Apps → Camera**. Choose the features you need.
2. Save any recordings and tap **Restart Camera**. The separate Camera preset and live XML patch are unnecessary for these video switches.
3. Select the rear 1× camera. For **Open Gate**, choose **More → Pro video → Open Gate**. Check the clip details for 1920 × 1440 at 30 fps.
4. For **24 fps**, choose **More → Portrait video → Video size** and choose **FHD → 24**. Samsung may label it **24 Cinematic**. Cinematic look also requires HDR video off. Check the saved frame rate before relying on it.

The in-app recording profiles target the Galaxy S26 Ultra SM-S948B on S948BXXU7ZZLF with Samsung Camera 17.5.02.1. If a switch is unavailable, read its compatibility note before changing other settings.

## 6. Jump to a switch

Tap the magnifying glass and search for Photo Assist. Select the result to see the switch highlighted. You can also search for Tools and System settings. Reopen this guide from the three-dot menu.

<img width="420" alt="Jump to a switch" src="source/app/src/full/res/drawable-nodpi/tour_search.gif">
