# Shared Android interface

Features Unlocker and ScreenRig use the same defaults for new screens.

- Use SESL DayNight, neutral monochrome actions (#242426 in light mode and #F1F1F3 in dark mode), solid or tonal selected states without blue outlines, calm canvas colours and borderless 26dp groups. Use the One UI icon set, 24dp leading symbols, a readable title and a wrapping secondary line. Give tappable controls at least 48dp and two-line rows room to grow from 72dp. Localise the visible label and accessible name together.
- Keep key tasks on the first screen. Put related options in one group. Use a short title, a Back action and an overflow menu on each detail page. Preserve the selected tab and the editing state as the window changes.
- Use a floating tab bar on phones. Switch to a drawer on large screens. Fit the editor to the measured content width after the drawer and cutouts. Keep the canvas alongside its tools when both fit. Short windows and enlarged text get compact headings and scrolling controls.
- Apply Samsung live blur to floating navigation, contextual overlays, sheets and dialogs. Use a nearly opaque rounded surface for overflow menus with blur disabled. Keep cards and content solid. Use opaque surfaces if blur is unavailable or the user reduces transparency. Keep icons and text sharp.
- Count the status bar, display cutout, bottom navigation, keyboard and visible banner once. Allow scrolling behind a floating surface and leave room for the last action to clear it. Check phone, cover display, unfolded, split window, dark mode, large type, German and RTL layouts before release.

- Keep app icons and status indicators in colour. Use one equal-width icon toolbar per editing surface, with state conveyed by weight and contrast. Group mutually exclusive choices on a single track. Place playback next to the preview and trim directly on filmstrip thumbnails.
