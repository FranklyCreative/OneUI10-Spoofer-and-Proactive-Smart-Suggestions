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
import android.widget.FrameLayout;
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
    private OneUiStyle.Tokens tokens;
    private AiEdgeGlowOverlay aiGlow;
    private String lastReport = "";

    /** Replaced with true by SpoofHooks when LSPosed / Vector hooks uk.localresearch.oneuimodule2:spoofcheck. */
    static boolean isSelfHooked() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tokens = OneUiStyle.tokens(this);
        OneUiStyle.applyEdgeToEdge(this, tokens);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(tokens.canvas);
        outer.setForceDarkAllowed(false);

        outer.addView(OneUiStyle.detailTopBar(this, tokens, "Built-in Spoof Check", this::finish));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        final int padH = dp(14);
        final int padV = dp(8);
        root.setPadding(padH, padV, padH, dp(36));

        outer.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            outer.setPadding(bars.left, bars.top, bars.right, 0);
            root.setPadding(padH, padV, padH, dp(36) + bars.bottom);
            return insets;
        });

        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(tokens.canvas);
        frame.setForceDarkAllowed(false);
        frame.addView(outer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        aiGlow = new AiEdgeGlowOverlay(this, tokens.dark);
        frame.addView(aiGlow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(frame);
        render();
        frame.post(() -> {
            if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.OPEN);
        });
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

        addText(root, "Isolated :spoofcheck verifier \u00b7 All-in-one", 13, false, textMuted(), 2);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        actLp.topMargin = dp(12);
        root.addView(actions, actLp);

        TextView copyBtn = OneUiStyle.stadiumButton(this, tokens, "Copy report", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Check", lastReport));
                if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.SAVE);
                Toast.makeText(this, "Report copied to clipboard", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b1.rightMargin = dp(6);
        actions.addView(copyBtn, b1);

        TextView refreshBtn = OneUiStyle.stadiumButton(this, tokens, "Refresh", false, v -> {
            render();
            if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.SAVE);
            Toast.makeText(this, "Refreshed", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        b2.leftMargin = dp(6);
        actions.addView(refreshBtn, b2);

        Intent standaloneIntent = getPackageManager().getLaunchIntentForPackage(Config.TEST_APP);
        if (standaloneIntent != null) {
            TextView extBtn = OneUiStyle.stadiumButton(this, tokens, "Open standalone check app", false,
                    v -> startActivity(standaloneIntent));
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
                        ? "LSPosed / Vector hooked Features Unlocker's built-in :spoofcheck process."
                        : "To test inside this app, tick Features Unlocker in LSPosed or Vector scope (enable Show modules if hidden), then reopen this screen.");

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
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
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

    private int dp(int v) { return OneUiStyle.dp(this, v); }
    private int textPrimary() { return tokens.textPrimary; }
    private int textMuted() { return tokens.textSecondary; }
    private int statusOkBg() { return tokens.greenSoft; }
    private int statusOkFg() { return tokens.green; }
    private int statusWarnBg() { return tokens.orangeSoft; }
    private int statusWarnFg() { return tokens.orange; }
    private int statusNeutralBg() { return tokens.pillActive; }
    private int statusNeutralFg() { return tokens.accentText; }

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
