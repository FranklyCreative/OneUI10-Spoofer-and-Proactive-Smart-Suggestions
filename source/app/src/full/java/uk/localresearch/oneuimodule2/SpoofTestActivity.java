package uk.localresearch.oneuimodule2;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.appbar.CollapsingToolbarLayout;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Built-in SESL9 One UI 9 spoof verifier running in the isolated :spoofcheck process inside OneUi Pro.
 * Eliminates the need for a separate test APK while keeping SettingsActivity reading real device values.
 */
public final class SpoofTestActivity extends AppCompatActivity {

    private static final String FEATURE_ONEUI_10 = "com.samsung.android.oneui.version.100000";
    private static final String TITLE = "Spoof Check";

    private CollapsingToolbarLayout collapsingToolbar;
    private int toolbarActions;
    private LinearLayout bannerCard;
    private TextView bannerTitleView;
    private TextView bannerBodyView;
    private LinearLayout contentContainer;
    private AiEdgeGlowOverlay aiGlow;
    private String lastReport = "";

    private final ExecutorService bgExec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "spoofcheck-bg");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isBusy = new AtomicBoolean(false);

    /** Replaced with true by SpoofHooks when LSPosed / Vector hooks uk.localresearch.oneuimodule2:spoofcheck. */
    static boolean isSelfHooked() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_spoof_test);

        View rootFrameView = findViewById(R.id.spoof_root_frame);
        View contentHost = findViewById(R.id.spoof_content_host);
        View scrollView = findViewById(R.id.spoof_scroll);
        if (rootFrameView != null && contentHost != null && scrollView != null) {
            FoldWindow fold = FoldWindow.bind(this, rootFrameView);
            ViewCompat.setOnApplyWindowInsetsListener(rootFrameView, (v, insets) -> {
                Insets safeBars = fold.single(insets.getInsets(WindowInsetsCompat.Type.systemBars()
                        | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime()));
                contentHost.setPadding(safeBars.left, safeBars.top, safeBars.right, safeBars.bottom);
                scrollView.setPadding(
                        scrollView.getPaddingLeft(),
                        scrollView.getPaddingTop(),
                        scrollView.getPaddingRight(),
                        dp(28));
                return insets;
            });
            ViewCompat.requestApplyInsets(rootFrameView);
        }

        AppBarLayout appBar = findViewById(R.id.spoof_app_bar);
        if (appBar != null) SubUiStyle.bindHeader(appBar);

        collapsingToolbar = findViewById(R.id.spoof_collapsing_toolbar);
        Toolbar toolbar = findViewById(R.id.spoof_toolbar);
        bannerCard = findViewById(R.id.spoof_banner_card);
        bannerTitleView = findViewById(R.id.spoof_banner_title);
        bannerBodyView = findViewById(R.id.spoof_banner_body);
        contentContainer = findViewById(R.id.spoof_content);

        setSupportActionBar(toolbar);
        SeslGlassHelper.attachToolbarOverflowWatcher(toolbar);
        toolbarActions = availableActions(toolbar);
        toolbar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l == or - ol) return;
            int slots = availableActions(toolbar);
            if (slots != toolbarActions) {
                toolbarActions = slots;
                invalidateOptionsMenu();
            }
        });
        ActionBar ab = getSupportActionBar();
        if (ab != null) {
            ab.setDisplayHomeAsUpEnabled(true);
            ab.setHomeButtonEnabled(true);
        }
        toolbar.setNavigationIcon(SubUiStyle.tintedOuiIcon(this, R.drawable.ic_oui_back, R.color.oneui_text_primary));
        toolbar.setNavigationOnClickListener(v -> finish());
        if (collapsingToolbar != null) {
            collapsingToolbar.setTitle(TITLE);
            collapsingToolbar.seslSetSubtitle("Checking isolated :spoofcheck process...");
        }
        toolbar.setTitle(TITLE);
        if (ab != null) {
            ab.setTitle(TITLE);
        }

        View copyBtn = findViewById(R.id.spoof_copy_btn);
        if (copyBtn != null) {
            SubUiStyle.applyPrimaryPill(copyBtn);
            copyBtn.setOnClickListener(v -> copyReport(v));
        }
        View refreshBtn = findViewById(R.id.spoof_refresh_btn);
        if (refreshBtn != null) {
            SubUiStyle.applyTonalPill(refreshBtn);
            refreshBtn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                refreshAsync(true);
            });
        }
        View standaloneBtn = findViewById(R.id.spoof_standalone_btn);
        Intent standaloneIntent = getPackageManager().getLaunchIntentForPackage(Config.TEST_APP);
        if (standaloneBtn != null && standaloneIntent != null) {
            SubUiStyle.applyTonalPill(standaloneBtn);
            standaloneBtn.setVisibility(View.VISIBLE);
            standaloneBtn.setOnClickListener(v -> {
                OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
                startActivity(standaloneIntent);
            });
        }

        FrameLayout rootFrame = findViewById(R.id.spoof_root_frame);
        if (rootFrame != null) {
            boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
            aiGlow = new AiEdgeGlowOverlay(this, night);
            rootFrame.addView(aiGlow, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        refreshAsync(false);
    }

    static int availableActions(Toolbar toolbar) {
        // Use the destination title throughout the SESL expanded/pinned crossfade.
        android.util.DisplayMetrics metrics = toolbar.getResources().getDisplayMetrics();
        android.text.TextPaint paint = new android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(Math.max(19f * metrics.density,
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 19f, metrics)));
        int title = (int) Math.ceil(paint.measureText(TITLE) + 10 * metrics.density);
        int width = toolbar.getWidth() > 0 ? toolbar.getWidth()
                : Math.round(toolbar.getResources().getConfiguration().screenWidthDp * metrics.density);
        return WindowPolicy.toolbarActions(width, title, Math.round(48 * metrics.density), true);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_spoof_test, menu);
        menu.findItem(R.id.action_spoof_copy).setShowAsAction(toolbarActions >= 2
                ? MenuItem.SHOW_AS_ACTION_IF_ROOM : MenuItem.SHOW_AS_ACTION_NEVER);
        menu.findItem(R.id.action_spoof_refresh).setShowAsAction(toolbarActions >= 1
                ? MenuItem.SHOW_AS_ACTION_IF_ROOM : MenuItem.SHOW_AS_ACTION_NEVER);
        int iconTint = ContextCompat.getColor(this, R.color.oneui_text_primary);
        for (int i = 0; i < menu.size(); i++) {
            MenuItem item = menu.getItem(i);
            if (item != null && item.getIcon() != null) {
                Drawable icon = DrawableCompat.wrap(item.getIcon().mutate());
                DrawableCompat.setTint(icon, iconTint);
                item.setIcon(icon);
            }
        }
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == android.R.id.home) {
            finish();
            return true;
        }
        if (id == R.id.action_spoof_copy) {
            copyReport(findViewById(R.id.spoof_copy_btn));
            return true;
        }
        if (id == R.id.action_spoof_refresh) {
            refreshAsync(true);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        bgExec.shutdownNow();
        super.onDestroy();
        if (isFinishing()) {
            // End the isolated :spoofcheck process so the next open reloads fresh saved prefs.
            new Handler(Looper.getMainLooper()).postDelayed(
                    () -> android.os.Process.killProcess(android.os.Process.myPid()), 250);
        }
    }

    private void copyReport(View anchor) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("OneUi Pro Check", lastReport));
            if (anchor != null) OneUiHaptics.play(anchor, OneUiHaptics.Effect.CONFIRM);
            else OneUiHaptics.play(this, OneUiHaptics.Effect.CONFIRM);
            Toast.makeText(this, getString(R.string.ui_report_copied_to_clipboard), Toast.LENGTH_SHORT).show();
        }
    }

    @SuppressWarnings("deprecation")
    private boolean isEdgeGlowEnabled() {
        try {
            SharedPreferences sp;
            try {
                sp = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
            } catch (SecurityException e) {
                sp = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            }
            return sp.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
        } catch (Throwable ignored) {
            return Config.D_EDGE_GLOW;
        }
    }

    private void refreshAsync(final boolean showToast) {
        if (!isBusy.compareAndSet(false, true)) return;
        try {
            bgExec.execute(() -> {
                final String gpOneUiStr;
                final String gpSepStr;
                final String gpModel;
                try {
                    gpOneUiStr = getprop("ro.build.version.oneui");
                    gpSepStr = getprop("ro.build.version.sep");
                    gpModel = getprop("ro.product.model");
                } finally {
                    isBusy.set(false);
                }
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    renderWithGetprop(gpOneUiStr, gpSepStr, gpModel);
                    if (showToast) {
                        OneUiHaptics.play(this, OneUiHaptics.Effect.CONFIRM);
                        Toast.makeText(this, getString(R.string.ui_refreshed), Toast.LENGTH_SHORT).show();
                    }
                });
            });
        } catch (Throwable rejected) {
            isBusy.set(false);
        }
    }

    private void renderWithGetprop(String gpOneUiStr, String gpSepStr, String gpModel) {
        contentContainer.removeAllViews();

        boolean selfHooked = isSelfHooked();

        String spOneUiStr = sysPropGet("android.os.SystemProperties", "ro.build.version.oneui");
        String spSepStr = sysPropGet("android.os.SystemProperties", "ro.build.version.sep");
        int spOneUi = parseIntOrNeg(spOneUiStr);
        int spSep = parseIntOrNeg(spSepStr);

        String semPropClass = findSemSysPropsClass();
        String semOneUiStr = semPropClass == null ? "absent" : sysPropGet(semPropClass, "ro.build.version.oneui");
        String semSepStr = semPropClass == null ? "absent" : sysPropGet(semPropClass, "ro.build.version.sep");

        int semPlatformInt = readSemPlatformInt();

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
        rpt.append("OneUi Pro Check (:spoofcheck)\n");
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
        rpt.append(Config.FF_FRAMEWORK_AI_VERSION).append(" (getInt / getString) = ")
                .append(ff.present ? (ff.frameworkAiVersionInt + " / " + ff.frameworkAiVersionStr) : "absent").append("\n");
        rpt.append(Config.FF_DISABLE_NATIVE_AI).append(" (getBoolean) = ").append(ff.present ? String.valueOf(ff.disableNativeAi) : "absent").append("\n");
        rpt.append(Config.FF_COMMON_SUPPORT_GENAI).append(" (getBoolean / getString) = ")
                .append(ff.present ? (ff.supportGenAi + " / " + ff.supportGenAiStr) : "absent").append("\n");
        rpt.append(Config.FF_COMMON_SUPPORT_BIXBY).append(" (getBoolean / getString) = ")
                .append(ff.present ? (ff.supportBixby + " / " + ff.supportBixbyStr) : "absent").append("\n");
        rpt.append(Config.FF_GENAI_LLM_VERSION).append(" (getString) = ").append(ff.present ? ff.llmVersionStr : "absent").append("\n");
        rpt.append(Config.FF_FRAMEWORK_NOW_NUDGE).append(" (getInt / getString) = ")
                .append(ff.present ? (ff.nowNudgeVersionInt + " / " + ff.nowNudgeVersionStr) : "absent").append("\n\n");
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

        // Update collapsing header subtitle + top SESL9 status banner
        String bannerTitle;
        String bannerBody;
        String headerSub;
        int bannerBg;
        int bannerFg;
        if (!selfHooked) {
            bannerTitle = "Not active yet · 1 quick step needed";
            bannerBody = "Open LSPosed or Vector, enable OneUi Pro, and tick OneUi Pro in its app list (enable Show modules if hidden). Then reopen this screen.";
            headerSub = ":spoofcheck · Not scoped yet";
            bannerBg = color(R.color.oneui_warning_container);
            bannerFg = color(R.color.oneui_warning);
        } else if (oneUiPass && (!ff.present || aiPass)) {
            bannerTitle = "Everything looks good";
            bannerBody = "Your module is active and reporting One UI " + Config.pretty(spOneUi)
                    + (ff.present ? (" with Galaxy AI " + ff.aiVersionInt) : "")
                    + ". Any Samsung apps you enabled will now receive your selected features.";
            headerSub = "Hooked · One UI " + Config.pretty(spOneUi) + (ff.present ? (" · AI " + ff.aiVersionInt) : "");
            bannerBg = color(R.color.oneui_success_container);
            bannerFg = color(R.color.oneui_success);
        } else if (!oneUiPass) {
            bannerTitle = "Check your master switch";
            bannerBody = "The module is hooked, but One UI 10 spoofing is off. Go back to Home or Galaxy AI, turn on the Master switch, and tap Apply & restart.";
            headerSub = "Hooked · One UI 10 below threshold";
            bannerBg = color(R.color.oneui_warning_container);
            bannerFg = color(R.color.oneui_warning);
        } else {
            bannerTitle = "One UI is active, Galaxy AI is off";
            bannerBody = "Go back to Galaxy AI, turn on Samsung AI features (20271), and tap Apply & restart.";
            headerSub = "Hooked · One UI " + Config.pretty(spOneUi) + " · AI off";
            bannerBg = color(R.color.oneui_warning_container);
            bannerFg = color(R.color.oneui_warning);
        }

        if (collapsingToolbar != null) {
            collapsingToolbar.seslSetSubtitle(headerSub);
        }
        if (bannerCard != null) {
            bannerCard.setBackgroundTintList(ColorStateList.valueOf(bannerBg));
        }
        if (bannerTitleView != null) {
            bannerTitleView.setText(bannerTitle);
            bannerTitleView.setTextColor(bannerFg);
        }
        if (bannerBodyView != null) {
            bannerBodyView.setText(bannerBody);
            bannerBodyView.setTextColor(color(R.color.oneui_text_primary));
        }

        // Card 1: Summary
        LinearLayout summary = addSectionCard(getString(R.string.ui_verification_summary));
        addStatusRow(summary, getString(R.string.ui_built_in_spoofcheck_hook),
                selfHooked ? "HOOKED" : getString(R.string.ui_not_scoped),
                selfHooked ? color(R.color.oneui_success_container) : color(R.color.oneui_warning_container),
                selfHooked ? color(R.color.oneui_success) : color(R.color.oneui_warning),
                selfHooked
                        ? getString(R.string.ui_lsposed_vector_hooked_oneui_pro_s_built)
                        : getString(R.string.ui_tick_oneui_pro_in_lsposed_or_vector),
                true);

        addStatusRow(summary, getString(R.string.ui_one_ui_10_spoof),
                oneUiPass ? "PASS" : getString(R.string.ui_below_threshold),
                oneUiPass ? color(R.color.oneui_success_container) : color(R.color.oneui_warning_container),
                oneUiPass ? color(R.color.oneui_success) : color(R.color.oneui_warning),
                oneUiPass
                        ? "One UI " + Config.pretty(spOneUi) + " · SEP " + spSep + " · feature flag OK"
                        : getString(R.string.ui_values_below_one_ui_10_threshold_100000),
                true);

        String aiBadge = !ff.present ? "NOT SAMSUNG ROM" : (aiPass ? "PASS" : "NOT SPOOFED");
        int aiBg = !ff.present ? color(R.color.oneui_surface_variant)
                : (aiPass ? color(R.color.oneui_success_container) : color(R.color.oneui_warning_container));
        int aiFg = !ff.present ? color(R.color.oneui_text_secondary)
                : (aiPass ? color(R.color.oneui_success) : color(R.color.oneui_warning));
        String aiDetail = !ff.present
                ? "SemFloatingFeature class is not present on this ROM."
                : ("AI version " + ff.aiVersionInt + " · disableNativeAi = " + ff.disableNativeAi);
        addStatusRow(summary, getString(R.string.ui_samsung_ai_20271_spoof), aiBadge, aiBg, aiFg, aiDetail, true);

        String marketShown = !isEmptyOrUnset(spMarket) ? spMarket : globalDeviceName;
        addStatusRow(summary, getString(R.string.ui_model_spoof_optional),
                modelSpoofLikely ? "ACTIVE" : getString(R.string.ui_default_off),
                color(R.color.oneui_surface_variant),
                color(R.color.oneui_primary),
                buildModel + (isEmptyOrUnset(marketShown) ? "" : " · " + marketShown) + " (opt-in, off by default)",
                false);

        // Card 2: One UI & Platform Version
        LinearLayout sec1 = addSectionCard(getString(R.string.ui_one_ui_platform_version));
        addKvRow(sec1, "SystemProperties oneui", spOneUiStr + " (One UI " + Config.pretty(spOneUi) + ")", true);
        addKvRow(sec1, "SystemProperties sep", spSepStr, true);
        addKvRow(sec1, "SemSystemProperties oneui", semOneUiStr, true);
        addKvRow(sec1, "SemSystemProperties sep", semSepStr, true);
        addKvRow(sec1, "Build.VERSION.SEM_PLATFORM_INT", semPlatformInt >= 0 ? String.valueOf(semPlatformInt) : "unavailable", true);
        addKvRow(sec1, "getprop ro.build.version.oneui", gpOneUiStr, true);
        addKvRow(sec1, "getprop ro.build.version.sep", gpSepStr, true);
        addKvRow(sec1, "Feature oneui.version.100000", String.valueOf(hasOneUi10Feature), false);

        // Card 3: Samsung Galaxy AI Floating Features
        LinearLayout sec2 = addSectionCard(getString(R.string.ui_samsung_galaxy_ai_floating_features));
        addKvRow(sec2, "FloatingFeature class", ff.className, true);
        addKvRow(sec2, "COMMON_CONFIG_AI_VERSION (getInt / getString)",
                ff.present ? (ff.aiVersionInt + " / " + ff.aiVersionStr) : "absent", true);
        addKvRow(sec2, "FRAMEWORK_CONFIG_AI_VERSION (getInt / getString)",
                ff.present ? (ff.frameworkAiVersionInt + " / " + ff.frameworkAiVersionStr) : "absent", true);
        addKvRow(sec2, "DISABLE_NATIVE_AI (getBoolean)",
                ff.present ? String.valueOf(ff.disableNativeAi) : "absent", true);
        addKvRow(sec2, "COMMON_SUPPORT_GENAI (getBoolean / getString)",
                ff.present ? (ff.supportGenAi + " / " + ff.supportGenAiStr) : "absent", true);
        addKvRow(sec2, "COMMON_SUPPORT_BIXBY (getBoolean / getString)",
                ff.present ? (ff.supportBixby + " / " + ff.supportBixbyStr) : "absent", true);
        addKvRow(sec2, "LLM_VERSION (getString)",
                ff.present ? ff.llmVersionStr : "absent", true);
        addKvRow(sec2, "NOW_NUDGE_VERSION (getInt / getString)",
                ff.present ? (ff.nowNudgeVersionInt + " / " + ff.nowNudgeVersionStr) : "absent", false);

        // Card 4: Device Identity & Optional Model Spoof
        LinearLayout sec3 = addSectionCard(getString(R.string.ui_device_identity_optional_model_spoof));
        addKvRow(sec3, "Build.MODEL", buildModel, true);
        addKvRow(sec3, "SystemProperties ro.product.model", spModel, true);
        addKvRow(sec3, "getprop ro.product.model", gpModel, true);
        addKvRow(sec3, "ro.product.marketname", spMarket, true);
        addKvRow(sec3, "ro.config.marketing_name", spMarketing, true);
        addKvRow(sec3, "Settings.Global device_name", globalDeviceName, true);
        addKvRow(sec3, "Settings.System device_name", systemDeviceName, true);
        addKvRow(sec3, "Build.DEVICE / ro.product.device", buildDevice + " / " + spDevice, true);
        addKvRow(sec3, "Build.PRODUCT / ro.product.name", buildProduct + " / " + spProduct, true);
        addKvRow(sec3, "ro.boot.em.model", bootEmModel, true);
        addKvRow(sec3, "ro.product.model_for_attestation", attestModel, false);
    }

    private LinearLayout addSectionCard(String sectionTitle) {
        TextView header = new androidx.appcompat.widget.AppCompatTextView(this);
        header.setText(sectionTitle);
        header.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        header.setTextColor(color(R.color.oneui_text_secondary));
        header.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.setLetterSpacing(0.01f);
        header.setPadding(dp(18), dp(18), dp(18), dp(8));
        contentContainer.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.sesl_sub_card_bg);
        card.setClipToOutline(true);
        card.setPadding(dp(20), dp(6), dp(20), dp(6));
        contentContainer.addView(card, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return card;
    }

    private void addStatusRow(LinearLayout card, String label, String badgeText,
                              int badgeBg, int badgeFg, String detail, boolean dividerBelow) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(12), 0, dp(12));

        AdaptivePairLayout top = new AdaptivePairLayout(this, null);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView lbl = new androidx.appcompat.widget.AppCompatTextView(this);
        lbl.setText(label);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        lbl.setTypeface(Typeface.create(getString(R.string.sesl_font_family_medium), Typeface.NORMAL));
        lbl.setTextColor(color(R.color.oneui_text_primary));
        top.addView(lbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView badge = new androidx.appcompat.widget.AppCompatTextView(this);
        badge.setText(badgeText);
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        badge.setTypeface(Typeface.create(getString(R.string.sesl_font_family_medium), Typeface.NORMAL));
        badge.setTextColor(badgeFg);
        badge.setPadding(dp(10), dp(3), dp(10), dp(3));
        badge.setBackgroundResource(R.drawable.sesl_sub_badge_bg);
        badge.setBackgroundTintList(ColorStateList.valueOf(badgeBg));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMarginStart(dp(8));
        top.addView(badge, blp);
        wrap.addView(top);

        TextView sub = new androidx.appcompat.widget.AppCompatTextView(this);
        sub.setText(detail);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        sub.setTextColor(color(R.color.oneui_text_secondary));
        sub.setPadding(0, dp(4), 0, 0);
        wrap.addView(sub);

        card.addView(wrap);
        if (dividerBelow) addDivider(card);
    }

    private void addKvRow(LinearLayout card, String key, String value, boolean dividerBelow) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(10), 0, dp(10));

        TextView k = new androidx.appcompat.widget.AppCompatTextView(this);
        k.setText(key);
        k.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        k.setTextColor(color(R.color.oneui_text_secondary));
        wrap.addView(k);

        TextView v = new androidx.appcompat.widget.AppCompatTextView(this);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        v.setTextColor(color(R.color.oneui_text_primary));
        v.setTextIsSelectable(true);
        v.setPadding(0, dp(2), 0, 0);
        wrap.addView(v);

        card.addView(wrap);
        if (dividerBelow) addDivider(card);
    }

    private void addDivider(LinearLayout card) {
        View d = new View(this);
        d.setBackgroundColor(color(R.color.oneui_divider));
        card.addView(d, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
    }

    private int color(int resId) {
        return ContextCompat.getColor(this, resId);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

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
            String s = "";
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = br.readLine();
                s = line == null ? "" : line.trim();
            }
            if (!p.waitFor(3, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return "unavailable";
            }
            return s.isEmpty() ? "unset" : s;
        } catch (Throwable t) {
            return "unavailable";
        } finally {
            if (p != null) {
                try { p.destroyForcibly(); } catch (Throwable ignored) {}
            }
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
        int frameworkAiVersionInt = -1;
        String frameworkAiVersionStr = "absent";
        boolean disableNativeAi = true;
        boolean supportGenAi = false;
        String supportGenAiStr = "absent";
        boolean supportBixby = false;
        String supportBixbyStr = "absent";
        String llmVersionStr = "absent";
        int nowNudgeVersionInt = -1;
        String nowNudgeVersionStr = "absent";
    }

    private static int readFfInt(Class<?> cls, Object inst, String key) {
        try {
            Object v = cls.getMethod("getInt", String.class, int.class).invoke(inst, key, -1);
            if (v instanceof Integer) return (Integer) v;
        } catch (NoSuchMethodException e) {
            try {
                Object v = cls.getMethod("getInt", String.class).invoke(inst, key);
                if (v instanceof Integer) return (Integer) v;
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        return -1;
    }

    private static boolean readFfBool(Class<?> cls, Object inst, String key, boolean def) {
        try {
            Object v = cls.getMethod("getBoolean", String.class, boolean.class).invoke(inst, key, def);
            if (v instanceof Boolean) return (Boolean) v;
        } catch (NoSuchMethodException e) {
            try {
                Object v = cls.getMethod("getBoolean", String.class).invoke(inst, key);
                if (v instanceof Boolean) return (Boolean) v;
            } catch (Throwable ignored) {}
        } catch (Throwable ignored) {}
        return def;
    }

    private static String readFfStr(Class<?> cls, Object inst, String key) {
        try {
            Object v = cls.getMethod("getString", String.class).invoke(inst, key);
            String s = v == null ? "" : v.toString().trim();
            return s.isEmpty() ? "unset" : s;
        } catch (Throwable ignored) {
            return "unavailable";
        }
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
            info.aiVersionInt = readFfInt(cls, inst, Config.FF_AI_VERSION);
            info.aiVersionStr = readFfStr(cls, inst, Config.FF_AI_VERSION);
            info.frameworkAiVersionInt = readFfInt(cls, inst, Config.FF_FRAMEWORK_AI_VERSION);
            info.frameworkAiVersionStr = readFfStr(cls, inst, Config.FF_FRAMEWORK_AI_VERSION);
            info.disableNativeAi = readFfBool(cls, inst, Config.FF_DISABLE_NATIVE_AI, true);
            info.supportGenAi = readFfBool(cls, inst, Config.FF_COMMON_SUPPORT_GENAI, false);
            info.supportGenAiStr = readFfStr(cls, inst, Config.FF_COMMON_SUPPORT_GENAI);
            info.supportBixby = readFfBool(cls, inst, Config.FF_COMMON_SUPPORT_BIXBY, false);
            info.supportBixbyStr = readFfStr(cls, inst, Config.FF_COMMON_SUPPORT_BIXBY);
            info.llmVersionStr = readFfStr(cls, inst, Config.FF_GENAI_LLM_VERSION);
            info.nowNudgeVersionInt = readFfInt(cls, inst, Config.FF_FRAMEWORK_NOW_NUDGE);
            info.nowNudgeVersionStr = readFfStr(cls, inst, Config.FF_FRAMEWORK_NOW_NUDGE);
        } catch (Throwable ignored) {}
        return info;
    }
}
