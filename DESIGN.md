# Shared Android interface

Features Unlocker and ScreenRig use the same defaults for new screens.

- Use SESL DayNight, neutral monochrome actions (#242426 in light mode and #F1F1F3 in dark mode), solid or tonal selected states without blue outlines, calm canvas colours and borderless 26dp groups. Use the One UI icon set, 24dp leading symbols, a readable title and a wrapping secondary line. Give tappable controls at least 48dp and two-line rows room to grow from 72dp. Localise the visible label and accessible name together.
- Keep key tasks on the first screen. Put related options in one group. Use a short title, a Back action and an overflow menu on each detail page. Preserve the selected tab and the editing state as the window changes.
- Use a floating tab bar on phones. Switch to a drawer on large screens. Fit the editor to the measured content width after the drawer and cutouts. Keep the canvas alongside its tools when both fit. Short windows and enlarged text get compact headings and scrolling controls.
- Apply Samsung live blur to floating navigation, contextual overlays, sheets and dialogs. Use a nearly opaque rounded surface for overflow menus with blur disabled. Keep cards and content solid. Use opaque surfaces if blur is unavailable or the user reduces transparency. Keep icons and text sharp.
- Count the status bar, display cutout, bottom navigation, keyboard and visible banner once. Allow scrolling behind a floating surface and leave room for the last action to clear it. Check phone, cover display, unfolded, split window, dark mode, large type, German and RTL layouts before release.

- Keep app icons and status indicators in colour. Use one equal-width icon toolbar per editing surface, with state conveyed by weight and contrast. Group mutually exclusive choices on a single track. Place playback next to the preview and trim directly on filmstrip thumbnails.

## One UI 9.5 scrolling and glass

[OneMusic at d06e123](https://github.com/fahadalijaved/OneMusic/tree/d06e12311d25605920754a62d96f4c8566baca2b) is the interaction reference. Use the app’s own SESL9 views and Samsung icons. Keep the drawer fixed and limit the reading column to 860dp.

- Move the floating tabs and their action together after 400dp of downward scrolling. Bring them back on reversal, at the end of the page or after 300ms at rest. Leave the measured tab area in place so the page and preview keep their size.
- If power saving starts, Android disables animation or the window changes during a swipe, cancel the movement and restore the whole row. Restore the background fade in the same frame. Keep the measured content inset unchanged.
- Check the [OneMusic interruption case](https://github.com/fahadalijaved/OneMusic/blob/f5ad20ca8f2a999e7d9fd936c35247d043e0dfc6/app/src/main/java/com/fahadali/onemusic/ui/common/Presence.kt) in both directions. Use the existing SESL components for page changes. Skip the optional fade and slide in power saving mode.
- Use the native SESL Go to top control on long pages. Allow a 52dp area above the measured bottom inset. Show it after scrolling back 10dp or reaching the end. Leave short lists and shallow split windows clear.
- Keep the two live blur treatments separate for the tab bar and the round action. Check the solid fallback, light and dark modes, enlarged dialog messages, touch exploration and disabled animation.
- Check a long swipe, reversal and pause. Repeat during an active search and with a pending restart. Check the last action with the keyboard open and closed.

## Scrolling page titles

- Keep the real SESL 9 toolbar, Back button, menu, focus and touch bounds in place. The two pill backgrounds are decorative. Leave static tools, sheets and full-screen canvases alone.
- Use the vertical page scroll, with the last 40dp of an expanded title collapse feeding the same transition. The title backing rises 6dp as both surfaces fade in. At the same position, a reverse swipe should show exactly the same frame. Fit the transition to short lists.
- Measure the title and actions again when they change. Allow 12dp at the edges and 8dp between groups. Where two backings would crowd a long label, use one. Mirror the placement for right-to-left text.
- Keep the centre behind the toolbar opaque and preserve each page's scroll range. Use the existing DayNight glass and solid fallback. When system animations are disabled, change state immediately.
