package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;
import androidx.preference.SwitchPreferenceCompat;

/** Resolve only an app already named by the row. Keep adaptive artwork and its own colours. */
final class InstalledAppIcons {
    private InstalledAppIcons() {}

    static final String CLOCK = "com.sec.android.app.clockpackage";
    static final String WEATHER = "com.sec.android.daemonapp";
    static final String BIXBY = "com.samsung.android.bixby.agent";
    static final String KEYBOARD = "com.samsung.android.honeyboard";
    static final String PHONE = "com.samsung.android.dialer";
    static final String MEMORY = "com.samsung.android.app.memory";
    static final String PAC = "com.samsung.android.pac";
    static final String SMART_VIEW = "com.samsung.android.smartmirroring";

    static Drawable installed(Context context, String... packages) {
        PackageManager pm = context.getPackageManager();
        for (String name : packages) {
            if (name == null || name.isEmpty()) continue;
            try {
                ApplicationInfo app = pm.getApplicationInfo(name, 0);
                if (hasIcon(app.icon)) {
                    Drawable icon = pm.getApplicationIcon(app);
                    if (icon != null) return icon;
                }
                // Some apps only declare their icon on the launcher activity or alias.
                Intent intent = pm.getLaunchIntentForPackage(name);
                if (intent == null || intent.getComponent() == null
                        || !name.equals(intent.getComponent().getPackageName())) continue;
                ActivityInfo activity = pm.getActivityInfo(intent.getComponent(), 0);
                if (hasIcon(activity.icon)) {
                    Drawable icon = pm.getActivityIcon(intent.getComponent());
                    if (icon != null) return icon;
                }
            } catch (PackageManager.NameNotFoundException | RuntimeException unavailable) {
                // Hidden, uninstalled or replaced while this screen is open.
            }
        }
        return null;
    }

    private static boolean hasIcon(int id) {
        return id != 0 && id != android.R.drawable.sym_def_app_icon;
    }

    static Drawable resolve(Context context, String... packages) {
        Drawable icon = installed(context, packages);
        if (icon != null) return icon;
        int fallback = packages.length == 0 ? R.drawable.ic_oui_apps_outline : fallback(packages[0]);
        return SeslDesignHelper.tintedIcon(context, fallback, R.color.oneui_text_primary);
    }

    static void bind(Preference row, String... packages) {
        row.setSingleLineTitle(false);
        row.setIconSpaceReserved(true);
        row.setIcon(resolve(row.getContext(), packages));
    }

    static void bind(View row, String name) {
        ImageView image = row.findViewById(R.id.row_icon);
        image.setImageDrawable(resolve(row.getContext(), name));
        image.setVisibility(View.VISIBLE);
    }

    // The notification lists can contain hundreds of entries. Only load visible rows.
    static SwitchPreferenceCompat appSwitch(Context context, String name) {
        SwitchPreferenceCompat row = new SwitchPreferenceCompat(context) {
            private Drawable icon;

            @Override public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
                super.onBindViewHolder(holder);
                ImageView image = (ImageView) holder.findViewById(android.R.id.icon);
                if (image == null) return;
                if (icon == null) icon = resolve(context, name);
                image.setImageDrawable(icon);
                image.setVisibility(View.VISIBLE);
            }
        };
        // Keep SESL's icon frame visible even before the first bind.
        row.setSingleLineTitle(false);
        row.setIconSpaceReserved(true);
        row.setIcon(fallback(name));
        return row;
    }

    static int fallback(String name) {
        if (name == null) return R.drawable.ic_oui_apps_outline;
        switch (name) {
            case CLOCK: return R.drawable.ic_oui_time;
            case WEATHER: return R.drawable.ic_oui_weather;
            case PHONE: case "com.samsung.android.incallui":
            case "com.samsung.android.app.telephonyui":
            case "com.samsung.android.callassistant": return R.drawable.ic_oui_call;
            case "com.samsung.android.app.interpreter": return R.drawable.ic_oui_translate;
            case "com.samsung.android.app.contacts": return R.drawable.ic_oui_contact_outline;
            case "com.samsung.android.app.smartcapture": return R.drawable.ic_oui_screen_capture;
            case "com.sec.android.app.voicenote": return R.drawable.ic_oui_voice;
            case "com.sec.android.app.shealth": return R.drawable.ic_oui_samsung_health;
            case "com.sec.android.app.camera": case "com.samsung.android.app.galaxyraw":
                return R.drawable.ic_oui_camera_outline;
            case "com.sec.android.gallery3d": case "com.sec.android.mimage.photoretouching":
            case "com.samsung.android.imageenhancer": case "com.samsung.android.photoremasterservice":
                return R.drawable.ic_oui_image_outline;
            case "com.samsung.android.calendar": return R.drawable.ic_oui_calendar;
            case "com.samsung.android.app.notes": return R.drawable.ic_oui_notes;
            case "com.samsung.android.app.tips": return R.drawable.ic_oui_tips;
            case "com.samsung.android.app.cocktailbarservice": case "com.samsung.android.app.taskedge":
            case "com.samsung.android.app.appsedge": case "com.samsung.android.app.clipboardedge":
                return R.drawable.ic_oui_edge_panels;
            case "com.sec.android.app.soundalive": case "com.samsung.android.audioaiservice":
                return R.drawable.ic_oui_sound;
            case "com.samsung.android.smartsuggestions": case PAC: return R.drawable.ic_oui_message_bot;
            case "com.samsung.android.messaging": return R.drawable.ic_oui_message;
            case "com.sec.android.app.vepreload": case "com.samsung.android.video": return R.drawable.ic_oui_video;
            case "com.samsung.android.app.dressroom": case "com.samsung.android.wallpaper.live":
                return R.drawable.ic_oui_wallpaper;
            case "com.android.settings": return R.drawable.ic_oui_settings_outline;
            case Config.PKG_VEX_SCANNER: return R.drawable.ic_oui_memo_scanner_outline;
            case Config.BROWSER: case Config.BROWSER_BETA: return R.drawable.ic_oui_internet_website;
            case KEYBOARD: return R.drawable.ic_oui_keyboard;
            case BIXBY: case "com.samsung.android.bixby.wakeup": return R.drawable.ic_oui_bixby;
            case SMART_VIEW: return R.drawable.ic_oui_smart_view;
            case MEMORY: return R.drawable.ic_oui_notes;
            default: return R.drawable.ic_oui_apps_outline;
        }
    }
}
