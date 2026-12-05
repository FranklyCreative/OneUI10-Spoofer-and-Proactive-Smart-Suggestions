package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Built-in spoof verifier running in the isolated :spoofcheck process inside Features Unlocker.
 * Eliminates the need for a separate test APK while keeping SettingsActivity reading real values.
 */
public final class SpoofTestActivity extends Activity {

    private static final String FEATURE_ONEUI_10 = "com.samsung.android.oneui.version.100000";

    private LinearLayout root;
    private boolean dark;
    private String lastReport = "";

    /** Replaced with true by SpoofHooks when Vector hooks uk.localresearch.oneuimodule2:spoofcheck. */
    static boolean isSelfHooked() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(dark ? 0xFF0F141C : 0xFFF4F6FA);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int padH = dp(18);
        final int padV = dp(20);
        root.setPadding(padH, padV, padH, padV);

        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            root.setPadding(padH + bars.left, padV + bars.top, padH + bars.right, padV + bars.bottom);
            return insets;
        });

        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        render();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (isFinishing()) {
            // End the isolated :spoofcheck process so the next open reloads fresh saved prefs.
            new Handler(Looper.getMainLooper()).postDelayed(
                    () -> android.os.Process.killProcess(android.os.Process.myPid()), 250);
        }
    }

    private void render() {
        root.removeAllViews();

        boolean selfHooked = isSelfHooked();

        String spOneUiStr = sysPropGet("android.os.SystemProperties", "ro.build.version.oneui");
        String spSepStr = sysPropGet("android.os.SystemProperties", "ro.build.version.sep");
        int spOneUi = parseIntOrNeg(spOneUiStr);
        int spSep = parseIntOrNeg(spSepStr);

        String semPropClass = findSemSysPropsClass();
        String semOneUiStr = semPropClass == null ? "absent" : sysPropGet(semPropClass, "ro.build.version.oneui");
        String semSepStr = semPropClass == null ? "absent" : sysPropGet(semPropClass, "ro.build.version.sep");

        int semPlatformInt = readSemPlatformInt();
        String gpOneUiStr = getprop("ro.build.version.oneui");
        String gpSepStr = getprop("ro.build.version.sep");

        boolean hasOneUi10Feature = false;
        try {
            hasOneUi10Feature = getPackageManager().hasSystemFeature(FEATURE_ONEUI_10);
        } catch (Throwable ignored) {}

        boolean oneUiPass = spOneUi >= 100000 && spSep >= 190000
                && semPlatformInt >= 190000 && hasOneUi10Feature;

        FloatingInfo ff = readFloatingFeatures();
        boolean aiPass = ff.present && ff.aiVersionInt >= 20271 && !ff.disableNativeAi;

        String buildModel = safeStr(Build.MODEL);
        String spModel = sysPropGet("android.os.SystemProperties", "ro.product.model");
        String gpModel = getprop("ro.product.model");
        String spMarket = sysPropGet("android.os.SystemProperties", "ro.product.marketname");
        String spMarketing = sysPropGet("android.os.SystemProperties", "ro.config.marketing_name");
        String globalDeviceName = readSettingGlobal("device_name");
        String systemDeviceName = readSettingSystem("device_name");
        String buildDevice = safeStr(Build.DEVICE);
        String spDevice = sysPropGet("android.os.SystemProperties", "ro.product.device");
        String buildProduct = safeStr(Build.PRODUCT);
        String spProduct = sysPropGet("android.os.SystemProperties", "ro.product.name");
        String bootEmModel = sysPropGet("android.os.SystemProperties", "ro.boot.em.model");
        String attestModel = sysPropGet("android.os.SystemProperties", "ro.product.model_for_attestation");

        boolean modelSpoofLikely = "SM-S958B".equalsIgnoreCase(buildModel)
                || "Galaxy S27 Ultra".equalsIgnoreCase(spMarket)
                || "Galaxy S27 Ultra".equalsIgnoreCase(globalDeviceName);

        StringBuilder rpt = new StringBuilder();
        rpt.append("Features Unlocker Check (:spoofcheck)\n");
        rpt.append("Built-in Hook Active: ").append(selfHooked ? "YES" : "NO").append("\n");
        rpt.append("One UI 10 Spoof: ").append(oneUiPass ? "PASS" : "BELOW THRESHOLD").append("\n");
        rpt.append("Samsung AI 20271 Spoof: ")
                .append(!ff.present ? "NOT SAMSUNG ROM" : (aiPass ? "PASS" : "NOT SPOOFED")).append("\n");
        rpt.append("Model Spoof (optional): ").append(modelSpoofLikely ? "ACTIVE" : "DEFAULT / OFF")
                .append(" (").append(buildModel).append(")\n\n");
        rpt.append("[One UI & Platform]\n");
        rpt.append("SystemProperties.ro.build.version.oneui = ").append(spOneUiStr)
                .append(" (One UI ").append(Config.pretty(spOneUi)).append(")\n");
        rpt.append("SystemProperties.ro.build.version.sep = ").append(spSepStr).append("\n");
        rpt.append("SemSystemProperties.ro.build.version.oneui = ").append(semOneUiStr).append("\n");
        rpt.append("SemSystemProperties.ro.build.version.sep = ").append(semSepStr).append("\n");
        rpt.append("Build.VERSION.SEM_PLATFORM_INT = ").append(semPlatformInt >= 0 ? String.valueOf(semPlatformInt) : "unavailable").append("\n");
        rpt.append("getprop ro.build.version.oneui = ").append(gpOneUiStr).append("\n");
        rpt.append("getprop ro.build.version.sep = ").append(gpSepStr).append("\n");
        rpt.append("hasSystemFeature(").append(FEATURE_ONEUI_10).append(") = ").append(hasOneUi10Feature).append("\n\n");
        rpt.append("[Samsung Galaxy AI Floating Features]\n");
        rpt.append("Class = ").append(ff.className).append("\n");
        rpt.append(Config.FF_AI_VERSION).append(" (getInt) = ").append(ff.present ? String.valueOf(ff.aiVersionInt) : "absent").append("\n");
        rpt.append(Config.FF_AI_VERSION).append(" (getString) = ").append(ff.present ? ff.aiVersionStr : "absent").append("\n");
        rpt.append(Config.FF_DISABLE_NATIVE_AI).append(" (getBoolean) = ").append(ff.present ? String.valueOf(ff.disableNativeAi) : "absent").append("\n\n");
        rpt.append("[Device Identity & Optional Model Spoof]\n");
        rpt.append("Build.MODEL = ").append(buildModel).append("\n");
        rpt.append("SystemProperties.ro.product.model = ").append(spModel).append("\n");
        rpt.append("getprop ro.product.model = ").append(gpModel).append("\n");
        rpt.append("ro.product.marketname = ").append(spMarket).append("\n");
        rpt.append("ro.config.marketing_name = ").append(spMarketing).append("\n");
        rpt.append("Settings.Global.device_name = ").append(globalDeviceName).append("\n");
        rpt.append("Settings.System.device_name = ").append(systemDeviceName).append("\n");
        rpt.append("Build.DEVICE / ro.product.device = ").append(buildDevice).append(" / ").append(spDevice).append("\n");
        rpt.append("Build.PRODUCT / ro.product.name = ").append(buildProduct).append(" / ").append(spProduct).append("\n");
        rpt.append("ro.boot.em.model = ").append(bootEmModel).append("\n");
        rpt.append("ro.product.model_for_attestation = ").append(attestModel).append("\n");
        lastReport = rpt.toString();

        addText(root, "Features Unlocker Check", 24, true, textPrimary(), 0);
        addText(root, "Built-in spoof verifier (:spoofcheck) \u00b7 All-in-one", 13, false, textMuted(), 4);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(14);
        root.addView(actions, actLp);

        Button copyBtn = makeButton("Copy report", true);
        copyBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Check", lastReport));
                Toast.makeText(this, "Report copied to clipboard", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(8);
        actions.addView(copyBtn, b1);

        Button refreshBtn = makeButton("Refresh", false);
        refreshBtn.setOnClickListener(v -> {
            render();
            Toast.makeText(this, "Refreshed", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b2.leftMargin = dp(8);
        actions.addView(refreshBtn, b2);

        Intent standaloneIntent = getPackageManager().getLaunchIntentForPackage(Config.TEST_APP);
        if (standaloneIntent != null) {
            Button extBtn = makeButton("Open standalone check app", false);
            extBtn.setOnClickListener(v -> startActivity(standaloneIntent));
            LinearLayout.LayoutParams extLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            extLp.topMargin = dp(10);
            root.addView(extBtn, extLp);
        }

        LinearLayout summary = addCard("Summary");
        addStatusRow(summary, "Built-in :spoofcheck Hook",
                selfHooked ? "HOOKED" : "NOT SCOPED",
                selfHooked ? statusOkBg() : statusWarnBg(),
                selfHooked ? statusOkFg() : statusWarnFg(),
                selfHooked
                        ? "Vector hooked Features Unlocker's built-in :spoofcheck process."
                        : "To test inside this app, tick Features Unlocker in Vector scope (enable Show modules if hidden), then reopen this screen.");

        addStatusRow(summary, "One UI 10 Spoof",
                oneUiPass ? "PASS" : "BELOW THRESHOLD",
                oneUiPass ? statusOkBg() : statusWarnBg(),
                oneUiPass ? statusOkFg() : statusWarnFg(),
                oneUiPass
                        ? "One UI " + Config.pretty(spOneUi) + " / SEP " + spSep + " / feature flag OK"
                        : "Values below One UI 10 threshold (100000 / 190000).");

        String aiBadge = !ff.present ? "NOT SAMSUNG ROM" : (aiPass ? "PASS" : "NOT SPOOFED");
        int aiBg = !ff.present ? statusNeutralBg() : (aiPass ? statusOkBg() : statusWarnBg());
        int aiFg = !ff.present ? statusNeutralFg() : (aiPass ? statusOkFg() : statusWarnFg());
        String aiDetail = !ff.present
                ? "SemFloatingFeature class is not present on this ROM."
                : ("AI version " + ff.aiVersionInt + " \u00b7 disableNativeAi = " + ff.disableNativeAi);
        addStatusRow(summary, "Samsung AI 20271 Spoof", aiBadge, aiBg, aiFg, aiDetail);

        String marketShown = !isEmptyOrUnset(spMarket) ? spMarket : globalDeviceName;
        addStatusRow(summary, "Model Spoof (optional)",
                modelSpoofLikely ? "ACTIVE" : "DEFAULT / OFF",
                statusNeutralBg(), statusNeutralFg(),
                buildModel + (isEmptyOrUnset(marketShown) ? "" : " \u00b7 " + marketShown)
                        + " (opt-in, off by default)");

        LinearLayout sec1 = addCard("One UI & Platform Version");
        addKv(sec1, "SystemProperties oneui", spOneUiStr + " (One UI " + Config.pretty(spOneUi) + ")");
        addKv(sec1, "SystemProperties sep", spSepStr);
        addKv(sec1, "SemSystemProperties oneui", semOneUiStr);
        addKv(sec1, "SemSystemProperties sep", semSepStr);
        addKv(sec1, "Build.VERSION.SEM_PLATFORM_INT", semPlatformInt >= 0 ? String.valueOf(semPlatformInt) : "unavailable");
        addKv(sec1, "getprop ro.build.version.oneui", gpOneUiStr);
        addKv(sec1, "getprop ro.build.version.sep", gpSepStr);
        addKv(sec1, "Feature oneui.version.100000", String.valueOf(hasOneUi10Feature));

        LinearLayout sec2 = addCard("Samsung Galaxy AI Floating Features");
        addKv(sec2, "FloatingFeature class", ff.className);
        addKv(sec2, "AI_VERSION (getInt)", ff.present ? String.valueOf(ff.aiVersionInt) : "absent");
        addKv(sec2, "AI_VERSION (getString)", ff.present ? ff.aiVersionStr : "absent");
        addKv(sec2, "DISABLE_NATIVE_AI (getBoolean)", ff.present ? String.valueOf(ff.disableNativeAi) : "absent");

        LinearLayout sec3 = addCard("Device Identity & Optional Model Spoof");
        addKv(sec3, "Build.MODEL", buildModel);
        addKv(sec3, "SystemProperties ro.product.model", spModel);
        addKv(sec3, "getprop ro.product.model", gpModel);
        addKv(sec3, "ro.product.marketname", spMarket);
        addKv(sec3, "ro.config.marketing_name", spMarketing);
        addKv(sec3, "Settings.Global device_name", globalDeviceName);
        addKv(sec3, "Settings.System device_name", systemDeviceName);
        addKv(sec3, "Build.DEVICE / ro.product.device", buildDevice + " / " + spDevice);
        addKv(sec3, "Build.PRODUCT / ro.product.name", buildProduct + " / " + spProduct);
        addKv(sec3, "ro.boot.em.model", bootEmModel);
        addKv(sec3, "ro.product.model_for_attestation", attestModel);
    }

    private LinearLayout addCard(String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(dark ? 0xFF171E29 : 0xFFFFFFFF);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), dark ? 0xFF2A3444 : 0xFFDFE5EE);
        card.setBackground(bg);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(14);
        root.addView(card, lp);
        addText(card, title, 16, true, textPrimary(), 0);
        return card;
    }

    private void addStatusRow(LinearLayout parent, String label, String badgeText, int badgeBg, int badgeFg, String detail) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        parent.addView(row, rlp);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextSize(14);
        lbl.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        lbl.setTextColor(textPrimary());
        row.addView(lbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new TextView(this);
        badge.setText(badgeText);
        badge.setTextSize(12);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setTextColor(badgeFg);
        badge.setPadding(dp(10), dp(3), dp(10), dp(3));
        GradientDrawable bbg = new GradientDrawable();
        bbg.setColor(badgeBg);
        bbg.setCornerRadius(dp(999));
        badge.setBackground(bbg);
        row.addView(badge, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        addText(parent, detail, 12, false, textMuted(), 3);
    }

    private void addKv(LinearLayout parent, String key, String value) {
        addText(parent, key, 12, true, textMuted(), 8);
        addText(parent, value, 14, false, textPrimary(), 1);
    }

    private void addText(LinearLayout parent, String text, int sp, boolean bold, int color, int topDp) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(sp);
        tv.setTextColor(color);
        if (bold) tv.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        parent.addView(tv, lp);
    }

    private Button makeButton(String label, boolean primary) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(primary ? 0xFFFFFFFF : textPrimary());
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(primary ? (dark ? 0xFF3374F0 : 0xFF1D63EB) : (dark ? 0xFF222B3A : 0xFFE8EEF6));
        b.setBackground(bg);
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        return b;
    }

    private int dp(int v) { return Math.round(getResources().getDisplayMetrics().density * v); }
    private int textPrimary() { return dark ? 0xFFEEF2F8 : 0xFF151C28; }
    private int textMuted() { return dark ? 0xFFA2B0C4 : 0xFF526075; }
    private int statusOkBg() { return dark ? 0xFF162E20 : 0xFFE6F4EA; }
    private int statusOkFg() { return dark ? 0xFF6DD58C : 0xFF137333; }
    private int statusWarnBg() { return dark ? 0xFF332411 : 0xFFFFF4E5; }
    private int statusWarnFg() { return dark ? 0xFFFFB74D : 0xFFB05A00; }
    private int statusNeutralBg() { return dark ? 0xFF222B3A : 0xFFEAF1FF; }
    private int statusNeutralFg() { return dark ? 0xFF8BB7FF : 0xFF1D63EB; }

    private static boolean isEmptyOrUnset(String s) {
        return s == null || s.trim().isEmpty() || "unset".equals(s) || "unavailable".equals(s);
    }

    private static String safeStr(String s) {
        return (s == null || s.trim().isEmpty()) ? "unset" : s.trim();
    }

    private static int parseIntOrNeg(String s) {
        if (s == null) return -1;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return -1; }
    }

    private static String sysPropGet(String clsName, String key) {
        try {
            Class<?> cls = Class.forName(clsName);
            Method m = cls.getMethod("get", String.class, String.class);
            Object v = m.invoke(null, key, "");
            String s = v == null ? "" : v.toString().trim();
            return s.isEmpty() ? "unset" : s;
        } catch (Throwable t) {
            return "unavailable";
        }
    }

    private static String findSemSysPropsClass() {
        for (String name : new String[]{"android.os.SemSystemProperties", "com.samsung.android.os.SemSystemProperties"}) {
            try { Class.forName(name); return name; } catch (Throwable ignored) {}
        }
        return null;
    }

    private static int readSemPlatformInt() {
        try {
            Field f = Build.VERSION.class.getField("SEM_PLATFORM_INT");
            return f.getInt(null);
        } catch (Throwable t) {
            return -1;
        }
    }

    private static String getprop(String key) {
        Process p = null;
        try {
            p = new ProcessBuilder("/system/bin/getprop", key).start();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = br.readLine();
                String s = line == null ? "" : line.trim();
                return s.isEmpty() ? "unset" : s;
            }
        } catch (Throwable t) {
            return "unavailable";
        } finally {
            if (p != null) { try { p.destroy(); } catch (Throwable ignored) {} }
        }
    }

    private String readSettingGlobal(String key) {
        try {
            ContentResolver cr = getContentResolver();
            String v = Settings.Global.getString(cr, key);
            return (v == null || v.trim().isEmpty()) ? "unset" : v.trim();
        } catch (Throwable t) {
            return "unavailable";
        }
    }

    private String readSettingSystem(String key) {
        try {
            ContentResolver cr = getContentResolver();
            String v = Settings.System.getString(cr, key);
            return (v == null || v.trim().isEmpty()) ? "unset" : v.trim();
        } catch (Throwable t) {
            return "unavailable";
        }
    }

    private static final class FloatingInfo {
        boolean present;
        String className = "absent";
        int aiVersionInt = -1;
        String aiVersionStr = "absent";
        boolean disableNativeAi = true;
    }

    private static FloatingInfo readFloatingFeatures() {
        FloatingInfo info = new FloatingInfo();
        Class<?> cls = null;
        for (String name : new String[]{
                "com.samsung.android.feature.SemFloatingFeature",
                "com.samsung.android.feature.FloatingFeature"}) {
            try { cls = Class.forName(name); info.className = name; break; } catch (Throwable ignored) {}
        }
        if (cls == null) return info;
        try {
            Object inst = cls.getMethod("getInstance").invoke(null);
            if (inst == null) return info;
            info.present = true;
            try {
                Object v = cls.getMethod("getInt", String.class, int.class).invoke(inst, Config.FF_AI_VERSION, -1);
                if (v instanceof Integer) info.aiVersionInt = (Integer) v;
            } catch (NoSuchMethodException e) {
                try {
                    Object v = cls.getMethod("getInt", String.class).invoke(inst, Config.FF_AI_VERSION);
                    if (v instanceof Integer) info.aiVersionInt = (Integer) v;
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}

            try {
                Object v = cls.getMethod("getString", String.class).invoke(inst, Config.FF_AI_VERSION);
                String s = v == null ? "" : v.toString().trim();
                info.aiVersionStr = s.isEmpty() ? "unset" : s;
            } catch (Throwable ignored) {
                info.aiVersionStr = "unavailable";
            }

            try {
                Object v = cls.getMethod("getBoolean", String.class, boolean.class).invoke(inst, Config.FF_DISABLE_NATIVE_AI, true);
                if (v instanceof Boolean) info.disableNativeAi = (Boolean) v;
            } catch (NoSuchMethodException e) {
                try {
                    Object v = cls.getMethod("getBoolean", String.class).invoke(inst, Config.FF_DISABLE_NATIVE_AI);
                    if (v instanceof Boolean) info.disableNativeAi = (Boolean) v;
                } catch (Throwable ignored) {}
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        return info;
    }
}
