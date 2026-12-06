package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Samsung One UI 9.5 Galaxy Labs inspired interface for Features Unlocker v3.0.
 * Opened from the launcher or from LSPosed / Vector > Modules > settings.
 */
public final class SettingsActivity extends Activity {

    private static final int REQ_EXPORT_TORCH_ZIP = 77;
    private static final int REQ_EXPORT_AI_XML_ZIP = 78;
    private static final int REQ_BACKUP_JSON = 79;
    private static final int REQ_RESTORE_JSON = 80;

    private enum Page {
        HOME,
        AI_CORE,
        AI_XML_PATCH,
        AI_SELECT,
        WRITING_TRANSCRIPT,
        OBJECT_ERASER,
        HEALTH_ASSIST,
        NOW_SUITE,
        MORE_AI,
        TORCH_FIX,
        HEADLINE,
        IDENTITY,
        SETUP_DOWNLOADS,
        WALKTHROUGH,
        SCOPE_CHECKLIST,
        COMPANION_APKS,
        LOG_VIEWER,
        TOOLS,
        APP_SETTINGS
    }

    private enum NavAnim {
        NONE,
        FORWARD,
        BACK,
        TAB
    }

    private SharedPreferences prefs;
    private boolean worldReadable;
    private OneUiStyle.Tokens tokens;
    private CompatChecker.DeviceSnapshot device;
    private Map<String, CompatChecker.FeatureStatus> compat;
    private RestartHelper.PrefsSnapshot sessionBaseline;

    private Page currentPage = Page.HOME;
    private NavAnim pendingNavAnim = NavAnim.NONE;
    private final Deque<Page> backStack = new ArrayDeque<>();
    private final Map<Page, Integer> scrollPositions = new EnumMap<>(Page.class);
    private boolean showAppsTab = false;
    private boolean advancedNumericExpanded = false;
    private boolean riskyAppsExpanded = false;
    private boolean applyBarDismissed = false;
    private boolean applyBarShown = false;
    private final Set<String> expandedTechFlags = new HashSet<>();
    private String updateStatusText = null;
    private boolean updateChecking = false;

    // Apps tab live search & filter state
    private String appsSearchQuery = "";
    private String appsFilter = "all"; // "all" | "installed" | "enabled"

    // Live Log Viewer state (root strictly opt-in, default OFF)
    private String logFilter = "all"; // "all" | "spoof" | "errors"
    private boolean logUseRoot = false;
    private String logViewerText = "";
    private boolean logLoading = false;
    private TextView logOutputView;

    private FrameLayout rootFrame;
    private LinearLayout pageContainer;
    private ScrollView activeScrollView;
    private Page activeScrollPage;
    private LinearLayout applyBarWrap;
    private TextView applyBarBtn;
    private AiEdgeGlowOverlay aiGlow;
    private int insetTop, insetBottom, insetLeft, insetRight;

    private final ExecutorService bgExec = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "settings-bg");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isBusy = new AtomicBoolean(false);
    private final AtomicInteger logLoadGen = new AtomicInteger(0);

    /** Replaced with "true" by the module itself when LSPosed / Vector hooks this app. */
    static boolean isModuleActive() { return false; }

    @Override
    @SuppressWarnings("deprecation")
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            prefs = getSharedPreferences(Config.PREFS, Context.MODE_WORLD_READABLE);
            worldReadable = true;
        } catch (SecurityException e) {
            prefs = getSharedPreferences(Config.PREFS, Context.MODE_PRIVATE);
            worldReadable = false;
        }

        tokens = OneUiStyle.tokens(this);
        OneUiStyle.applyEdgeToEdge(this, tokens);
        OneUiHaptics.setEnabledCache(prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS));
        device = CompatChecker.probe(this, worldReadable, isModuleActive());
        compat = CompatChecker.evaluate(device);
        sessionBaseline = readSnapshot();

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(tokens.canvas);
        rootFrame.setForceDarkAllowed(false);

        pageContainer = new LinearLayout(this);
        pageContainer.setOrientation(LinearLayout.VERTICAL);
        rootFrame.addView(pageContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        buildFloatingApplyBar();

        aiGlow = new AiEdgeGlowOverlay(this, tokens.dark);
        rootFrame.addView(aiGlow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        rootFrame.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            insetTop = bars.top;
            insetBottom = bars.bottom;
            insetLeft = bars.left;
            insetRight = bars.right;
            applyRootInsets();
            return insets;
        });

        setContentView(rootFrame);
        renderPage();
        rootFrame.post(() -> pulseGlow(AiEdgeGlowOverlay.PulseKind.OPEN));
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.OPEN);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (prefs != null) {
            device = CompatChecker.probe(this, worldReadable, isModuleActive());
            compat = CompatChecker.evaluate(device);
            renderPage();
        }
    }

    @Override
    protected void onDestroy() {
        bgExec.shutdownNow();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (currentPage != Page.HOME) {
            goBack();
            return;
        }
        super.onBackPressed();
    }

    private boolean isEdgeGlowOn() {
        return prefs != null && prefs.getBoolean(Config.K_EDGE_GLOW, Config.D_EDGE_GLOW);
    }

    private boolean isHapticsOn() {
        return prefs != null && prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS);
    }

    private void pulseGlow(AiEdgeGlowOverlay.PulseKind kind) {
        if (aiGlow != null) {
            aiGlow.pulseIfEnabled(kind, isEdgeGlowOn());
        }
        if (kind == AiEdgeGlowOverlay.PulseKind.APPLY && rootFrame != null) {
            OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.AI_PULSE);
        }
    }

    private void saveCurrentScrollPosition() {
        if (activeScrollView != null && activeScrollPage != null) {
            scrollPositions.put(activeScrollPage, activeScrollView.getScrollY());
        }
    }

    private boolean runExclusiveAsync(final Runnable task) {
        if (!isBusy.compareAndSet(false, true)) {
            toast("Another action is still running. Please wait a moment.");
            return false;
        }
        try {
            bgExec.execute(() -> {
                try {
                    task.run();
                } finally {
                    isBusy.set(false);
                }
            });
            return true;
        } catch (Throwable rejected) {
            isBusy.set(false);
            return false;
        }
    }

    private void runBackground(final Runnable task) {
        try {
            bgExec.execute(task);
        } catch (Throwable ignored) {}
    }

    private static String formatVersion(String ver) {
        if (ver == null) return "";
        String t = ver.trim();
        if (t.isEmpty()) return "";
        return Character.isDigit(t.charAt(0)) ? ("v" + t) : t;
    }

    private void buildFloatingApplyBar() {
        applyBarWrap = new LinearLayout(this);
        applyBarWrap.setOrientation(LinearLayout.HORIZONTAL);
        applyBarWrap.setGravity(Gravity.CENTER_VERTICAL);
        applyBarWrap.setBackground(OneUiStyle.roundedStrokeBg(
                this, tokens.dark ? 0xFF1A1A1E : 0xFFFCFCFF, tokens.divider, 32, 1));
        applyBarWrap.setElevation(dp(10));
        int p = dp(8);
        applyBarWrap.setPadding(p, p, p, p);
        applyBarWrap.setVisibility(View.GONE);

        applyBarBtn = OneUiStyle.stadiumButton(this, tokens, "Apply & restart", true, v -> {
            RestartHelper.RestartPlan plan = RestartHelper.computePlan(sessionBaseline, readSnapshot());
            if (!plan.hasActions()) {
                plan = RestartHelper.computePlan(null, readSnapshot());
            }
            if (plan.hasActions()) {
                promptRestart(plan);
            } else {
                hideApplyBar(true);
            }
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        blp.setMarginEnd(dp(8));
        applyBarWrap.addView(applyBarBtn, blp);

        TextView laterBtn = OneUiStyle.stadiumButton(this, tokens, "Later", false, v -> {
            applyBarDismissed = true;
            setApplyBarVisible(false);
            toast("Saved. You can restart changed apps anytime from the Wrench menu.");
        });
        laterBtn.setContentDescription("Dismiss apply bar for now");
        applyBarWrap.addView(laterBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        flp.setMargins(dp(18), 0, dp(18), dp(14));
        rootFrame.addView(applyBarWrap, flp);
    }

    private void applyRootInsets() {
        pageContainer.setPadding(insetLeft, insetTop, insetRight, 0);
        FrameLayout.LayoutParams flp = (FrameLayout.LayoutParams) applyBarWrap.getLayoutParams();
        flp.setMargins(dp(18) + insetLeft, 0, dp(18) + insetRight, dp(14) + insetBottom);
        applyBarWrap.setLayoutParams(flp);
        updateScrollBottomPadding();
    }

    private void updateScrollBottomPadding() {
        if (activeScrollView == null) return;
        int bottomPad = (applyBarShown ? dp(120) : dp(36)) + insetBottom;
        activeScrollView.setPadding(0, 0, 0, bottomPad);
    }

    private void setApplyBarVisible(boolean show) {
        if (applyBarWrap == null) return;
        if (show) {
            boolean wasShown = applyBarShown;
            applyBarShown = true;
            updateScrollBottomPadding();
            if (!wasShown || applyBarWrap.getVisibility() != View.VISIBLE) {
                applyBarWrap.animate().cancel();
                applyBarWrap.setVisibility(View.VISIBLE);
                if (!OneUiStyle.isReduceMotion(this)) {
                    applyBarWrap.setAlpha(0f);
                    applyBarWrap.setTranslationY(dp(24));
                    applyBarWrap.animate()
                            .alpha(1f)
                            .translationY(0f)
                            .setDuration(200L)
                            .setInterpolator(new DecelerateInterpolator(2.0f))
                            .start();
                } else {
                    applyBarWrap.setAlpha(1f);
                    applyBarWrap.setTranslationY(0f);
                }
            }
        } else {
            boolean wasShown = applyBarShown;
            applyBarShown = false;
            updateScrollBottomPadding();
            if (wasShown && applyBarWrap.getVisibility() == View.VISIBLE) {
                applyBarWrap.animate().cancel();
                if (!OneUiStyle.isReduceMotion(this)) {
                    applyBarWrap.animate()
                            .alpha(0f)
                            .translationY(dp(24))
                            .setDuration(180L)
                            .setInterpolator(new DecelerateInterpolator(2.0f))
                            .withEndAction(() -> {
                                if (!applyBarShown && applyBarWrap != null) {
                                    applyBarWrap.setVisibility(View.GONE);
                                }
                            })
                            .start();
                } else {
                    applyBarWrap.setVisibility(View.GONE);
                }
            } else if (!applyBarShown) {
                applyBarWrap.setVisibility(View.GONE);
            }
        }
    }

    private void syncApplyBar() {
        RestartHelper.RestartPlan plan = RestartHelper.computePlan(sessionBaseline, readSnapshot());
        if (plan.hasActions() && !applyBarDismissed) {
            int count = plan.packagesToForceStop.size() + (plan.needsSystemUiRestart ? 1 : 0);
            applyBarBtn.setText("Apply & restart (" + count + ")");
            setApplyBarVisible(true);
        } else {
            setApplyBarVisible(false);
        }
    }

    private void hideApplyBar(boolean resetBaseline) {
        if (resetBaseline) sessionBaseline = readSnapshot();
        applyBarDismissed = false;
        setApplyBarVisible(false);
    }

    private void onAutoSaved() {
        applyBarDismissed = false;
        syncApplyBar();
        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
    }

    private void openPage(Page p) {
        saveCurrentScrollPosition();
        if (p == Page.HOME) {
            pendingNavAnim = currentPage != Page.HOME ? NavAnim.BACK : NavAnim.NONE;
            backStack.clear();
            currentPage = Page.HOME;
        } else {
            if (currentPage != p) {
                pendingNavAnim = NavAnim.FORWARD;
                backStack.push(currentPage);
            }
            currentPage = p;
        }
        renderPage();
    }

    private void goBack() {
        saveCurrentScrollPosition();
        pendingNavAnim = NavAnim.BACK;
        if (!backStack.isEmpty()) {
            currentPage = backStack.pop();
        } else {
            currentPage = Page.HOME;
        }
        renderPage();
    }

    private void renderPage() {
        saveCurrentScrollPosition();
        NavAnim anim = pendingNavAnim;
        pendingNavAnim = NavAnim.NONE;
        logOutputView = null;
        pageContainer.animate().cancel();
        pageContainer.setAlpha(1f);
        pageContainer.setTranslationX(0f);
        pageContainer.removeAllViews();
        switch (currentPage) {
            case HOME: renderHome(); break;
            case AI_CORE: renderAiCoreDetail(); break;
            case AI_XML_PATCH: renderAiXmlPatchDetail(); break;
            case AI_SELECT: renderAiSelectDetail(); break;
            case WRITING_TRANSCRIPT: renderWritingTranscriptDetail(); break;
            case OBJECT_ERASER: renderObjectEraserDetail(); break;
            case HEALTH_ASSIST: renderHealthAssistDetail(); break;
            case NOW_SUITE: renderNowSuiteDetail(); break;
            case MORE_AI: renderMoreAiDetail(); break;
            case TORCH_FIX: renderTorchFixDetail(); break;
            case HEADLINE: renderHeadlineDetail(); break;
            case IDENTITY: renderIdentityDetail(); break;
            case SETUP_DOWNLOADS: renderSetupDownloadsPage(); break;
            case WALKTHROUGH: renderWalkthroughPage(); break;
            case SCOPE_CHECKLIST: renderScopeChecklistPage(); break;
            case COMPANION_APKS: renderCompanionApksPage(); break;
            case LOG_VIEWER: renderLogViewerPage(); break;
            case TOOLS: renderToolsPage(); break;
            case APP_SETTINGS: renderAppSettingsPage(); break;
        }
        syncApplyBar();
        final Integer savedY = scrollPositions.get(currentPage);
        if (activeScrollView != null && savedY != null && savedY > 0) {
            final ScrollView sv = activeScrollView;
            sv.post(() -> sv.scrollTo(0, savedY));
        }
        if (anim != NavAnim.NONE && !OneUiStyle.isReduceMotion(this)) {
            if (anim == NavAnim.FORWARD || anim == NavAnim.BACK) {
                float startX = (anim == NavAnim.FORWARD) ? dp(18) : -dp(18);
                pageContainer.setAlpha(0f);
                pageContainer.setTranslationX(startX);
                pageContainer.animate()
                        .alpha(1f)
                        .translationX(0f)
                        .setDuration(180L)
                        .setInterpolator(new DecelerateInterpolator(2.0f))
                        .start();
            } else if (anim == NavAnim.TAB && activeScrollView != null) {
                activeScrollView.setAlpha(0.35f);
                activeScrollView.animate()
                        .alpha(1f)
                        .setDuration(140L)
                        .setInterpolator(new DecelerateInterpolator(1.8f))
                        .start();
            }
        }
    }

    private LinearLayout beginScrollablePage(View headerView) {
        if (headerView != null) pageContainer.addView(headerView);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        final Page pageForScroll = currentPage;
        sv.setOnScrollChangeListener((v, sx, sy, osx, osy) -> scrollPositions.put(pageForScroll, sy));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipToPadding(false);
        content.setPadding(dp(14), dp(4), dp(14), dp(12));
        sv.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        pageContainer.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        activeScrollView = sv;
        activeScrollPage = pageForScroll;
        updateScrollBottomPadding();
        return content;
    }

    // ==================== HOME (Samsung One UI 9.5 Galaxy Labs layout) ====================
    private void renderHome() {
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(22), dp(12), dp(10), dp(8));

        TextView title = new TextView(this);
        title.setText("Features Unlocker");
        title.setTextSize(22f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(tokens.textPrimary);
        topBar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        topBar.addView(OneUiStyle.iconButton(this, tokens, OneUiStyle.IconType.WRENCH,
                "Open Tools and Diagnostics", v -> openPage(Page.TOOLS)));
        topBar.addView(OneUiStyle.iconButton(this, tokens, OneUiStyle.IconType.GEAR,
                "Open Settings and Updates", v -> openPage(Page.APP_SETTINGS)));

        LinearLayout content = beginScrollablePage(topBar);

        // Segmented [ Features | Apps ] pill bar
        LinearLayout seg = OneUiStyle.segmentedToggle(
                this, tokens, "Features", "Apps", !showAppsTab,
                () -> {
                    if (showAppsTab) {
                        showAppsTab = false;
                        activeScrollPage = null;
                        scrollPositions.put(Page.HOME, 0);
                        pendingNavAnim = NavAnim.TAB;
                        renderPage();
                    }
                },
                () -> {
                    if (!showAppsTab) {
                        showAppsTab = true;
                        activeScrollPage = null;
                        scrollPositions.put(Page.HOME, 0);
                        pendingNavAnim = NavAnim.TAB;
                        renderPage();
                    }
                });
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segLp.setMargins(dp(4), dp(4), dp(4), dp(14));
        content.addView(seg, segLp);

        if (!showAppsTab) {
            renderFeaturesTab(content);
        } else {
            renderAppsTab(content);
        }
    }

    private static final class CatItem {
        final String key;
        final String group;
        final SquircleIconView.Kind icon;
        final String title;
        final String subtitle;
        final int subColor;
        final boolean dimmed;
        final String trailingBadge;
        final Runnable onClick;
        final boolean auroraHighlight;

        CatItem(String key, String group, SquircleIconView.Kind icon,
                String title, String subtitle, int subColor,
                boolean dimmed, String trailingBadge,
                Runnable onClick, boolean auroraHighlight) {
            this.key = key;
            this.group = group;
            this.icon = icon;
            this.title = title;
            this.subtitle = subtitle;
            this.subColor = subColor;
            this.dimmed = dimmed;
            this.trailingBadge = trailingBadge;
            this.onClick = onClick;
            this.auroraHighlight = auroraHighlight;
        }
    }

    private boolean isManualOverrideOn(String catKey) {
        return prefs.getBoolean(Config.K_OVERRIDE_PREFIX + catKey, false);
    }

    private boolean isCategoryAvailable(String catKey) {
        CompatChecker.FeatureStatus st = compat.get(catKey);
        return st == null || st.available;
    }

    private boolean isCategoryDimmed(String catKey) {
        return !isCategoryAvailable(catKey) && !isManualOverrideOn(catKey);
    }

    private String trailingBadgeFor(String catKey) {
        if (!isCategoryAvailable(catKey)) {
            return isManualOverrideOn(catKey) ? "Override" : "Unavailable";
        }
        return null;
    }

    private String unavailableSubtitle(String catKey, String fallback) {
        CompatChecker.FeatureStatus st = compat.get(catKey);
        if (st != null && st.badge != null && !st.badge.isEmpty()) {
            return st.badge;
        }
        return fallback;
    }

    private List<CatItem> buildAllCategories() {
        List<CatItem> list = new ArrayList<>();
        boolean masterOn = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        boolean aiOn = prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int aiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        boolean aiSelOn = isPresetOn("aiselect");
        boolean aiAssistOn = prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
                || isPresetOn("writing_assist") || isPresetOn("transcript_assist") || isPresetOn("bixby");
        boolean eraserOn = prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER)
                || isPresetOn("photoeditor");
        boolean healthOn = prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST)
                || isPresetOn("health_assist");
        boolean nowOn = prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
                || isPresetOn("now_suite");
        boolean moreAiOn = isPresetOn("galaxy_ai_more");
        boolean headlineOn = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean modelOn = prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON);
        boolean repliesOn = SuggestionsConfig.prefs(this).getBoolean(
                SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);

        // Group: Galaxy AI
        boolean coreDim = isCategoryDimmed(CompatChecker.CAT_AI_CORE);
        int aiActiveCount = (masterOn ? 1 : 0) + (masterOn && aiOn ? 1 : 0);
        String aiSub = coreDim
                ? unavailableSubtitle(CompatChecker.CAT_AI_CORE, "Needs Android 11+")
                : (!masterOn ? "Paused"
                : (aiActiveCount + " active \u00b7 One UI " + Config.pretty(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI))
                + (aiOn ? " & AI " + aiVal : "")));
        list.add(new CatItem(CompatChecker.CAT_AI_CORE, "Galaxy AI", SquircleIconView.Kind.AI_CORE,
                "Galaxy AI & One UI 10", aiSub,
                masterOn ? tokens.accentText : tokens.textSecondary,
                coreDim, trailingBadgeFor(CompatChecker.CAT_AI_CORE),
                () -> openPage(Page.AI_CORE), false));

        boolean xmlDim = isCategoryDimmed(CompatChecker.CAT_AI_XML_PATCH);
        String xmlSub = xmlDim
                ? unavailableSubtitle(CompatChecker.CAT_AI_XML_PATCH, "System XML not found")
                : (device.floatingXmlMounted ? "Active \u00b7 Live bind-mounted (no reboot)"
                : (device.floatingXmlPatched ? "Active in ROM"
                : "Unlocks Settings > Galaxy AI (no reboot)"));
        list.add(new CatItem(CompatChecker.CAT_AI_XML_PATCH, "Galaxy AI", SquircleIconView.Kind.AI_XML_PATCH,
                "Live Galaxy AI XML Patcher", xmlSub,
                (device.floatingXmlMounted || device.floatingXmlPatched) ? tokens.green : tokens.textSecondary,
                xmlDim, trailingBadgeFor(CompatChecker.CAT_AI_XML_PATCH),
                () -> openPage(Page.AI_XML_PATCH), false));

        boolean selDim = isCategoryDimmed(CompatChecker.CAT_AI_SELECT);
        String selSub = selDim
                ? unavailableSubtitle(CompatChecker.CAT_AI_SELECT, "Needs Capture 6.3.50+")
                : (aiSelOn ? "Active \u00b7 Ask Bixby & Smart Capture" : "Off");
        list.add(new CatItem(CompatChecker.CAT_AI_SELECT, "Galaxy AI", SquircleIconView.Kind.AI_SELECT,
                "AI Select & Ask Bixby", selSub,
                aiSelOn ? tokens.accentText : tokens.textSecondary,
                selDim, trailingBadgeFor(CompatChecker.CAT_AI_SELECT),
                () -> openPage(Page.AI_SELECT), false));

        boolean assistDim = isCategoryDimmed(CompatChecker.CAT_WRITING_TRANSCRIPT);
        String assistSub = assistDim
                ? unavailableSubtitle(CompatChecker.CAT_WRITING_TRANSCRIPT, "Keyboard & Recorder not found")
                : (aiAssistOn ? "Active \u00b7 Keyboard, Recorder & Bixby" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_WRITING_TRANSCRIPT, "Galaxy AI", SquircleIconView.Kind.WRITING_TRANSCRIPT,
                "Writing, Transcript & Bixby AI", assistSub,
                aiAssistOn ? tokens.accentText : tokens.textSecondary,
                assistDim, trailingBadgeFor(CompatChecker.CAT_WRITING_TRANSCRIPT),
                () -> openPage(Page.WRITING_TRANSCRIPT), false));

        boolean photoDim = isCategoryDimmed(CompatChecker.CAT_OBJECT_ERASER);
        String photoSub = photoDim
                ? unavailableSubtitle(CompatChecker.CAT_OBJECT_ERASER, "Photo Editor not found")
                : (eraserOn ? "Active \u00b7 Gallery, Photo Editor & Studio" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_OBJECT_ERASER, "Galaxy AI", SquircleIconView.Kind.OBJECT_ERASER,
                "Photo Assist, Studio & Eraser", photoSub,
                eraserOn ? tokens.accentText : tokens.textSecondary,
                photoDim, trailingBadgeFor(CompatChecker.CAT_OBJECT_ERASER),
                () -> openPage(Page.OBJECT_ERASER), false));

        boolean healthDim = isCategoryDimmed(CompatChecker.CAT_HEALTH_ASSIST);
        String healthSub = healthDim
                ? unavailableSubtitle(CompatChecker.CAT_HEALTH_ASSIST, "Samsung Health not installed")
                : (healthOn ? "Active \u00b7 Samsung Health insights" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_HEALTH_ASSIST, "Galaxy AI", SquircleIconView.Kind.HEALTH_ASSIST,
                "Health Assist", healthSub,
                healthOn ? tokens.accentText : tokens.textSecondary,
                healthDim, trailingBadgeFor(CompatChecker.CAT_HEALTH_ASSIST),
                () -> openPage(Page.HEALTH_ASSIST), false));

        boolean nowDim = isCategoryDimmed(CompatChecker.CAT_NOW_SUITE);
        String nowSub = nowDim
                ? unavailableSubtitle(CompatChecker.CAT_NOW_SUITE, "Smart Suggestions not installed")
                : (nowOn ? "Active \u00b7 Now Brief, Nudge & Ambient" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_NOW_SUITE, "Galaxy AI", SquircleIconView.Kind.NOW_SUITE,
                "Now Brief, Now Nudge & Ambient", nowSub,
                nowOn ? tokens.accentText : tokens.textSecondary,
                nowDim, trailingBadgeFor(CompatChecker.CAT_NOW_SUITE),
                () -> openPage(Page.NOW_SUITE), false));

        boolean moreDim = isCategoryDimmed(CompatChecker.CAT_MORE_AI);
        String moreSub = moreDim
                ? unavailableSubtitle(CompatChecker.CAT_MORE_AI, "Needs Android 11+")
                : (moreAiOn ? "Active \u00b7 Call, Browser, Interpreter & Video" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_MORE_AI, "Galaxy AI", SquircleIconView.Kind.MORE_AI,
                "Call, Browsing & Video AI", moreSub,
                moreAiOn ? tokens.accentText : tokens.textSecondary,
                moreDim, trailingBadgeFor(CompatChecker.CAT_MORE_AI),
                () -> openPage(Page.MORE_AI), false));

        String repSub = repliesOn ? "Active \u00b7 On-device Gemma 4" : "Off";
        list.add(new CatItem(CompatChecker.CAT_SMART_REPLIES, "Galaxy AI", SquircleIconView.Kind.SMART_REPLIES,
                "Proactive Smart Replies", repSub,
                repliesOn ? tokens.accentText : tokens.textSecondary,
                false, null,
                () -> startActivity(new Intent(this, SuggestionsSettingsActivity.class)), repliesOn));

        // Group: Camera & System
        boolean torchDim = isCategoryDimmed(CompatChecker.CAT_TORCH_FIX);
        String torchSub = torchDim
                ? unavailableSubtitle(CompatChecker.CAT_TORCH_FIX, "Camera XML not found")
                : (device.torchBindMounted ? "Active \u00b7 Live bind-mounted"
                : (device.torchFlagPresent ? "Active in stock ROM" : "Ready to apply (no reboot)"));
        list.add(new CatItem(CompatChecker.CAT_TORCH_FIX, "Camera & System", SquircleIconView.Kind.TORCH_FIX,
                "Camera Assistant Torch Fix", torchSub,
                (device.torchBindMounted || device.torchFlagPresent) ? tokens.green : tokens.textSecondary,
                torchDim, trailingBadgeFor(CompatChecker.CAT_TORCH_FIX),
                () -> openPage(Page.TORCH_FIX), false));

        boolean hlDim = isCategoryDimmed(CompatChecker.CAT_HEADLINE);
        String hlSub = hlDim
                ? unavailableSubtitle(CompatChecker.CAT_HEADLINE, "Needs One UI 9.5 (Android 17)")
                : (headlineOn ? "Active \u00b7 System UI status pill" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_HEADLINE, "Camera & System", SquircleIconView.Kind.HEADLINE,
                "Samsung Headline", hlSub,
                headlineOn ? tokens.accentText : tokens.textSecondary,
                hlDim, trailingBadgeFor(CompatChecker.CAT_HEADLINE),
                () -> openPage(Page.HEADLINE), false));

        // Group: Device
        String idSub = modelOn
                ? ("Active \u00b7 " + prefs.getString(Config.K_MODEL, Config.D_MODEL))
                : "Keeping real phone identity (" + Build.MODEL + ")";
        list.add(new CatItem(CompatChecker.CAT_IDENTITY, "Device", SquircleIconView.Kind.IDENTITY,
                "Device Identity & Version", idSub,
                modelOn ? tokens.accentText : tokens.textSecondary,
                false, null,
                () -> openPage(Page.IDENTITY), false));

        return list;
    }

    private void renderFeaturesTab(LinearLayout content) {
        List<CatItem> categories = buildAllCategories();

        // Compact Readiness Strip + Personalized "What works on my phone" summary
        renderReadinessStrip(content, categories);

        // 1-tap inline risky-presets warning banner if CompatChecker flags actionId="fix_risky"
        renderRiskyPresetBannerIfNeeded(content);

        // Prominent setup CTA whenever module is inactive or settings sharing is blocked
        if (!worldReadable || !isModuleActive()) {
            LinearLayout warn = OneUiStyle.focusBlock(this, tokens);
            warn.setBackground(OneUiStyle.roundedBg(this, tokens.orangeSoft, 24));
            warn.setPadding(dp(18), dp(14), dp(18), dp(16));

            TextView wt = new TextView(this);
            wt.setText(!worldReadable
                    ? "Turn on Features Unlocker in Vector or LSPosed"
                    : "Module not active in this app yet");
            wt.setTextSize(14.5f);
            wt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            wt.setTextColor(tokens.orange);
            warn.addView(wt);

            TextView ws = new TextView(this);
            ws.setText(!worldReadable
                    ? "Hooked Samsung apps cannot read your toggles until Features Unlocker is enabled in Vector or LSPosed. Need the files?"
                    : "Enable Features Unlocker in Vector or LSPosed and reopen this app to activate hooks.");
            ws.setTextSize(12.5f);
            ws.setTextColor(tokens.textBody);
            ws.setPadding(0, dp(4), 0, 0);
            warn.addView(ws);

            TextView dlBtn = OneUiStyle.stadiumButton(this, tokens, "Open Setup & Downloads", true,
                    v -> openPage(Page.SETUP_DOWNLOADS));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dlp.topMargin = dp(12);
            warn.addView(dlBtn, dlp);
            content.addView(warn);
        }

        // Compact 1-tap First-Run Auto-Setup card (dismissible, re-openable in Gear > Settings & Updates)
        boolean dismissed = prefs.getBoolean(Config.K_SETUP_GUIDE_DISMISSED, Config.D_SETUP_GUIDE_DISMISSED);
        if (!dismissed) {
            renderAutoSetupCard(content);
        }

        Map<String, List<CatItem>> grouped = new LinkedHashMap<>();
        for (CatItem item : categories) {
            grouped.computeIfAbsent(item.group, k -> new ArrayList<>()).add(item);
        }
        renderGroupedCards(content, grouped);

        renderSupportCommunitySection(content);
    }

    private void renderReadinessStrip(LinearLayout content, List<CatItem> categories) {
        CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);
        boolean activeOk = isModuleActive() && worldReadable;

        LinearLayout strip = OneUiStyle.focusBlock(this, tokens);
        strip.setPadding(dp(18), dp(14), dp(18), dp(14));

        LinearLayout topRow = new LinearLayout(this);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView phoneTv = new TextView(this);
        phoneTv.setText(Build.MODEL + " \u00b7 " + summary.androidLabel);
        phoneTv.setTextSize(14f);
        phoneTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        phoneTv.setTextColor(tokens.textPrimary);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        plp.setMarginEnd(dp(8));
        topRow.addView(phoneTv, plp);

        topRow.addView(OneUiStyle.statusPill(
                this,
                activeOk ? "Module Active" : "Module Inactive",
                activeOk ? tokens.green : tokens.orange,
                activeOk ? tokens.greenSoft : tokens.orangeSoft));
        strip.addView(topRow);

        TextView headTv = new TextView(this);
        headTv.setText("What works on your phone: " + summary.headline);
        headTv.setTextSize(13.5f);
        headTv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        headTv.setTextColor(summary.portRom ? tokens.orange : tokens.accentText);
        headTv.setPadding(0, dp(8), 0, 0);
        strip.addView(headTv);

        TextView detailTv = new TextView(this);
        detailTv.setText(summary.detail);
        detailTv.setTextSize(12.5f);
        detailTv.setTextColor(tokens.textSecondary);
        detailTv.setPadding(0, dp(3), 0, dp(10));
        strip.addView(detailTv);

        LinearLayout quickRow = new LinearLayout(this);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView scopeChip = OneUiStyle.filterChip(this, tokens, "Scope checklist", true,
                v -> openPage(Page.SCOPE_CHECKLIST));
        LinearLayout.LayoutParams q1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        q1.setMarginEnd(dp(6));
        quickRow.addView(scopeChip, q1);

        TextView apkChip = OneUiStyle.filterChip(this, tokens, "Companion APKs", false,
                v -> openPage(Page.COMPANION_APKS));
        LinearLayout.LayoutParams q2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        q2.setMarginStart(dp(6));
        quickRow.addView(apkChip, q2);

        strip.addView(quickRow);
        content.addView(strip);
    }

    private void renderRiskyPresetBannerIfNeeded(LinearLayout content) {
        List<CompatChecker.DiagnosticTip> tips = currentDiagnosticTips();
        for (CompatChecker.DiagnosticTip tip : tips) {
            if ("fix_risky".equals(tip.actionId)) {
                LinearLayout card = OneUiStyle.bannerCard(
                        this, tokens, tokens.orangeSoft, tokens.orange, tip.title, tip.detail);
                TextView fixBtn = OneUiStyle.stadiumButton(this, tokens, "Switch off risky presets", true, v -> {
                    switchOffRiskyPresets();
                });
                LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                flp.topMargin = dp(10);
                card.addView(fixBtn, flp);
                content.addView(card);
                break;
            }
        }
    }

    private void switchOffRiskyPresets() {
        prefs.edit()
                .putBoolean(Config.K_PRESET_PREFIX + "samsung_camera", false)
                .putBoolean(Config.K_PRESET_PREFIX + "store", false)
                .putBoolean(Config.K_PRESET_PREFIX + "settings", false)
                .putBoolean(Config.K_ANY_SCOPED, false)
                .commit();
        onAutoSaved();
        renderPage();
        toast("Risky presets switched off.");
    }

    private List<CompatChecker.DiagnosticTip> currentDiagnosticTips() {
        return CompatChecker.diagnoseIssues(
                device,
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST),
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE),
                readPresetMap(),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED));
    }

    private void renderAutoSetupCard(LinearLayout content) {
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView emblem = OneUiStyle.heroEmblem(this, R.drawable.hero_emblem_v3, 46, 14,
                "Features Unlocker emblem");
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(46), dp(46));
        elp.setMarginEnd(dp(12));
        headRow.addView(emblem, elp);

        TextView title = new TextView(this);
        title.setText("Quick setup for your phone");
        title.setTextSize(16f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        title.setTextColor(tokens.textPrimary);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(8));
        headRow.addView(title, tlp);

        TextView dismissBtn = OneUiStyle.filterChip(this, tokens, "Dismiss", false, v -> {
            prefs.edit().putBoolean(Config.K_SETUP_GUIDE_DISMISSED, true).commit();
            toast("Setup card hidden. Reopen it anytime from Settings > Show quick walkthrough.");
            renderPage();
        });
        dismissBtn.setContentDescription("Dismiss quick setup card");
        headRow.addView(dismissBtn);
        card.addView(headRow);

        TextView desc = new TextView(this);
        desc.setText("Automatically turns on only the safe features that work on your " + Build.MODEL
                + " and leaves unsupported or risky switches off.");
        desc.setTextSize(13f);
        desc.setTextColor(tokens.textSecondary);
        desc.setPadding(0, dp(10), 0, dp(12));
        card.addView(desc);

        TextView autoBtn = OneUiStyle.stadiumButton(this, tokens, "Auto-set up for my phone", true,
                v -> runOneTapAutoSetup());
        card.addView(autoBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout secondRow = new LinearLayout(this);
        secondRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams srlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        srlp.topMargin = dp(8);

        TextView walkBtn = OneUiStyle.stadiumButton(this, tokens, "3-step guide", false,
                v -> openPage(Page.WALKTHROUGH));
        walkBtn.setMaxLines(1);
        walkBtn.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        wl.setMarginEnd(dp(4));
        secondRow.addView(walkBtn, wl);

        TextView dlBtn = OneUiStyle.stadiumButton(this, tokens, "Setup & Downloads", false,
                v -> openPage(Page.SETUP_DOWNLOADS));
        dlBtn.setMaxLines(1);
        dlBtn.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dr = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        dr.setMarginStart(dp(4));
        secondRow.addView(dlBtn, dr);

        card.addView(secondRow, srlp);
        content.addView(card);
    }

    private void runOneTapAutoSetup() {
        Map<String, Object> rec = CompatChecker.computeAutoSetupPrefs(device);
        SharedPreferences.Editor ed = prefs.edit();
        int enabledCount = 0;
        for (Map.Entry<String, Object> e : rec.entrySet()) {
            String k = e.getKey();
            Object v = e.getValue();
            if (v instanceof Boolean) {
                boolean b = (Boolean) v;
                ed.putBoolean(k, b);
                if (b && !Config.K_FEATURES.equals(k) && !Config.K_GETPROP.equals(k)) {
                    enabledCount++;
                }
            } else if (v instanceof Integer) {
                ed.putInt(k, (Integer) v);
            } else if (v instanceof String) {
                ed.putString(k, (String) v);
            }
        }
        ed.commit();
        applyBarDismissed = false;
        pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
        renderPage();
        syncApplyBar();
        toast("Auto-setup applied (" + enabledCount + " safe options enabled). Tap Apply & restart below.");
    }

    // ==================== UPGRADED APPS TAB (FOCUS-SAFE LIVE SEARCH & FILTERS) ====================
    private void renderAppsTab(LinearLayout content) {
        // Focus-safe Search Bar (stays mounted while dynamic list updates in-place!)
        final EditText searchInput = OneUiStyle.searchBar(
                this, tokens, "Search apps or package names...", appsSearchQuery);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.setMargins(dp(4), 0, dp(4), dp(10));
        content.addView(searchInput, slp);

        final LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crlp.setMargins(dp(4), 0, dp(4), dp(8));
        content.addView(chipRow, crlp);

        final LinearLayout appsListContainer = new LinearLayout(this);
        appsListContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(appsListContainer, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final Runnable refreshChipsAndList = new Runnable() {
            @Override
            public void run() {
                populateAppsFilterChips(chipRow, this);
                populateAppsList(appsListContainer);
            }
        };

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override
            public void afterTextChanged(Editable s) {
                appsSearchQuery = s == null ? "" : s.toString();
                populateAppsList(appsListContainer);
            }
        });

        refreshChipsAndList.run();
    }

    private void populateAppsFilterChips(LinearLayout chipRow, final Runnable onFilterChange) {
        chipRow.removeAllViews();
        String[][] filters = {
                {"all", "All"},
                {"installed", "Installed"},
                {"enabled", "Enabled"}
        };
        for (int i = 0; i < filters.length; i++) {
            final String key = filters[i][0];
            String label = filters[i][1];
            boolean sel = key.equals(appsFilter);
            TextView chip = OneUiStyle.filterChip(this, tokens, label, sel, v -> {
                if (!key.equals(appsFilter)) {
                    appsFilter = key;
                    onFilterChange.run();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < filters.length - 1) lp.setMarginEnd(dp(8));
            chipRow.addView(chip, lp);
        }
    }

    private void populateAppsList(final LinearLayout container) {
        container.removeAllViews();
        String query = appsSearchQuery == null ? "" : appsSearchQuery.trim().toLowerCase(Locale.ROOT);
        boolean filtering = !query.isEmpty() || !"all".equals(appsFilter);
        int shownTotal = 0;

        shownTotal += addFilteredPresetSection(container, "Galaxy AI Assistants",
                new String[]{"aiselect", "writing_assist", "transcript_assist", "bixby", "health_assist", "now_suite", "galaxy_ai_more"},
                query, container);

        shownTotal += addFilteredPresetSection(container, "Photo, Video & Creative",
                new String[]{"photoeditor", "samsungapps"},
                query, container);

        shownTotal += addFilteredPresetSection(container, "One UI & Good Lock",
                new String[]{"goodlock", "camera", "test"},
                query, container);

        // Section 4: Experimental & Risky
        List<String> matchingRisky = new ArrayList<>();
        for (String id : new String[]{"samsung_camera", "store", "settings"}) {
            if (matchesPresetFilter(id, query)) matchingRisky.add(id);
        }
        boolean anyScopedMatches = matchesAnyScopedFilter(query);

        if (!matchingRisky.isEmpty() || anyScopedMatches) {
            shownTotal += matchingRisky.size() + (anyScopedMatches ? 1 : 0);
            container.addView(OneUiStyle.sectionHeader(this, tokens, "Experimental & Risky"));
            LinearLayout riskyBlock = OneUiStyle.focusBlock(this, tokens);
            boolean autoOpen = filtering || riskyAppsExpanded;
            riskyBlock.addView(OneUiStyle.actionRow(this, tokens,
                    "Show experimental & risky apps",
                    "Samsung Camera, Galaxy Store, Settings, and custom scope",
                    autoOpen ? "Hide" : "Show", tokens.orange, tokens.orangeSoft,
                    v -> {
                        riskyAppsExpanded = !riskyAppsExpanded;
                        populateAppsList(container);
                    }));
            if (autoOpen) {
                for (String id : matchingRisky) {
                    riskyBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
                    if ("samsung_camera".equals(id)) {
                        addPresetRow(riskyBlock, id, "Samsung Camera (experimental)",
                                "Off by default. Non-S26 camera builds can crash when spoofed. Model spoof is always skipped inside Camera.",
                                container);
                    } else if ("store".equals(id)) {
                        addPresetRow(riskyBlock, id, "Galaxy Store (risky)",
                                "May offer apps that will not run on your phone.",
                                container);
                    } else {
                        addPresetRow(riskyBlock, id, "Android Settings (risky)",
                                "Can crash Android Settings. Use Live Galaxy AI XML Patcher instead.",
                                container);
                    }
                }
                if (anyScopedMatches) {
                    riskyBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
                    OneUiStyle.switchRow(riskyBlock, this, tokens,
                            "Allow any other scoped app",
                            "Hook any app ticked in Vector or LSPosed even if not listed above",
                            prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                            (btn, checked) -> {
                                prefs.edit().putBoolean(Config.K_ANY_SCOPED, checked).commit();
                                onAutoSaved();
                                if ("enabled".equals(appsFilter)) populateAppsList(container);
                            });
                }
            }
            container.addView(riskyBlock);
        }

        if (shownTotal == 0) {
            addNoteCard(container, "No matching apps",
                    "No app presets matched your search or filter. Try clearing the search box or tapping All.");
        }

        if (!filtering) {
            addNoteCard(container, "Built-in safety blocklist",
                    "Sensitive system apps are never spoofed even if ticked: Android System, Phone, Launcher, Samsung Pay/Wallet, Knox, Samsung Account, Find My Mobile, and Google Play services.");

            container.addView(OneUiStyle.sectionHeader(this, tokens, "Phone & One UI Compatibility"));
            renderCompatibilityCard(container);
        }
    }

    private int addFilteredPresetSection(LinearLayout parent, String header, String[] ids,
                                         String query, LinearLayout listContainer) {
        List<String> matched = new ArrayList<>();
        for (String id : ids) {
            if (matchesPresetFilter(id, query)) matched.add(id);
        }
        if (matched.isEmpty()) return 0;
        parent.addView(OneUiStyle.sectionHeader(this, tokens, header));
        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        for (int i = 0; i < matched.size(); i++) {
            String id = matched.get(i);
            addPresetRow(block, id, friendlyPresetTitle(id), friendlyPresetDesc(id), listContainer);
            if (i < matched.size() - 1) {
                block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            }
        }
        parent.addView(block);
        return matched.size();
    }

    private boolean matchesPresetFilter(String id, String queryLower) {
        if ("enabled".equals(appsFilter) && !isPresetOn(id)) return false;
        if ("installed".equals(appsFilter) && countInstalledForPreset(id) == 0) return false;
        if (queryLower == null || queryLower.isEmpty()) return true;
        if (id.toLowerCase(Locale.ROOT).contains(queryLower)) return true;
        if (friendlyPresetTitle(id).toLowerCase(Locale.ROOT).contains(queryLower)) return true;
        if (friendlyPresetDesc(id).toLowerCase(Locale.ROOT).contains(queryLower)) return true;
        String[] pkgs = Config.PRESETS.get(id);
        if (pkgs != null) {
            for (String p : pkgs) {
                if (p.toLowerCase(Locale.ROOT).contains(queryLower)) return true;
            }
        }
        return false;
    }

    private boolean matchesAnyScopedFilter(String queryLower) {
        if ("enabled".equals(appsFilter) && !prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED)) return false;
        if ("installed".equals(appsFilter)) return false;
        if (queryLower == null || queryLower.isEmpty()) return true;
        return "allow any other scoped app custom scope".contains(queryLower);
    }

    private int countInstalledForPreset(String id) {
        String[] pkgs = Config.PRESETS.get(id);
        if (pkgs == null) return 0;
        int n = 0;
        for (String p : pkgs) {
            if (pkgVersion(p) != null) n++;
        }
        return n;
    }

    private String friendlyPresetTitle(String id) {
        if ("aiselect".equals(id)) return "AI Select & Ask Bixby";
        if ("writing_assist".equals(id)) return "Writing Assist";
        if ("transcript_assist".equals(id)) return "Transcript Assist";
        if ("bixby".equals(id)) return "Bixby AI";
        if ("health_assist".equals(id)) return "Health Assist";
        if ("now_suite".equals(id)) return "Now Brief, Nudge & Ambient";
        if ("galaxy_ai_more".equals(id)) return "Call, Browsing, Interpreter & Video AI";
        if ("photoeditor".equals(id)) return "Photo Assist & Creative Studio";
        if ("samsungapps".equals(id)) return "Gallery, Notes, Tips & SoundAlive";
        if ("goodlock".equals(id)) return "Good Lock & Modules";
        if ("camera".equals(id)) return "Clock & Weather";
        if ("test".equals(id)) return "Standalone Spoof Check App";
        String lbl = Config.PRESET_LABELS.get(id);
        return lbl != null ? lbl : id;
    }

    private String friendlyPresetDesc(String id) {
        if ("aiselect".equals(id)) return "Samsung Capture (Ask Bixby & My Collection)";
        if ("writing_assist".equals(id)) return "Samsung Keyboard, IntelliVoice & Core Services";
        if ("transcript_assist".equals(id)) return "Samsung Voice Recorder";
        if ("bixby".equals(id)) return "Bixby Agent & Voice Wakeup";
        if ("health_assist".equals(id)) return "Samsung Health";
        if ("now_suite".equals(id)) return "Smart Suggestions & Wallpaper Dressroom";
        if ("galaxy_ai_more".equals(id)) return "Samsung Internet, Phone, Interpreter, Video & Audio AI";
        if ("photoeditor".equals(id)) return "Photo Editor, Remaster, Creative Studio, Cloud Core & AI Core";
        if ("samsungapps".equals(id)) return "Gallery, Notes, Tips, Members & SoundAlive";
        if ("goodlock".equals(id)) return "Good Lock, QuickStar, Home Up, MultiStar & LockStar";
        if ("camera".equals(id)) return "Samsung Clock & Weather";
        if ("test".equals(id)) return "Optional companion verification app";
        String[] pkgs = Config.PRESETS.get(id);
        return pkgs == null ? "" : String.join(", ", pkgs);
    }

    private void addPresetRow(LinearLayout parent, final String id, String title, String subtitle,
                              final LinearLayout listContainer) {
        String[] pkgs = Config.PRESETS.get(id);
        int installed = countInstalledForPreset(id);
        int total = pkgs == null ? 0 : pkgs.length;
        boolean anyInstalled = installed > 0;
        String pillText = anyInstalled
                ? (total > 1 ? ("Installed (" + installed + "/" + total + ")") : "Installed")
                : "Not installed";

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(20), dp(12), dp(18), dp(12));
        row.setBackground(OneUiStyle.rippleBg(this, 0x00000000, tokens.ripple, 0));

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(10));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(15.5f);
        tvTitle.setTextColor(tokens.textPrimary);
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextSize(12.5f);
            tvSub.setTextColor(tokens.textSecondary);
            tvSub.setPadding(0, dp(2), 0, 0);
            textCol.addView(tvSub);
        }

        LinearLayout pillRow = new LinearLayout(this);
        pillRow.setOrientation(LinearLayout.HORIZONTAL);
        pillRow.setPadding(0, dp(6), 0, 0);
        pillRow.addView(OneUiStyle.statusPill(
                this, pillText,
                anyInstalled ? tokens.green : tokens.textSecondary,
                anyInstalled ? tokens.greenSoft : tokens.pill));
        textCol.addView(pillRow);

        row.addView(textCol, tlp);

        Switch sw = new Switch(this);
        sw.setChecked(isPresetOn(id));
        OneUiStyle.styleSwitch(sw, tokens);
        sw.setOnCheckedChangeListener((btn, checked) -> {
            OneUiHaptics.play(btn, checked ? OneUiHaptics.Effect.TOGGLE_ON : OneUiHaptics.Effect.TOGGLE_OFF);
            togglePresetWithFeatureSync(id, checked);
            onAutoSaved();
            if ("enabled".equals(appsFilter) && listContainer != null) {
                populateAppsList(listContainer);
            }
        });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        OneUiStyle.applyPressFeedback(row, false);
        parent.addView(row);
    }

    /** Keeps Apps-tab AI presets synchronized with their corresponding feature flags. */
    private void togglePresetWithFeatureSync(String presetId, boolean checked) {
        SharedPreferences.Editor ed = prefs.edit();
        ed.putBoolean(Config.K_PRESET_PREFIX + presetId, checked);
        if ("writing_assist".equals(presetId) || "transcript_assist".equals(presetId) || "bixby".equals(presetId)) {
            if (checked) {
                ed.putBoolean(Config.K_AI_ASSIST_SUITE, true);
            } else {
                boolean anyOther = (!"writing_assist".equals(presetId) && isPresetOn("writing_assist"))
                        || (!"transcript_assist".equals(presetId) && isPresetOn("transcript_assist"))
                        || (!"bixby".equals(presetId) && isPresetOn("bixby"));
                if (!anyOther) {
                    ed.putBoolean(Config.K_AI_ASSIST_SUITE, false);
                }
            }
        } else if ("photoeditor".equals(presetId)) {
            ed.putBoolean(Config.K_OBJECT_ERASER, checked);
        } else if ("health_assist".equals(presetId)) {
            ed.putBoolean(Config.K_HEALTH_ASSIST, checked);
        } else if ("now_suite".equals(presetId)) {
            ed.putBoolean(Config.K_NOW_SUITE, checked);
        }
        ed.commit();
    }

    private void renderGroupedCards(LinearLayout content, Map<String, List<CatItem>> grouped) {
        for (Map.Entry<String, List<CatItem>> entry : grouped.entrySet()) {
            content.addView(OneUiStyle.sectionHeader(this, tokens, entry.getKey()));
            boolean groupAurora = false;
            for (CatItem it : entry.getValue()) {
                if (it.auroraHighlight) { groupAurora = true; break; }
            }
            LinearLayout block = OneUiStyle.focusBlock(this, tokens);
            List<CatItem> items = entry.getValue();
            for (int i = 0; i < items.size(); i++) {
                CatItem it = items.get(i);
                block.addView(OneUiStyle.categoryRow(
                        this, tokens, it.icon, it.title, it.subtitle, it.subColor,
                        it.dimmed, it.trailingBadge,
                        v -> it.onClick.run()));
                if (i < items.size() - 1) {
                    block.addView(OneUiStyle.indentedDivider(this, tokens, 72));
                }
            }
            if (groupAurora) {
                AuroraBorderLayout aurora = new AuroraBorderLayout(this, 26f, 1.8f);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                alp.bottomMargin = dp(14);
                LinearLayout.LayoutParams innerLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                innerLp.bottomMargin = 0;
                block.setLayoutParams(innerLp);
                aurora.addView(block);
                aurora.setAuroraActive(true);
                content.addView(aurora, alp);
            } else {
                content.addView(block);
            }
        }
    }

    private void renderCompatibilityCard(LinearLayout parent) {
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        for (int i = 0; i < CompatChecker.COMPAT_ROWS.length; i++) {
            String[] r = CompatChecker.COMPAT_ROWS[i];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(20), dp(14), dp(20), dp(14));
            TextView h = new TextView(this);
            h.setText(r[0]);
            h.setTextSize(14.5f);
            h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            h.setTextColor(tokens.textPrimary);
            row.addView(h);
            TextView d = new TextView(this);
            d.setText(r[1]);
            d.setTextSize(12.5f);
            d.setTextColor(tokens.textSecondary);
            d.setPadding(0, dp(3), 0, 0);
            row.addView(d);
            card.addView(row);
            if (i < CompatChecker.COMPAT_ROWS.length - 1) {
                card.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            }
        }
        parent.addView(card);
    }

    /**
     * Renders an explanation card + explicit Manual override (advanced) switch when a category is
     * marked unavailable on this phone. Returns true if controls on this screen should be unlocked.
     */
    private boolean renderAvailabilityGate(LinearLayout content, final String catKey) {
        CompatChecker.FeatureStatus st = compat.get(catKey);
        if (st == null || st.available) {
            return true;
        }
        content.addView(OneUiStyle.bannerCard(
                this, tokens, tokens.orangeSoft, tokens.orange,
                "Why this is unavailable on your phone",
                st.detail));

        boolean overrideOn = isManualOverrideOn(catKey);
        LinearLayout ovCard = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(ovCard, this, tokens,
                "Manual override (advanced)",
                "Unlock these controls anyway. Use only if you installed custom ports or companion APKs.",
                overrideOn,
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_OVERRIDE_PREFIX + catKey, checked).commit();
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    renderPage();
                });
        content.addView(ovCard);
        return overrideOn;
    }

    private void addTechnicalFlagsSection(LinearLayout content, final String key, String summary, String flagsBody) {
        boolean expanded = expandedTechFlags.contains(key);
        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        block.addView(OneUiStyle.actionRow(this, tokens,
                "Show technical flags",
                summary,
                expanded ? "Hide" : "Show", tokens.textSecondary, tokens.pill,
                v -> {
                    if (expanded) expandedTechFlags.remove(key);
                    else expandedTechFlags.add(key);
                    renderPage();
                }));
        if (expanded) {
            block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            TextView tv = new TextView(this);
            tv.setText(flagsBody);
            tv.setTextSize(11.5f);
            tv.setTypeface(Typeface.MONOSPACE);
            tv.setTextColor(tokens.textSecondary);
            tv.setTextIsSelectable(true);
            tv.setPadding(dp(20), dp(12), dp(20), dp(16));
            block.addView(tv);
        }
        content.addView(block);
    }

    /** Adds 1-tap Galaxy AI settings, companion app shortcut (when installed), and per-feature restart button. */
    private void addAiQuickActionsCard(LinearLayout content, String appLabel, String appPkg,
                                       final List<String> restartPkgs, final boolean includeSystemUi) {
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Quick actions"));
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));

        TextView aiSettingsBtn = OneUiStyle.stadiumButton(this, tokens,
                "Open Samsung Galaxy AI settings", true, v -> openSamsungGalaxyAiSettings());
        card.addView(aiSettingsBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (appPkg != null && appLabel != null) {
            final Intent launch = safeLaunchIntent(appPkg);
            if (launch != null) {
                TextView appBtn = OneUiStyle.stadiumButton(this, tokens, "Open " + appLabel, false, v -> {
                    try {
                        startActivity(launch);
                    } catch (Throwable t) {
                        toast("Could not open " + appLabel + ".");
                    }
                });
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                alp.topMargin = dp(8);
                card.addView(appBtn, alp);
            }
        }

        TextView restartBtn = OneUiStyle.stadiumButton(this, tokens,
                "Restart this feature's apps", false, v -> {
                    RestartHelper.RestartPlan plan;
                    if (restartPkgs == null) {
                        plan = RestartHelper.computePlan(null, readSnapshot());
                    } else {
                        plan = RestartHelper.planForPackages(restartPkgs, includeSystemUi);
                    }
                    if (!plan.hasActions()) {
                        toast("No apps need restarting for this feature.");
                    } else {
                        promptRestart(plan);
                    }
                });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(8);
        card.addView(restartBtn, rlp);

        content.addView(card);
    }

    private void openSamsungGalaxyAiSettings() {
        Intent aiIntent = new Intent("com.samsung.android.settings.action.INTELLIGENCE_SERVICE_SETTINGS");
        try {
            startActivity(aiIntent);
            return;
        } catch (Throwable ignored) {}
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            toast("Opened Settings. Look for Galaxy AI under Advanced features.");
        } catch (Throwable t) {
            toast("Could not open device Settings.");
        }
    }

    private Intent safeLaunchIntent(String pkg) {
        if (pkg == null) return null;
        try {
            return getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (Throwable t) {
            return null;
        }
    }

    // ==================== DETAIL: GALAXY AI & ONE UI 10 ====================
    private void renderAiCoreDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Galaxy AI & One UI 10", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_AI_CORE);

        LinearLayout mainBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Master spoof switch",
                "Turns spoofing on or off for all apps you enabled",
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_ENABLED, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Enable Galaxy AI features (AI 20271)",
                "Unlocks Samsung Galaxy AI menus and capabilities inside hooked Samsung apps",
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_AI_VERSION_ON, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "One UI 10 system features",
                "Lets hooked Samsung apps see One UI 10 capability checks as supported",
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_FEATURES, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Answer command-line version checks",
                "Returns matching One UI values when an app checks via system shell",
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_GETPROP, checked).commit(); onAutoSaved(); });
        content.addView(mainBlock);

        addAiQuickActionsCard(content, null, null, null, false);

        // Collapsible Advanced Numeric Values
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Advanced values"));
        LinearLayout advBlock = OneUiStyle.focusBlock(this, tokens);
        advBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Custom One UI, SEP & AI numbers",
                "Current: One UI " + prefs.getInt(Config.K_ONEUI, Config.D_ONEUI)
                        + " \u00b7 SEP " + prefs.getInt(Config.K_SEP, Config.D_SEP)
                        + " \u00b7 AI " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION),
                advancedNumericExpanded ? "Hide" : "Edit", tokens.accentText, tokens.pillActive,
                v -> { advancedNumericExpanded = !advancedNumericExpanded; renderPage(); }));

        if (advancedNumericExpanded) {
            advBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            LinearLayout form = new LinearLayout(this);
            form.setOrientation(LinearLayout.VERTICAL);
            form.setPadding(dp(20), dp(14), dp(20), dp(18));

            addFieldLabel(form, "One UI version code (100000 = One UI 10.0)");
            EditText etOneUi = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI)), "100000", InputType.TYPE_CLASS_NUMBER);
            etOneUi.setEnabled(unlocked);
            form.addView(etOneUi);

            addFieldLabel(form, "Samsung platform code (190000 = One UI 10)");
            EditText etSep = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_SEP, Config.D_SEP)), "190000", InputType.TYPE_CLASS_NUMBER);
            etSep.setEnabled(unlocked);
            form.addView(etSep);

            addFieldLabel(form, "Galaxy AI version (20271 unlocks One UI 10 AI UI)");
            EditText etAi = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION)), "20271", InputType.TYPE_CLASS_NUMBER);
            etAi.setEnabled(unlocked);
            form.addView(etAi);

            TextView saveBtn = OneUiStyle.stadiumButton(this, tokens, "Save numeric values", true, v -> {
                if (!unlocked) return;
                int o = parse(etOneUi.getText().toString());
                int s = parse(etSep.getText().toString());
                int ai = parse(etAi.getText().toString());
                if (o < 10000 || o > 990000 || s < 100000 || s > 990000) {
                    toast("Values look out of range. Use numbers like 100000 and 190000.");
                    return;
                }
                if (!Config.validAiVersion(ai)) {
                    toast("AI version must be 5 digits like 20271 (20200 to 20999).");
                    return;
                }
                prefs.edit().putInt(Config.K_ONEUI, o).putInt(Config.K_SEP, s).putInt(Config.K_AI_VERSION, ai).commit();
                toast("Numeric values saved.");
                onAutoSaved();
                renderPage();
            });
            applyEnabledState(saveBtn, unlocked);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(14);
            form.addView(saveBtn, slp);
            advBlock.addView(form);
        }
        content.addView(advBlock);

        addTechnicalFlagsSection(content, "ai_core",
                "View exact system properties and SemFloatingFeature keys",
                "ro.build.version.oneui = " + prefs.getInt(Config.K_ONEUI, Config.D_ONEUI) + "\n"
                        + "ro.build.version.sep / SEM_PLATFORM_INT = " + prefs.getInt(Config.K_SEP, Config.D_SEP) + "\n"
                        + "hasSystemFeature: com.samsung.android.oneui.version.*\n"
                        + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.FF_FRAMEWORK_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.FF_DISABLE_NATIVE_AI + " = FALSE\n"
                        + Config.FF_COMMON_SUPPORT_GENAI + " = TRUE");
    }

    // ==================== DETAIL: LIVE GALAXY AI XML PATCHER ====================
    private void renderAiXmlPatchDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Live Galaxy AI XML Patcher", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_AI_XML_PATCH);
        FloatingFeaturePatchHelper.PatchStatus ps = FloatingFeaturePatchHelper.probeReadOnly();

        LinearLayout statusCard = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(statusCard, "Galaxy AI XML status",
                ps.shortLabel(),
                ps.bindMounted ? "Live mounted" : (ps.aiPatched ? "Active" : "Not patched"),
                ps.aiPatched || ps.bindMounted);
        statusCard.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusCard, "System floating feature file",
                FloatingFeaturePatchHelper.FLOATING_FEATURE_PATH,
                ps.xmlExists ? "Present" : "Missing", ps.xmlExists);
        statusCard.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusCard, "Boot persistence module",
                ps.bootModuleInstalled ? "Installed in KernelSU / Magisk" : "Live-only until installed",
                ps.bootModuleInstalled ? "Installed" : "Optional", ps.bootModuleInstalled);
        content.addView(statusCard);

        LinearLayout optCard = OneUiStyle.focusBlock(this, tokens);
        String sepBoostDesc = CompatChecker.isSepLiteCategory(device.sepCategory)
                ? "Detected " + device.sepCategory.trim()
                        + " on this phone. Turn this ON before tapping Apply live so Bixby and Ask Bixby unlock cleanly."
                : "Optional for budget Galaxy A-series phones where Bixby or Galaxy AI menus stay hidden. Keeps all camera, display, and hardware settings intact.";
        OneUiStyle.switchRow(optCard, this, tokens,
                "A-series / Bixby sep_basic boost",
                sepBoostDesc,
                prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST), unlocked,
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_FF_SEP_BASIC_BOOST, checked).commit();
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                });
        content.addView(optCard);

        LinearLayout actCard = OneUiStyle.focusBlock(this, tokens);
        actCard.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView liveBtn = OneUiStyle.stadiumButton(this, tokens,
                "Apply AI XML patch live (no reboot)", true, v -> { if (unlocked) runAiXmlLive(); });
        applyEnabledState(liveBtn, unlocked);
        actCard.addView(liveBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView installBtn = OneUiStyle.stadiumButton(this, tokens,
                "Install persistent boot module", false, v -> { if (unlocked) runAiXmlInstall(); });
        applyEnabledState(installBtn, unlocked);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        actCard.addView(installBtn, ilp);

        TextView removeBtn = OneUiStyle.stadiumButton(this, tokens,
                "Remove patch live (no reboot)", false, v -> { if (unlocked) runAiXmlRemove(); });
        applyEnabledState(removeBtn, unlocked);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        actCard.addView(removeBtn, rlp);

        TextView saveZipBtn = OneUiStyle.stadiumButton(this, tokens,
                "Save zip to phone", false, v -> { if (unlocked) startAiXmlZipExport(); });
        applyEnabledState(saveZipBtn, unlocked);
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zlp.topMargin = dp(10);
        actCard.addView(saveZipBtn, zlp);

        TextView openAiBtn = OneUiStyle.stadiumButton(this, tokens,
                "Open Samsung Galaxy AI settings", false, v -> openSamsungGalaxyAiSettings());
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(10);
        actCard.addView(openAiBtn, olp);
        content.addView(actCard);

        int tagCount = FloatingFeaturePatchHelper.SAFE_AI_TAGS.size();
        addNoteCard(content, "Why use the Live AI XML Patcher?",
                "This unlocks Settings > Galaxy AI system-wide WITHOUT hooking Android Settings, avoiding Settings crashes.\n\n"
                        + "Safe Galaxy AI mode is the default: it patches " + tagCount + " verified Galaxy AI tags onto a copy of your own phone's XML and bind-mounts it live with ZERO reboot, keeping DirtyFrag and temporary root intact. All your stock camera, screen, and hardware tags stay untouched.");

        StringBuilder tagDump = new StringBuilder();
        for (Map.Entry<String, String> e : FloatingFeaturePatchHelper.SAFE_AI_TAGS.entrySet()) {
            tagDump.append(e.getKey()).append(" = ")
                    .append(e.getValue().isEmpty() ? "(empty)" : e.getValue()).append("\n");
        }
        tagDump.append("(optional boost) ").append(FloatingFeaturePatchHelper.SEP_CATEGORY_KEY)
                .append(" = ").append(FloatingFeaturePatchHelper.SEP_CATEGORY_VALUE);
        addTechnicalFlagsSection(content, "ai_xml_patch",
                "View the " + tagCount + " Safe Galaxy AI XML tags patched in-place",
                tagDump.toString());
    }

    private void runAiXmlLive() {
        final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        if (!runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.applyLiveWithRoot(sepBasic);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                new AlertDialog.Builder(this)
                        .setTitle(r.ok ? "Galaxy AI XML patch active" : "Galaxy AI XML patch")
                        .setMessage(r.message)
                        .setPositiveButton("OK", (d, w) -> {
                            device = CompatChecker.probe(this, worldReadable, isModuleActive());
                            compat = CompatChecker.evaluate(device);
                            renderPage();
                        })
                        .show();
            });
        })) return;
        toast("Applying Galaxy AI XML patch live (no reboot)...");
    }

    private void runAiXmlInstall() {
        final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
        if (!runExclusiveAsync(() -> {
            final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.installWithRoot(
                    getApplicationContext(), sepBasic);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                new AlertDialog.Builder(this)
                        .setTitle(r.ok ? "Boot module installed" : "Boot module install")
                        .setMessage(r.message)
                        .setPositiveButton("OK", (d, w) -> {
                            device = CompatChecker.probe(this, worldReadable, isModuleActive());
                            compat = CompatChecker.evaluate(device);
                            renderPage();
                        })
                        .show();
            });
        })) return;
        toast("Installing persistent Galaxy AI XML boot module...");
    }

    private void runAiXmlRemove() {
        new AlertDialog.Builder(this)
                .setTitle("Remove AI XML patch live?")
                .setMessage("This restores your stock floating_feature.xml right away with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (!runExclusiveAsync(() -> {
                        final FloatingFeaturePatchHelper.ActionResult r = FloatingFeaturePatchHelper.removeWithRoot();
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                            else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                            new AlertDialog.Builder(this)
                                    .setTitle(r.ok ? "Patch removed" : "Remove patch")
                                    .setMessage(r.message)
                                    .setPositiveButton("OK", (d2, w2) -> {
                                        device = CompatChecker.probe(this, worldReadable, isModuleActive());
                                        compat = CompatChecker.evaluate(device);
                                        renderPage();
                                    })
                                    .show();
                        });
                    })) return;
                    toast("Removing AI XML patch live...");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startAiXmlZipExport() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, FloatingFeaturePatchHelper.ZIP_FILENAME);
        try {
            startActivityForResult(i, REQ_EXPORT_AI_XML_ZIP);
        } catch (Throwable t) {
            toast("Could not open file saver.");
        }
    }

    // ==================== DETAIL: AI SELECT & ASK BIXBY ====================
    private void renderAiSelectDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "AI Select & Ask Bixby", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_AI_SELECT);

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable AI Select & Ask Bixby",
                "Unlocks Ask Bixby and My Collection UI inside Samsung Capture (also enables Bixby support on A-series phones)",
                isPresetOn("aiselect"), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit(); onAutoSaved(); });
        content.addView(block);

        addAiQuickActionsCard(content, "Bixby", "com.samsung.android.bixby.agent",
                Arrays.asList("com.samsung.android.app.smartcapture",
                        "com.samsung.android.bixby.agent",
                        "com.samsung.android.bixby.wakeup"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected companion apps"));
        LinearLayout prereq = OneUiStyle.focusBlock(this, tokens);
        boolean capOk = device.smartCaptureVer != null && CompatChecker.compareDottedVersion(device.smartCaptureVer, CompatChecker.MIN_SMARTCAPTURE_VER) >= 0;
        boolean bixOk = device.bixbyVer != null && CompatChecker.compareDottedVersion(device.bixbyVer, CompatChecker.MIN_BIXBY_VER) >= 0;
        addPrereqRow(prereq, "Samsung Capture",
                device.smartCaptureVer == null ? "Not installed" : "v" + device.smartCaptureVer,
                capOk ? "OK (6.3.50+)" : "Needs 6.3.50+", capOk);
        prereq.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(prereq, "Bixby",
                device.bixbyVer == null ? "Not installed" : "v" + device.bixbyVer,
                bixOk ? "OK (5.0.10.86+)" : "Needs 5.0.10.86+", bixOk);
        prereq.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(prereq, "My Collections (Samsung Memory)",
                device.memoryVer == null ? "Not installed (Android 17 only)" : "v" + device.memoryVer,
                device.memoryVer != null ? "Installed" : "One UI 9.5 only", device.memoryVer != null);
        prereq.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        FloatingFeaturePatchHelper.PatchStatus ffStatus = FloatingFeaturePatchHelper.probeReadOnly();
        boolean ffReady = ffStatus.aiPatched || ffStatus.bindMounted;
        addPrereqRow(prereq, "Live Galaxy AI XML Patcher",
                ffStatus.shortLabel(),
                ffReady ? "Active" : "Apply live", ffReady);
        prereq.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        String bixTier = "Not installed";
        boolean bixSystem = false;
        try {
            android.content.pm.ApplicationInfo bixAi = getPackageManager()
                    .getApplicationInfo("com.samsung.android.bixby.agent", 0);
            if (bixAi != null) {
                bixTier = BugReportCollector.classifyInstallTier(bixAi.flags, bixAi.sourceDir);
                bixSystem = bixTier.startsWith("system/");
            }
        } catch (Throwable ignored) {}
        addPrereqRow(prereq, "Bixby install tier",
                bixTier,
                bixSystem ? "Privileged" : "User app", bixSystem);
        content.addView(prereq);

        addNoteCard(content, "Setup notes",
                "Ask Bixby needs all three checks to pass:\n"
                        + "1. AI version 20271: tick Samsung Capture in Vector or LSPosed, and apply Live Galaxy AI XML Patcher (turn on sep_basic boost on Galaxy A-series sep_lite phones).\n"
                        + "2. Bixby 5.0.10.86+ answering LaunchBixbyProvider (A-series phones without stock Bixby need Bixby mounted in /system/priv-app).\n"
                        + "3. Open Bixby once and finish onboarding so bixby_provision_completed is true.\n\n"
                        + "Note: on One UI 9.0 or earlier, S26 Ultra Samsung Capture 6.3.50 can close Screen Recorder due to Android 17 framework differences. Uninstall updates to Samsung Capture in Android Settings if you need stock Screen Recorder back.");

        addTechnicalFlagsSection(content, "ai_select",
                "View target package and floating-feature flags",
                "Package: com.samsung.android.app.smartcapture\n"
                        + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.FF_COMMON_SUPPORT_BIXBY + " = TRUE\n"
                        + Config.FF_DISABLE_NATIVE_AI + " = FALSE");
    }

    // ==================== DETAIL: WRITING, TRANSCRIPT & BIXBY AI ====================
    private void renderWritingTranscriptDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Writing, Transcript & Bixby AI", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_WRITING_TRANSCRIPT);

        boolean mainChecked = prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE);
        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Writing, Transcript & Bixby AI",
                "Unlocks Keyboard Writing Assist, Voice Recorder summaries, and Bixby AI in AI-safe mode (keeps One UI version untouched so older ROMs stay stable)",
                mainChecked, unlocked,
                (btn, checked) -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_AI_ASSIST_SUITE, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", false);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "bixby", false);
                    }
                    ed.commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Writing Assist apps",
                "Samsung Keyboard, IntelliVoice, and Samsung Core Services",
                isPresetOn("writing_assist"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("writing_assist", checked); onAutoSaved(); renderPage(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Transcript Assist app",
                "Samsung Voice Recorder summaries and transcripts",
                isPresetOn("transcript_assist"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("transcript_assist", checked); onAutoSaved(); renderPage(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Bixby AI & Voice Wakeup",
                "Bixby Agent and Bixby Voice Wakeup (helpful on A-series and One UI 9)",
                isPresetOn("bixby"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("bixby", checked); onAutoSaved(); renderPage(); });
        content.addView(block);

        String shortcutLabel = safeLaunchIntent("com.sec.android.app.voicenote") != null ? "Voice Recorder" : "Bixby";
        String shortcutPkg = safeLaunchIntent("com.sec.android.app.voicenote") != null
                ? "com.sec.android.app.voicenote" : "com.samsung.android.bixby.agent";
        addAiQuickActionsCard(content, shortcutLabel, shortcutPkg,
                Arrays.asList("com.samsung.android.honeyboard",
                        "com.sec.android.app.voicenote",
                        "com.samsung.android.intellivoiceservice",
                        "com.samsung.android.scs",
                        "com.samsung.android.bixby.agent",
                        "com.samsung.android.bixby.wakeup"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected AI Assist apps"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(det, "Samsung Keyboard",
                device.honeyboardVer == null ? "Not installed" : "v" + device.honeyboardVer,
                device.honeyboardVer != null ? "Installed" : "Missing", device.honeyboardVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Samsung Voice Recorder",
                device.voiceNoteVer == null ? "Not installed" : "v" + device.voiceNoteVer,
                device.voiceNoteVer != null ? "Installed" : "Missing", device.voiceNoteVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Samsung Core Services (SCS)",
                device.scsVer == null ? "Not installed" : "v" + device.scsVer,
                device.scsVer != null ? "Installed" : "Missing", device.scsVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "IntelliVoice Service",
                device.intelliVoiceVer == null ? "Not installed" : "v" + device.intelliVoiceVer,
                device.intelliVoiceVer != null ? "Installed" : "Missing", device.intelliVoiceVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Bixby Agent",
                device.bixbyVer == null ? "Not installed" : "v" + device.bixbyVer,
                device.bixbyVer != null ? "Installed" : "Missing", device.bixbyVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Bixby Voice Wakeup",
                device.bixbyWakeupVer == null ? "Not installed" : "v" + device.bixbyWakeupVer,
                device.bixbyWakeupVer != null ? "Installed" : "Missing", device.bixbyWakeupVer != null);
        content.addView(det);

        addNoteCard(content, "Setup notes",
                "1. Tick Samsung Keyboard, Voice Recorder, Core Services, IntelliVoice (and Bixby if used) in Vector or LSPosed, then tap Apply & restart.\n\n"
                        + "2. AI-safe mode automatically avoids changing One UI version numbers inside these apps so earlier One UI builds stay reliable.\n\n"
                        + "3. Offline language packs still download from Samsung servers. On budget A-series phones without preinstalled Bixby, mounting Bixby as a privileged app via KernelSU or Magisk may still be required.");

        addTechnicalFlagsSection(content, "writing_transcript",
                "View exact packages and floating-feature flags",
                "Packages: honeyboard, voicenote, intellivoiceservice, scs, bixby.agent, bixby.wakeup\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81\n"
                        + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B\n"
                        + Config.FF_GENAI_OFFLINE_LLM + " = TRUE\n"
                        + Config.FF_COMMON_AI_AGENT + " = TRUE\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)\n"
                        + "Bixby extras: " + Config.FF_COMMON_SUPPORT_BIXBY + "=TRUE, "
                        + Config.FF_COMMON_SEP_CATEGORY + "=sep_basic, "
                        + Config.FF_BIXBY_LONG_KEY + "=TRUE, "
                        + Config.FF_BIXBY_BARGEIN_FUNC + "=2, "
                        + Config.FF_FRAMEWORK_PDC + "=TRUE");
    }

    // ==================== DETAIL: PHOTO ASSIST, CREATIVE STUDIO & OBJECT ERASER ====================
    private void renderObjectEraserDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Photo Assist, Studio & Eraser", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_OBJECT_ERASER);

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Photo Assist, Creative Studio & Eraser",
                "Unlocks Generative Edit, Object/Shadow/Reflection Eraser, Best Face, and Creative Studio tools in AI-safe mode",
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER), unlocked,
                (btn, checked) -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_OBJECT_ERASER, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "samsungapps", true);
                    } else {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", false);
                    }
                    ed.commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Photo Editor & Creative Studio apps",
                "Photo Editor, Photo Remaster, Creative Studio, Visual Cloud Core, and AI Core",
                isPresetOn("photoeditor"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("photoeditor", checked); onAutoSaved(); renderPage(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Samsung Gallery app",
                "Included in Gallery, Notes, Tips & SoundAlive preset",
                isPresetOn("samsungapps"), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "samsungapps", checked).commit(); onAutoSaved(); });
        content.addView(block);

        addAiQuickActionsCard(content, "Samsung Gallery", "com.sec.android.gallery3d",
                Arrays.asList("com.sec.android.gallery3d",
                        "com.sec.android.mimage.photoretouching",
                        "com.samsung.android.photoremasterservice",
                        "com.samsung.android.app.sketchbook",
                        "com.samsung.android.visual.cloudcore",
                        "com.samsung.android.aicore"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected Photo Assist components"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        String remasterVer = pkgVersion("com.samsung.android.photoremasterservice");
        addPrereqRow(det, "Samsung Photo Editor",
                device.photoEditorVer == null ? "Not installed" : "v" + device.photoEditorVer,
                device.photoEditorVer != null ? "Installed" : "Missing", device.photoEditorVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Creative Studio (Sketchbook)",
                device.sketchbookVer == null ? "Not installed" : "v" + device.sketchbookVer,
                device.sketchbookVer != null ? "Installed" : "Missing", device.sketchbookVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Photo Remaster Service",
                remasterVer == null ? "Not installed" : "v" + remasterVer,
                remasterVer != null ? "Installed" : "Missing", remasterVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Visual Cloud Core",
                device.visualCloudCoreVer == null ? "Not installed" : "v" + device.visualCloudCoreVer,
                device.visualCloudCoreVer != null ? "Installed" : "Missing", device.visualCloudCoreVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Samsung AI Core",
                device.aiCoreVer == null ? "Not installed" : "v" + device.aiCoreVer,
                device.aiCoreVer != null ? "Installed" : "Missing", device.aiCoreVer != null);
        content.addView(det);

        addNoteCard(content, "How it works",
                "Tick Gallery, Photo Editor, Creative Studio, Photo Remaster, Visual Cloud Core, and AI Core in Vector or LSPosed scope, then tap Apply & restart.\n\n"
                        + "Hooking Visual Cloud Core refreshes Photo Assist inside Settings > Galaxy AI without hooking Android Settings. Version spoofing is automatically skipped in these photo apps for stability.");

        addTechnicalFlagsSection(content, "object_eraser",
                "View exact packages and floating-feature flags",
                "Packages: gallery3d, photoretouching, photoremasterservice, sketchbook, visual.cloudcore, aicore\n"
                        + Config.FF_GENAI_OBJECT_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_SHADOW_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_REFLECTION_ERASER + " = TRUE\n"
                        + Config.FF_GENAI_SPOT_FIXER + " = TRUE\n"
                        + Config.FF_GENAI_SMART_LASSO + " = TRUE\n"
                        + Config.FF_GENAI_STYLE_TRANSFER + " = TRUE\n"
                        + Config.FF_GENAI_C2PA + " = TRUE\n"
                        + Config.FF_GENAI_MIDAS_PRO + " = TRUE\n"
                        + Config.FF_GALLERY_PBE + " = TRUE\n"
                        + Config.FF_GALLERY_BEST_FACE + " = GENIMAGE\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81, " + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B");
    }

    private void addAiXmlPrereqBannerIfNeeded(LinearLayout content) {
        if (device == null || device.floatingXmlPatched) return;
        LinearLayout card = OneUiStyle.bannerCard(this, tokens, tokens.orangeSoft, tokens.orange,
                "Required on ROMs without built-in AI tags",
                "Settings > Galaxy AI reads /system/etc/floating_feature.xml directly, and upgrading does not auto-tick new apps in Vector or LSPosed. Apply Live AI XML Patcher (no reboot) and tick these apps in Scope Checklist.");
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(12);

        TextView xmlBtn = OneUiStyle.stadiumButton(this, tokens, "Live XML Patcher", true,
                v -> openPage(Page.AI_XML_PATCH));
        xmlBtn.setMaxLines(1);
        xmlBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        xmlBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lLp.setMarginEnd(dp(6));
        btnRow.addView(xmlBtn, lLp);

        TextView scopeBtn = OneUiStyle.stadiumButton(this, tokens, "Scope Checklist", false,
                v -> openPage(Page.SCOPE_CHECKLIST));
        scopeBtn.setMaxLines(1);
        scopeBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        scopeBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rLp.setMarginStart(dp(6));
        btnRow.addView(scopeBtn, rLp);

        card.addView(btnRow, brLp);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = dp(12);
        content.addView(card, clp);
    }

    // ==================== DETAIL: HEALTH ASSIST ====================
    private void renderHealthAssistDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Health Assist", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_HEALTH_ASSIST);
        addAiXmlPrereqBannerIfNeeded(content);

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Health Assist AI",
                "Unlocks Galaxy AI wellness insights and Energy Score summaries inside Samsung Health (AI-safe mode)",
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST), unlocked,
                (btn, checked) -> {
                    prefs.edit()
                            .putBoolean(Config.K_HEALTH_ASSIST, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "health_assist", checked)
                            .commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Samsung Health app preset",
                "Allows Features Unlocker to apply Health Assist flags inside Samsung Health",
                isPresetOn("health_assist"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("health_assist", checked); onAutoSaved(); renderPage(); });
        content.addView(block);

        addAiQuickActionsCard(content, "Samsung Health", "com.sec.android.app.shealth",
                Arrays.asList("com.sec.android.app.shealth"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected app"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(det, "Samsung Health",
                device.shealthVer == null ? "Not installed" : "v" + device.shealthVer,
                device.shealthVer != null ? "Installed" : "Missing", device.shealthVer != null);
        content.addView(det);

        addNoteCard(content, "Setup notes",
                "1. Tick Samsung Health in Vector or LSPosed scope.\n"
                        + "2. Turn on Enable Health Assist AI above and tap Apply & restart.\n"
                        + "3. AI-safe mode keeps your real One UI version inside Samsung Health so sync and Galaxy Watch pairing stay unaffected.");

        addTechnicalFlagsSection(content, "health_assist",
                "View exact package and floating-feature flags",
                "Package: com.sec.android.app.shealth\n"
                        + Config.FF_GENAI_LLM_VERSION + " = 0.81\n"
                        + Config.FF_GENAI_FOUNDATION_MODEL + " = 3B\n"
                        + Config.FF_COMMON_SUPPORT_GENAI + " = TRUE\n"
                        + Config.FF_FRAMEWORK_PDC + " = TRUE\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
    }

    // ==================== DETAIL: NOW BRIEF, NOW NUDGE & AMBIENT ====================
    private void renderNowSuiteDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Now Brief, Now Nudge & Ambient", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_NOW_SUITE);
        addAiXmlPrereqBannerIfNeeded(content);

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Now Brief, Now Nudge & Ambient",
                "Unlocks daily Now Brief summaries, contextual Now Nudge cards, and Photo Ambient live weather wallpapers in AI-safe mode",
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE), unlocked,
                (btn, checked) -> {
                    prefs.edit()
                            .putBoolean(Config.K_NOW_SUITE, checked)
                            .putBoolean(Config.K_PRESET_PREFIX + "now_suite", checked)
                            .commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Smart Suggestions & Wallpaper preset",
                "Applies flags to Samsung Smart Suggestions and Wallpaper Dressroom",
                isPresetOn("now_suite"), unlocked,
                (btn, checked) -> { togglePresetWithFeatureSync("now_suite", checked); onAutoSaved(); renderPage(); });
        content.addView(block);

        String nowApp = safeLaunchIntent("com.samsung.android.app.dressroom") != null
                ? "com.samsung.android.app.dressroom" : "com.samsung.android.smartsuggestions";
        String nowLabel = safeLaunchIntent("com.samsung.android.app.dressroom") != null
                ? "Wallpaper & Style" : "Smart Suggestions";
        addAiQuickActionsCard(content, nowLabel, nowApp,
                Arrays.asList("com.samsung.android.smartsuggestions",
                        "com.samsung.android.app.dressroom",
                        "com.samsung.android.rubin.app"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected companion apps"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(det, "Samsung Smart Suggestions",
                device.smartSuggestionsVer == null ? "Not installed" : "v" + device.smartSuggestionsVer,
                device.smartSuggestionsVer != null ? "Installed" : "Missing", device.smartSuggestionsVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Wallpaper & Style (Dressroom)",
                device.dressroomVer == null ? "Not installed" : "v" + device.dressroomVer,
                device.dressroomVer != null ? "Installed" : "Missing", device.dressroomVer != null);
        content.addView(det);

        addNoteCard(content, "Setup notes",
                "1. Tick Samsung Smart Suggestions and Wallpaper Dressroom in Vector or LSPosed scope.\n"
                        + "2. Turn on Enable Now Brief, Now Nudge & Ambient above and tap Apply & restart.\n"
                        + "3. For Now Brief notifications in System UI, you can also tick System UI in scope. One UI version spoofing is always skipped inside these apps.");

        addTechnicalFlagsSection(content, "now_suite",
                "View exact packages and floating-feature flags",
                "Packages: com.samsung.android.smartsuggestions, com.samsung.android.app.dressroom\n"
                        + Config.FF_FRAMEWORK_NOW_NUDGE + " = 2\n"
                        + Config.FF_FRAMEWORK_PDC + " = TRUE\n"
                        + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE\n"
                        + Config.FF_GENAI_TIME_WEATHER_WALLPAPER + " = V7\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
    }

    // ==================== DETAIL: CALL, BROWSING, INTERPRETER & VIDEO AI ====================
    private void renderMoreAiDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Call, Browsing & Video AI", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_MORE_AI);
        addAiXmlPrereqBannerIfNeeded(content);

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Call, Browsing, Interpreter & Video AI",
                "Unlocks summarize & translate in Samsung Internet, live call & interpreter tools, Audio Eraser, and Video AI in AI-safe mode",
                isPresetOn("galaxy_ai_more"), unlocked,
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "galaxy_ai_more", checked).commit();
                    onAutoSaved();
                });
        content.addView(block);

        String moreApp = safeLaunchIntent("com.sec.android.app.sbrowser") != null
                ? "com.sec.android.app.sbrowser" : "com.samsung.android.app.interpreter";
        String moreLabel = safeLaunchIntent("com.sec.android.app.sbrowser") != null
                ? "Samsung Internet" : "Samsung Interpreter";
        addAiQuickActionsCard(content, moreLabel, moreApp,
                Arrays.asList("com.sec.android.app.sbrowser",
                        "com.samsung.android.app.telephonyui",
                        "com.samsung.android.callassistant",
                        "com.samsung.android.incallui",
                        "com.samsung.android.app.interpreter",
                        "com.sec.android.app.vepreload",
                        "com.samsung.android.video",
                        "com.samsung.android.audioaiservice"), false);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected Samsung AI apps"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        String[][] apps = {
                {"Samsung Internet", "com.sec.android.app.sbrowser"},
                {"Samsung Phone (Call settings)", "com.samsung.android.app.telephonyui"},
                {"Samsung Call Assist", "com.samsung.android.callassistant"},
                {"Samsung In-Call UI (Live Translate)", "com.samsung.android.incallui"},
                {"Samsung Interpreter", "com.samsung.android.app.interpreter"},
                {"Samsung Studio (Video Editor)", "com.sec.android.app.vepreload"},
                {"Samsung Video Player", "com.samsung.android.video"},
                {"Audio Eraser / AI Service", "com.samsung.android.audioaiservice"}
        };
        for (int i = 0; i < apps.length; i++) {
            String ver = pkgVersion(apps[i][1]);
            addPrereqRow(det, apps[i][0],
                    ver == null ? "Not installed" : "v" + ver,
                    ver != null ? "Installed" : "Missing", ver != null);
            if (i < apps.length - 1) {
                det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            }
        }
        content.addView(det);

        addNoteCard(content, "Setup notes",
                "Tick whichever of the apps above you use in Vector or LSPosed scope, turn on the switch, and tap Apply & restart. AI-safe mode skips One UI version spoofing inside all 6 packages so they stay stable across One UI 3.1 to 9.5.");

        addTechnicalFlagsSection(content, "more_ai",
                "View exact packages and floating-feature flags",
                "Packages: sbrowser, telephonyui, callassistant, incallui, interpreter, vepreload, video, audioaiservice\n"
                        + Config.FF_AI_VERSION + " = " + prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION) + "\n"
                        + Config.FF_DISABLE_NATIVE_AI + " = FALSE\n"
                        + Config.FF_COMMON_SUPPORT_GENAI + " = TRUE\n"
                        + Config.FF_AUDIO_INTERPRETER + " = 1\n"
                        + Config.FF_COMMON_AWESOME_INTEL + " = (empty)");
    }

    // ==================== DETAIL: CAMERA ASSISTANT TORCH FIX ====================
    private void renderTorchFixDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Camera Assistant Torch Fix", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_TORCH_FIX);

        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        LinearLayout statusCard = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(statusCard, "Flashlight toggle status",
                ts.shortLabel(),
                ts.bindMounted ? "Bind-mounted" : (ts.flagPresent ? "Active" : "Not patched"),
                ts.flagPresent || ts.bindMounted);
        statusCard.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusCard, "camera-feature.xml",
                TorchFixHelper.CAMERA_FEATURE_PATH,
                ts.xmlExists ? "Present" : "Missing", ts.xmlExists);
        content.addView(statusCard);

        LinearLayout actCard = OneUiStyle.focusBlock(this, tokens);
        actCard.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView liveBtn = OneUiStyle.stadiumButton(this, tokens,
                "Apply Torch Fix live (no reboot)", true, v -> { if (unlocked) runTorchLive(); });
        applyEnabledState(liveBtn, unlocked);
        actCard.addView(liveBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView installBtn = OneUiStyle.stadiumButton(this, tokens,
                "Install persistent boot module (permanent root)", false, v -> { if (unlocked) runTorchInstall(); });
        applyEnabledState(installBtn, unlocked);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        actCard.addView(installBtn, ilp);

        TextView removeBtn = OneUiStyle.stadiumButton(this, tokens,
                "Remove Torch Fix live (no reboot)", false, v -> { if (unlocked) runTorchRemove(); });
        applyEnabledState(removeBtn, unlocked);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        actCard.addView(removeBtn, rlp);

        TextView saveZipBtn = OneUiStyle.stadiumButton(this, tokens,
                "Save zip to phone for manual flash", false, v -> { if (unlocked) startTorchZipExport(); });
        applyEnabledState(saveZipBtn, unlocked);
        LinearLayout.LayoutParams zlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        zlp.topMargin = dp(10);
        actCard.addView(saveZipBtn, zlp);
        content.addView(actCard);

        addNoteCard(content, "Safe for DirtyFrag & temporary root",
                "Apply Torch Fix live patches a copy of your phone's own camera-feature.xml and bind-mounts it in the global mount namespace immediately with ZERO reboot, keeping DirtyFrag and temporary root intact.\n\n"
                        + "Do not do a full system restart or KernelSU soft reboot if your root is temporary.");
    }

    private void runTorchLive() {
        if (!runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.applyLiveWithRoot();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                new AlertDialog.Builder(this)
                        .setTitle(r.ok ? "Torch Fix active" : "Torch Fix")
                        .setMessage(r.message)
                        .setPositiveButton("OK", (d, w) -> {
                            device = CompatChecker.probe(this, worldReadable, isModuleActive());
                            compat = CompatChecker.evaluate(device);
                            renderPage();
                        })
                        .show();
            });
        })) return;
        toast("Applying Torch Fix live (no reboot)...");
    }

    private void runTorchInstall() {
        if (!runExclusiveAsync(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.installWithRoot(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                new AlertDialog.Builder(this)
                        .setTitle(r.ok ? "Torch Fix installed" : "Torch Fix install")
                        .setMessage(r.message)
                        .setPositiveButton("OK", (d, w) -> {
                            device = CompatChecker.probe(this, worldReadable, isModuleActive());
                            compat = CompatChecker.evaluate(device);
                            renderPage();
                        })
                        .show();
            });
        })) return;
        toast("Installing Torch Fix v2.1...");
    }

    private void runTorchRemove() {
        new AlertDialog.Builder(this)
                .setTitle("Remove Torch Fix live?")
                .setMessage("This restores your stock camera-feature.xml right away with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    if (!runExclusiveAsync(() -> {
                        final TorchFixHelper.ActionResult r = TorchFixHelper.removeWithRoot();
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (r.ok) pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                            else OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                            new AlertDialog.Builder(this)
                                    .setTitle(r.ok ? "Torch Fix removed" : "Remove Torch Fix")
                                    .setMessage(r.message)
                                    .setPositiveButton("OK", (d2, w2) -> {
                                        device = CompatChecker.probe(this, worldReadable, isModuleActive());
                                        compat = CompatChecker.evaluate(device);
                                        renderPage();
                                    })
                                    .show();
                        });
                    })) return;
                    toast("Removing Torch Fix live...");
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startTorchZipExport() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, TorchFixHelper.ZIP_FILENAME);
        try {
            startActivityForResult(i, REQ_EXPORT_TORCH_ZIP);
        } catch (Throwable t) {
            toast("Could not open file saver.");
        }
    }

    // ==================== DETAIL: SAMSUNG HEADLINE ====================
    private void renderHeadlineDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Samsung Headline", this::goBack));

        boolean unlocked = renderAvailabilityGate(content, CompatChecker.CAT_HEADLINE);

        if (SysUiCrashGuard.isPaused(this)) {
            LinearLayout guard = OneUiStyle.focusBlock(this, tokens);
            guard.setBackground(OneUiStyle.roundedBg(this, tokens.redSoft, 24));
            guard.setPadding(dp(18), dp(14), dp(18), dp(16));
            TextView gt = new TextView(this);
            gt.setText("Crash-loop protection paused Headline");
            gt.setTextSize(14.5f);
            gt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            gt.setTextColor(tokens.red);
            guard.addView(gt);
            TextView gb = new TextView(this);
            gb.setText("System UI restarted several times in a row, so Headline paused itself automatically to keep your phone safe.");
            gb.setTextSize(12.5f);
            gb.setTextColor(tokens.textBody);
            gb.setPadding(0, dp(4), 0, 0);
            guard.addView(gb);
            TextView clr = OneUiStyle.stadiumButton(this, tokens, "Clear pause & retry", true, v -> {
                if (!runExclusiveAsync(() -> {
                    SysUiCrashGuard.clearPause(getApplicationContext());
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                        toast("Safe-mode pause cleared. Restart System UI when ready.");
                        renderPage();
                    });
                })) return;
                toast("Clearing safe-mode pause...");
            });
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = dp(10);
            guard.addView(clr, clp);
            content.addView(guard);
        }

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Samsung Headline in System UI",
                "Shows the live One UI 9.5 Headline pill in the status bar without changing your One UI version",
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE), unlocked,
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit(); onAutoSaved(); });
        content.addView(block);

        CompatChecker.FeatureStatus st = compat.get(CompatChecker.CAT_HEADLINE);
        addNoteCard(content, "Requirements",
                (st != null ? st.detail + "\n\n" : "")
                        + "1. Tick System UI in Vector or LSPosed scope.\n"
                        + "2. Tap Apply & restart to reload System UI once.\n"
                        + "3. Check Good Lock > QuickStar so ongoing status chips are not hidden.");

        addTechnicalFlagsSection(content, "headline",
                "View exact System UI properties and floating-feature flags",
                "Package: com.android.systemui\n"
                        + Config.PROP_SYSUI_HEADLINE + " = true\n"
                        + Config.PROP_BLOCK_BIXBY_EFFECT + " = false\n"
                        + Config.FF_AI_VERSION + " = 20271\n"
                        + Config.FF_SYSUI_BRIEF_NOTIF + " = TRUE");
    }

    // ==================== DETAIL: DEVICE IDENTITY ====================
    private void renderIdentityDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Device Identity & Version", this::goBack));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Spoof model as Galaxy S27 Ultra",
                "Off by default. Automatically skipped inside Samsung Camera.",
                prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_MODEL_ON, checked).commit(); onAutoSaved(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(18));

        addFieldLabel(form, "Model number (SM-S958B = Galaxy S27 Ultra)");
        EditText etModel = OneUiStyle.styledEditText(this, tokens,
                prefs.getString(Config.K_MODEL, Config.D_MODEL), "SM-S958B",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        form.addView(etModel);

        addFieldLabel(form, "Marketing name (leave blank to keep real)");
        EditText etMarket = OneUiStyle.styledEditText(this, tokens,
                prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME), "Galaxy S27 Ultra",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        form.addView(etMarket);

        addFieldLabel(form, "Device codename (lowercase, e.g. m3q; blank = real)");
        EditText etDev = OneUiStyle.styledEditText(this, tokens,
                prefs.getString(Config.K_DEVICE, Config.D_DEVICE), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        form.addView(etDev);

        addFieldLabel(form, "Product name (lowercase, e.g. s3qxxx; blank = real)");
        EditText etProd = OneUiStyle.styledEditText(this, tokens,
                prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT), "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        form.addView(etProd);

        TextView saveBtn = OneUiStyle.stadiumButton(this, tokens, "Save identity values", true, v -> {
            String dev = etDev.getText().toString().trim();
            if (!dev.isEmpty() && !Config.validDevice(dev)) {
                toast("Device codename must use lowercase letters, numbers, and _ only.");
                return;
            }
            String prod = etProd.getText().toString().trim();
            if (!prod.isEmpty() && !Config.validDevice(prod)) {
                toast("Product name must use lowercase letters, numbers, and _ only.");
                return;
            }
            prefs.edit()
                    .putString(Config.K_MODEL, etModel.getText().toString().trim())
                    .putString(Config.K_MARKETNAME, etMarket.getText().toString().trim())
                    .putString(Config.K_DEVICE, dev)
                    .putString(Config.K_PRODUCT, prod)
                    .commit();
            toast("Identity saved.");
            onAutoSaved();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = dp(14);
        form.addView(saveBtn, slp);
        block.addView(form);
        content.addView(block);

        addNoteCard(content, "Warning",
                "Model spoofing can cause Samsung Account, Galaxy Store, Wearable, Pay, or warranty checks to misbehave. Keep it off unless you need it for a specific app.");
    }

    // ==================== ONE-STOP SETUP & DOWNLOADS ====================
    private void renderSetupDownloadsPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Setup & Downloads", this::goBack));

        addNoteCard(content, "Official downloads in one place",
                "Features Unlocker never downloads files in the background. Tapping Download opens the official GitHub or Hugging Face releases page in your browser.");

        // Root & Xposed Managers
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Root & Xposed managers"));
        LinearLayout mgrBlock = OneUiStyle.focusBlock(this, tokens);

        String ksuVer = firstInstalledVer("me.weishu.kernelsu", "com.rifsxd.ksunext");
        String magiskVer = pkgVersion("com.topjohnwu.magisk");
        String vectorVer = pkgVersion("org.lsposed.vector");
        String lspVer = firstInstalledVer("org.lsposed.manager", "io.github.jingmatrix.lsposed");

        addDownloadRow(mgrBlock, "KernelSU",
                "Root manager (recommended with temp root / DirtyFrag)",
                ksuVer, Config.URL_KERNELSU);
        mgrBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        addDownloadRow(mgrBlock, "Magisk",
                "Alternative permanent root manager",
                magiskVer, Config.URL_MAGISK);
        mgrBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        addDownloadRow(mgrBlock, "ZygiskNext",
                "Required Zygisk module for KernelSU or Magisk",
                null, Config.URL_ZYGISKNEXT);
        mgrBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        addDownloadRow(mgrBlock, "Vector",
                "Recommended Xposed engine for Android 11 to 17",
                vectorVer, Config.URL_VECTOR);
        mgrBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        addDownloadRow(mgrBlock, "LSPosed (JingMatrix)",
                "Maintained LSPosed alternative",
                lspVer, Config.URL_LSPOSED);
        content.addView(mgrBlock);

        // Built-in Live Modules
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Built-in Live Modules (Already Bundled!)"));
        LinearLayout builtIn = OneUiStyle.focusBlock(this, tokens);
        builtIn.addView(OneUiStyle.actionRow(this, tokens,
                "Live Galaxy AI XML Patcher",
                "Zero reboot needed \u00b7 Keeps temporary root and DirtyFrag intact",
                device.floatingXmlMounted ? "Active" : "Open",
                device.floatingXmlMounted ? tokens.green : tokens.accentText,
                device.floatingXmlMounted ? tokens.greenSoft : tokens.pillActive,
                v -> openPage(Page.AI_XML_PATCH)));
        builtIn.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        builtIn.addView(OneUiStyle.actionRow(this, tokens,
                "Live Camera Assistant Torch Fix v2.1",
                "Zero reboot needed \u00b7 Keeps temporary root and DirtyFrag intact",
                (device.torchBindMounted || device.torchFlagPresent) ? "Active" : "Open",
                (device.torchBindMounted || device.torchFlagPresent) ? tokens.green : tokens.accentText,
                (device.torchBindMounted || device.torchFlagPresent) ? tokens.greenSoft : tokens.pillActive,
                v -> openPage(Page.TORCH_FIX)));
        content.addView(builtIn);

        // Companion APKs Matrix link
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Samsung Companion APKs"));
        LinearLayout compBlock = OneUiStyle.focusBlock(this, tokens);
        compBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Companion APK Compatibility Matrix",
                "See which Samsung app versions work cleanly on your Android SDK (" + device.sdkInt + ")",
                "Inspect", tokens.accentText, tokens.pillActive,
                v -> openPage(Page.COMPANION_APKS)));
        content.addView(compBlock);

        // Optional on-device AI model
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Optional On-Device AI"));
        LinearLayout gemma = OneUiStyle.focusBlock(this, tokens);
        gemma.addView(OneUiStyle.actionRow(this, tokens,
                "Gemma 4 E2B Model",
                "Optional on-device Smart Replies (~2.58 GB, Apache 2.0)",
                "Download", tokens.accentText, tokens.pillActive,
                v -> openUrl(Config.URL_GEMMA_MODEL)));
        gemma.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        gemma.addView(OneUiStyle.actionRow(this, tokens,
                "Configure Proactive Smart Replies",
                "Import your downloaded .litertlm model and choose apps",
                "Open", tokens.textSecondary, tokens.pill,
                v -> startActivity(new Intent(this, SuggestionsSettingsActivity.class))));
        content.addView(gemma);
    }

    private void addDownloadRow(LinearLayout parent, String title, String subtitle, String installedVer, final String url) {
        boolean installed = installedVer != null;
        String sub = installed ? (subtitle + " \u00b7 " + formatVersion(installedVer)) : subtitle;
        String pill = installed ? "Installed" : "Download";
        int fg = installed ? tokens.green : tokens.accentText;
        int bg = installed ? tokens.greenSoft : tokens.pillActive;
        parent.addView(OneUiStyle.actionRow(this, tokens, title, sub, pill, fg, bg, v -> openUrl(url)));
    }

    private String firstInstalledVer(String... pkgs) {
        for (String p : pkgs) {
            String v = pkgVersion(p);
            if (v != null) return v;
        }
        return null;
    }

    // ==================== QUICK WALKTHROUGH (3 STEPS) ====================
    private void renderWalkthroughPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Quick Walkthrough", this::goBack));

        // Hero brand header + Personalized "What works on my phone" summary
        CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);
        LinearLayout heroCard = OneUiStyle.focusBlock(this, tokens);
        heroCard.setBackground(OneUiStyle.roundedBg(this,
                summary.portRom ? tokens.orangeSoft : tokens.pillActive, 26));
        heroCard.setPadding(dp(18), dp(16), dp(18), dp(16));

        LinearLayout heroTop = new LinearLayout(this);
        heroTop.setOrientation(LinearLayout.HORIZONTAL);
        heroTop.setGravity(Gravity.CENTER_VERTICAL);

        ImageView heroIcon = OneUiStyle.heroEmblem(this, R.drawable.hero_emblem_v3, 60, 18,
                "Features Unlocker v3.0 emblem");
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(60), dp(60));
        hlp.setMarginEnd(dp(14));
        heroTop.addView(heroIcon, hlp);

        LinearLayout heroText = new LinearLayout(this);
        heroText.setOrientation(LinearLayout.VERTICAL);
        TextView hTitle = new TextView(this);
        hTitle.setText("What works on your " + Build.MODEL);
        hTitle.setTextSize(16f);
        hTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        hTitle.setTextColor(summary.portRom ? tokens.orange : tokens.accentText);
        heroText.addView(hTitle);

        TextView hSub = new TextView(this);
        hSub.setText(summary.androidLabel + " \u00b7 " + summary.headline);
        hSub.setTextSize(13f);
        hSub.setTextColor(tokens.textPrimary);
        hSub.setPadding(0, dp(3), 0, 0);
        heroText.addView(hSub);
        heroTop.addView(heroText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        heroCard.addView(heroTop);

        TextView hBody = new TextView(this);
        hBody.setText(summary.detail);
        hBody.setTextSize(12.5f);
        hBody.setTextColor(tokens.textBody);
        hBody.setPadding(0, dp(10), 0, 0);
        heroCard.addView(hBody);
        content.addView(heroCard);

        addWalkthroughStepCard(content, "Step 1 of 3", "Install root & Xposed manager",
                "Install KernelSU (or Magisk), ZygiskNext, and Vector (or LSPosed). Everything you need is linked in Setup & Downloads.",
                "Open Setup & Downloads", false, () -> openPage(Page.SETUP_DOWNLOADS),
                null, null);

        addWalkthroughStepCard(content, "Step 2 of 3", "Enable module & pick apps",
                "Turn on Features Unlocker in Vector or LSPosed, tick only the installed Samsung apps in your Scope Checklist, and tap Auto-set up to enable safe features.",
                "Auto-set up for my phone", true, () -> {
                    runOneTapAutoSetup();
                    openPage(Page.HOME);
                },
                "Open Scope Checklist", () -> openPage(Page.SCOPE_CHECKLIST));

        addWalkthroughStepCard(content, "Step 3 of 3", "Apply & verify",
                "Tap Apply & restart on the bottom bar so updated apps reload cleanly. Then run Built-in Spoof Check to confirm everything is active.",
                "Open Built-in Spoof Check", false,
                () -> startActivity(new Intent(this, SpoofTestActivity.class)),
                null, null);

        TextView doneBtn = OneUiStyle.stadiumButton(this, tokens, "Back to Features", false, v -> openPage(Page.HOME));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(4);
        content.addView(doneBtn, dlp);
    }

    private void addWalkthroughStepCard(LinearLayout parent, String stepBadge, String heading, String body,
                                        String btnLabel, boolean primaryBtn, Runnable onAction,
                                        String secondLabel, Runnable onSecond) {
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        card.setPadding(dp(20), dp(16), dp(20), dp(18));

        LinearLayout pillWrap = new LinearLayout(this);
        pillWrap.setOrientation(LinearLayout.HORIZONTAL);
        pillWrap.addView(OneUiStyle.statusPill(this, stepBadge, tokens.accentText, tokens.pillActive));
        card.addView(pillWrap);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextSize(16.5f);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setTextColor(tokens.textPrimary);
        h.setPadding(0, dp(10), 0, 0);
        card.addView(h);

        TextView b = new TextView(this);
        b.setText(body);
        b.setTextSize(13.5f);
        b.setTextColor(tokens.textSecondary);
        b.setPadding(0, dp(4), 0, dp(12));
        card.addView(b);

        TextView btn = OneUiStyle.stadiumButton(this, tokens, btnLabel, primaryBtn, v -> onAction.run());
        card.addView(btn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (secondLabel != null && onSecond != null) {
            TextView btn2 = OneUiStyle.stadiumButton(this, tokens, secondLabel, false, v -> onSecond.run());
            LinearLayout.LayoutParams s2 = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            s2.topMargin = dp(8);
            card.addView(btn2, s2);
        }
        parent.addView(card);
    }

    // ==================== INSTALLED-ONLY SCOPE CHECKLIST ====================
    private void renderScopeChecklistPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Scope Checklist", this::goBack));

        final List<CompatChecker.ScopeEntry> entries = CompatChecker.buildScopeChecklist(this, prefs);
        List<CompatChecker.ScopeEntry> installedEntries = new ArrayList<>();
        List<CompatChecker.ScopeEntry> missingEntries = new ArrayList<>();
        for (CompatChecker.ScopeEntry e : entries) {
            if (e.installed) installedEntries.add(e);
            else missingEntries.add(e);
        }

        LinearLayout headerCard = OneUiStyle.focusBlock(this, tokens);
        headerCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        TextView ht = new TextView(this);
        ht.setText("Tick these apps in Vector or LSPosed");
        ht.setTextSize(16f);
        ht.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        ht.setTextColor(tokens.textPrimary);
        headerCard.addView(ht);

        TextView hs = new TextView(this);
        hs.setText(installedEntries.size() + " installed apps match your current switches"
                + (missingEntries.isEmpty() ? "." : (" \u00b7 " + missingEntries.size() + " not installed (skip).")));
        hs.setTextSize(13f);
        hs.setTextColor(tokens.textSecondary);
        hs.setPadding(0, dp(4), 0, dp(12));
        headerCard.addView(hs);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView copyBtn = OneUiStyle.stadiumButton(this, tokens, "Copy checklist", true, v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(
                        "Features Unlocker Scope Checklist",
                        CompatChecker.formatScopeChecklistText(entries)));
                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                toast("Scope checklist copied to clipboard.");
            }
        });
        copyBtn.setMaxLines(1);
        copyBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        copyBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lLp.setMarginEnd(dp(6));
        btnRow.addView(copyBtn, lLp);

        String mgrLabel = safeLaunchIntent("org.lsposed.vector") != null ? "Open Vector"
                : (safeLaunchIntent("org.lsposed.manager") != null
                        || safeLaunchIntent("io.github.jingmatrix.lsposed") != null)
                        ? "Open LSPosed" : "Open manager";
        TextView openMgrBtn = OneUiStyle.stadiumButton(this, tokens, mgrLabel, false,
                v -> openXposedManager());
        openMgrBtn.setMaxLines(1);
        openMgrBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        openMgrBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rLp.setMarginStart(dp(6));
        btnRow.addView(openMgrBtn, rLp);
        headerCard.addView(btnRow, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        content.addView(headerCard);

        content.addView(OneUiStyle.sectionHeader(this, tokens,
                "Installed on your phone (" + installedEntries.size() + ")"));
        LinearLayout instBlock = OneUiStyle.focusBlock(this, tokens);
        if (installedEntries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No matching installed apps found yet. Turn on a feature or run Auto-set up first.");
            empty.setTextSize(13f);
            empty.setTextColor(tokens.textSecondary);
            empty.setPadding(dp(20), dp(16), dp(20), dp(16));
            instBlock.addView(empty);
        } else {
            for (int i = 0; i < installedEntries.size(); i++) {
                CompatChecker.ScopeEntry e = installedEntries.get(i);
                addPrereqRow(instBlock, e.displayName,
                        e.reason + "\n" + e.packageName, "Installed", true);
                if (i < installedEntries.size() - 1) {
                    instBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
                }
            }
        }
        content.addView(instBlock);

        if (!missingEntries.isEmpty()) {
            content.addView(OneUiStyle.sectionHeader(this, tokens,
                    "Not installed on this phone \u2014 skip (" + missingEntries.size() + ")"));
            LinearLayout missBlock = OneUiStyle.focusBlock(this, tokens);
            for (int i = 0; i < missingEntries.size(); i++) {
                CompatChecker.ScopeEntry e = missingEntries.get(i);
                LinearLayout row = buildMutedScopeRow(e);
                missBlock.addView(row);
                if (i < missingEntries.size() - 1) {
                    missBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
                }
            }
            content.addView(missBlock);
        }

        addNoteCard(content, "Quick tip",
                "Never tick Samsung Camera, Android Settings, Galaxy Store, Phone, Knox, or Samsung Pay in your Xposed manager. Use the Live Galaxy AI XML Patcher to unlock Settings > Galaxy AI safely.");
    }

    private LinearLayout buildMutedScopeRow(CompatChecker.ScopeEntry e) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(12), dp(18), dp(12));
        row.setAlpha(0.56f);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText(e.displayName);
        tvT.setTextSize(15f);
        tvT.setTextColor(tokens.textPrimary);
        col.addView(tvT);

        TextView tvS = new TextView(this);
        tvS.setText(e.reason + "\n" + e.packageName);
        tvS.setTextSize(12.5f);
        tvS.setTextColor(tokens.textSecondary);
        tvS.setPadding(0, dp(2), 0, 0);
        col.addView(tvS);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginEnd(dp(10));
        row.addView(col, clp);
        row.addView(OneUiStyle.mutedPill(this, tokens, "Not installed"));
        return row;
    }

    private void openXposedManager() {
        String[] candidates = {
                "org.lsposed.vector",
                "org.lsposed.manager",
                "io.github.jingmatrix.lsposed"
        };
        for (String pkg : candidates) {
            Intent launch = safeLaunchIntent(pkg);
            if (launch != null) {
                try {
                    startActivity(launch);
                    return;
                } catch (Throwable ignored) {}
            }
        }
        toast("Vector or LSPosed manager app was not found. Opening Setup & Downloads.");
        openPage(Page.SETUP_DOWNLOADS);
    }

    // ==================== COMPANION APK COMPATIBILITY MATRIX ====================
    private void renderCompanionApksPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Companion APK Matrix", this::goBack));

        CompatChecker.DeviceSummary summary = CompatChecker.summarizeForDevice(device);
        content.addView(OneUiStyle.bannerCard(
                this, tokens, tokens.pillActive, tokens.accentText,
                "Tailored for " + Build.MODEL + " \u00b7 " + summary.androidLabel,
                "Recommended Samsung companion APK versions for your Android API level (SDK " + device.sdkInt + ")."));

        List<CompatChecker.CompanionRequirement> reqs = CompatChecker.companionRequirements(device);
        List<CompatChecker.CompanionRequirement> compatList = new ArrayList<>();
        List<CompatChecker.CompanionRequirement> incompatList = new ArrayList<>();
        for (CompatChecker.CompanionRequirement r : reqs) {
            if (r.compatibleWithDevice) compatList.add(r);
            else incompatList.add(r);
        }

        content.addView(OneUiStyle.sectionHeader(this, tokens,
                "Compatible with your phone (" + compatList.size() + ")"));
        LinearLayout okBlock = OneUiStyle.focusBlock(this, tokens);
        for (int i = 0; i < compatList.size(); i++) {
            addCompanionRow(okBlock, compatList.get(i), false);
            if (i < compatList.size() - 1) {
                okBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            }
        }
        content.addView(okBlock);

        if (!incompatList.isEmpty()) {
            content.addView(OneUiStyle.sectionHeader(this, tokens,
                    "Needs a newer Android version (" + incompatList.size() + ")"));
            LinearLayout noBlock = OneUiStyle.focusBlock(this, tokens);
            for (int i = 0; i < incompatList.size(); i++) {
                addCompanionRow(noBlock, incompatList.get(i), true);
                if (i < incompatList.size() - 1) {
                    noBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
                }
            }
            content.addView(noBlock);
        }
    }

    private void addCompanionRow(LinearLayout parent, CompatChecker.CompanionRequirement req, boolean dimmed) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(20), dp(14), dp(18), dp(14));
        if (dimmed) row.setAlpha(0.58f);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(req.featureName);
        tvTitle.setTextSize(15f);
        tvTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        tvTitle.setTextColor(tokens.textPrimary);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(8));
        top.addView(tvTitle, tlp);

        String pill;
        int fg;
        int bg;
        if (!req.compatibleWithDevice) {
            int reqAndroid = CompatChecker.expectedAndroidMajorForSdk(req.minSdk);
            pill = "Needs Android " + (reqAndroid > 0 ? reqAndroid : ("SDK " + req.minSdk));
            fg = tokens.textSecondary;
            bg = tokens.pill;
        } else if (req.installed) {
            pill = "Installed";
            fg = tokens.green;
            bg = tokens.greenSoft;
        } else {
            pill = "Missing";
            fg = tokens.orange;
            bg = tokens.orangeSoft;
        }
        top.addView(OneUiStyle.statusPill(this, pill, fg, bg));
        row.addView(top);

        TextView meta = new TextView(this);
        meta.setText("Recommended: " + req.recommendedVersion
                + " \u00b7 Installed: " + (req.installed ? ("v" + req.installedVersion) : "Not installed")
                + "\n" + req.packageName);
        meta.setTextSize(12.5f);
        meta.setTextColor(tokens.textBody);
        meta.setPadding(0, dp(4), 0, 0);
        row.addView(meta);

        if (req.note != null && !req.note.isEmpty()) {
            TextView note = new TextView(this);
            note.setText(req.note);
            note.setTextSize(12f);
            note.setTextColor(tokens.textSecondary);
            note.setPadding(0, dp(4), 0, 0);
            row.addView(note);
        }
        parent.addView(row);
    }

    // ==================== LIVE INTERACTIVE HOOK LOG VIEWER ====================
    private void renderLogViewerPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Live Hook Log Viewer", this::goBack));

        // Filter chips: All | Spoof | Errors
        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crlp.setMargins(dp(4), dp(4), dp(4), dp(12));

        String[][] filters = {{"all", "All"}, {"spoof", "Spoof"}, {"errors", "Errors"}};
        for (int i = 0; i < filters.length; i++) {
            final String mode = filters[i][0];
            String label = filters[i][1];
            TextView chip = OneUiStyle.filterChip(this, tokens, label, mode.equals(logFilter), v -> {
                if (!mode.equals(logFilter)) {
                    logFilter = mode;
                    renderPage();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i < filters.length - 1) lp.setMarginEnd(dp(8));
            chipRow.addView(chip, lp);
        }
        content.addView(chipRow, crlp);

        // Opt-in root switch (default OFF)
        LinearLayout optBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(optBlock, this, tokens,
                "Include root logs (su)",
                "Off by default. Turn on to inspect system-wide Xposed hook and crash logs with root access.",
                logUseRoot,
                (btn, checked) -> {
                    logUseRoot = checked;
                    loadLiveLogs();
                });
        content.addView(optBlock);

        // Refresh + Copy row
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brlp.bottomMargin = dp(12);

        TextView refreshBtn = OneUiStyle.stadiumButton(this, tokens, "Refresh", true, v -> loadLiveLogs());
        refreshBtn.setMaxLines(1);
        refreshBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lLp.setMarginEnd(dp(5));
        btnRow.addView(refreshBtn, lLp);

        TextView copyBtn = OneUiStyle.stadiumButton(this, tokens, "Copy", false, v -> {
            if (logViewerText == null || logViewerText.trim().isEmpty()) {
                OneUiHaptics.play(v, OneUiHaptics.Effect.REJECT);
                toast("No log lines to copy yet.");
                return;
            }
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Logs", logViewerText));
                OneUiHaptics.play(v, OneUiHaptics.Effect.CONFIRM);
                pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                toast("Sanitized logs copied to clipboard.");
            }
        });
        copyBtn.setMaxLines(1);
        copyBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rLp.setMarginStart(dp(5));
        btnRow.addView(copyBtn, rLp);
        content.addView(btnRow, brlp);

        // Monospace output card
        LinearLayout logCard = OneUiStyle.focusBlock(this, tokens);
        logCard.setPadding(dp(16), dp(14), dp(16), dp(16));

        logOutputView = new TextView(this);
        logOutputView.setTextSize(11.5f);
        logOutputView.setTypeface(Typeface.MONOSPACE);
        logOutputView.setTextColor(tokens.textBody);
        logOutputView.setTextIsSelectable(true);
        logOutputView.setText(logLoading ? "Loading sanitized logs..." : (logViewerText.isEmpty() ? "Loading..." : logViewerText));
        logCard.addView(logOutputView);
        content.addView(logCard);

        loadLiveLogs();
    }

    private void loadLiveLogs() {
        final String mode = logFilter;
        final boolean useRoot = logUseRoot;
        final int gen = logLoadGen.incrementAndGet();
        logLoading = true;
        if (logOutputView != null) {
            logOutputView.setText(useRoot ? "Loading root logs (sanitized)..." : "Loading app logs (sanitized)...");
        }
        runBackground(() -> {
            final List<String> lines = BugReportCollector.collectFilteredLogs(mode, useRoot);
            final StringBuilder sb = new StringBuilder();
            if (lines == null || lines.isEmpty()) {
                sb.append("No matching log lines for filter \"")
                        .append(mode).append("\"")
                        .append(useRoot ? " (root logcat)." : " (app buffer).")
                        .append("\n\nTip: Turn on Verbose hook log in Tools & Diagnostics, open a hooked Samsung app, then tap Refresh.");
                if (!useRoot) {
                    sb.append(" For target-app crash traces or LSPosed lines, toggle Include root logs (su) above.");
                }
            } else {
                sb.append("Showing ").append(lines.size())
                        .append(" sanitized line").append(lines.size() == 1 ? "" : "s")
                        .append(" (filter: ").append(mode)
                        .append(useRoot ? ", root" : ", app buffer").append(")\n\n");
                for (String line : lines) {
                    sb.append(line).append("\n");
                }
            }
            final String rendered = sb.toString();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || gen != logLoadGen.get()) return;
                logLoading = false;
                logViewerText = rendered;
                if (currentPage == Page.LOG_VIEWER && logOutputView != null) {
                    logOutputView.setText(rendered);
                }
            });
        });
    }

    // ==================== WRENCH: TOOLS & DIAGNOSTICS ====================
    private void renderToolsPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Tools & Diagnostics", this::goBack));
        final String ver = installedVersionName();

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        block.addView(OneUiStyle.actionRow(this, tokens,
                "Built-in Spoof Check",
                "Verify One UI 10, Galaxy AI 20271, Bixby, and Now Nudge flags live",
                "Verify", tokens.accentText, tokens.pillActive,
                v -> startActivity(new Intent(this, SpoofTestActivity.class))));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Scope Checklist (Installed Apps)",
                "Exact list of installed apps to tick in Vector or LSPosed",
                "Checklist", tokens.accentText, tokens.pillActive,
                v -> openPage(Page.SCOPE_CHECKLIST)));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Live Hook Log Viewer",
                "Inspect filtered All / Spoof / Errors module logs in real time",
                "Logs", tokens.accentText, tokens.pillActive,
                v -> openPage(Page.LOG_VIEWER)));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Companion APK Matrix",
                "Check which Samsung app versions fit your phone's Android version",
                "Matrix", tokens.textSecondary, tokens.pill,
                v -> openPage(Page.COMPANION_APKS)));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "One-Stop Setup & Downloads",
                "KernelSU, Magisk, ZygiskNext, Vector, LSPosed, and bundled live modules",
                "Open", tokens.accentText, tokens.pillActive,
                v -> openPage(Page.SETUP_DOWNLOADS)));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Apply & restart scoped apps now",
                "Force-stops enabled apps and restarts System UI if Headline is on",
                "Root", tokens.green, tokens.greenSoft,
                v -> {
                    RestartHelper.RestartPlan plan = RestartHelper.computePlan(null, readSnapshot());
                    if (!plan.hasActions()) toast("No scoped apps or System UI toggles are enabled.");
                    else promptRestart(plan);
                }));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Collect bug & APK report",
                "Inspect installed Samsung versions and sanitized logs before sharing",
                null, 0, 0,
                v -> runBugReport(ver)));
        content.addView(block);

        // Diagnostic Health Tips
        List<CompatChecker.DiagnosticTip> tips = currentDiagnosticTips();
        if (!tips.isEmpty()) {
            content.addView(OneUiStyle.sectionHeader(this, tokens, "Setup health tips"));
            for (CompatChecker.DiagnosticTip tip : tips) {
                boolean isErr = "error".equals(tip.severity);
                boolean isWarn = "warn".equals(tip.severity);
                int bg = isErr ? tokens.redSoft : (isWarn ? tokens.orangeSoft : tokens.focusBlock);
                int fg = isErr ? tokens.red : (isWarn ? tokens.orange : tokens.textPrimary);
                LinearLayout tipCard = OneUiStyle.bannerCard(this, tokens, bg, fg, tip.title, tip.detail);
                if ("fix_risky".equals(tip.actionId)) {
                    TextView fixBtn = OneUiStyle.stadiumButton(this, tokens, "Switch off risky presets", true,
                            v -> switchOffRiskyPresets());
                    LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    flp.topMargin = dp(10);
                    tipCard.addView(fixBtn, flp);
                }
                content.addView(tipCard);
            }
        }

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Logging"));
        LinearLayout logBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(logBlock, this, tokens,
                "Verbose hook log",
                "Logs concise hook summaries for Live Hook Log Viewer and adb logcat",
                prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE),
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_VERBOSE, checked).commit();
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                });
        content.addView(logBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Phone & One UI Compatibility"));
        renderCompatibilityCard(content);
    }

    // ==================== GEAR: SETTINGS & UPDATES ====================
    private void renderAppSettingsPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Settings & Updates", this::goBack));
        final String ver = installedVersionName();

        // Brand About header card with Nano Banana v3.0 emblem
        LinearLayout brandCard = OneUiStyle.focusBlock(this, tokens);
        brandCard.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView brandEmblem = OneUiStyle.heroEmblem(this, R.drawable.hero_emblem_v3, 52, 16,
                "Features Unlocker v" + ver);
        LinearLayout.LayoutParams belp = new LinearLayout.LayoutParams(dp(52), dp(52));
        belp.setMarginEnd(dp(14));
        brandRow.addView(brandEmblem, belp);
        LinearLayout brandCol = new LinearLayout(this);
        brandCol.setOrientation(LinearLayout.VERTICAL);
        TextView bt = new TextView(this);
        bt.setText("Features Unlocker v" + ver);
        bt.setTextSize(17f);
        bt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        bt.setTextColor(tokens.textPrimary);
        brandCol.addView(bt);
        TextView bs = new TextView(this);
        bs.setText("Samsung One UI & Galaxy AI unlocker \u00b7 Free & open-source");
        bs.setTextSize(12.5f);
        bs.setTextColor(tokens.textSecondary);
        bs.setPadding(0, dp(3), 0, 0);
        brandCol.addView(bs);
        brandRow.addView(brandCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        brandCard.addView(brandRow);
        content.addView(brandCard);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Device & module status"));
        LinearLayout statusBlock = OneUiStyle.focusBlock(this, tokens);
        boolean spoofAiActive = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED)
                && prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int spoofAiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        addPrereqRow(statusBlock, "Phone (real ROM)",
                Build.MODEL + " \u00b7 One UI " + Config.pretty(device.realOneUiInt)
                        + " (SDK " + device.sdkInt + ") \u00b7 Real AI "
                        + (device.realAiInt > 0 ? String.valueOf(device.realAiInt) : "n/a"),
                spoofAiActive ? ("Spoof AI " + spoofAiVal) : "AI spoof off", spoofAiActive);
        statusBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusBlock, "LSPosed / Vector hook",
                isModuleActive() ? "Module active in this process" : "Enable Features Unlocker in Vector or LSPosed",
                isModuleActive() ? "Active" : "Not hooked", isModuleActive());
        statusBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusBlock, "Settings sharing",
                worldReadable ? "Hooked apps can read your saved toggles" : "Blocked until enabled in Vector or LSPosed",
                worldReadable ? "OK" : "Unavailable", worldReadable);
        content.addView(statusBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Appearance & guide"));
        LinearLayout appBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(appBlock, this, tokens,
                "Galaxy AI Edge Glow",
                "Play the subtle screen-edge aurora pulse when opening or saving",
                isEdgeGlowOn(),
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_EDGE_GLOW, checked).commit();
                    if (checked) pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                    else if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, false);
                });
        appBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        appBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Preview Edge Glow",
                "Play the Galaxy AI screen-edge animation once",
                "Preview", tokens.accentText, tokens.pillActive,
                v -> {
                    if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
                    OneUiHaptics.play(v, OneUiHaptics.Effect.AI_PULSE);
                }));
        appBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(appBlock, this, tokens,
                "Haptic feedback",
                "Crisp tactile clicks on taps, switches, and Galaxy AI pulses",
                isHapticsOn(),
                (btn, checked) -> {
                    OneUiHaptics.setEnabledCache(checked);
                    prefs.edit().putBoolean(Config.K_HAPTICS, checked).commit();
                    if (checked) OneUiHaptics.playForce(btn, OneUiHaptics.Effect.TOGGLE_ON);
                });
        appBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        appBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Test haptics",
                "Feel tap, switch, Galaxy AI pulse, and confirm",
                "Test", tokens.accentText, tokens.pillActive,
                v -> OneUiHaptics.playShowcase(v)));
        appBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        appBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Show quick walkthrough",
                "Reopen the 3-step setup guide and show the auto-setup card on Home",
                null, 0, 0,
                v -> {
                    prefs.edit().putBoolean(Config.K_SETUP_GUIDE_DISMISSED, false).commit();
                    openPage(Page.WALKTHROUGH);
                }));
        content.addView(appBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Backup & restore"));
        LinearLayout backupBlock = OneUiStyle.focusBlock(this, tokens);
        backupBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Backup settings (JSON)",
                "Save all your switches and presets to a portable JSON file",
                "Export", tokens.accentText, tokens.pillActive,
                v -> startSettingsBackup()));
        backupBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        backupBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Restore settings (JSON)",
                "Load saved settings from a previously exported JSON backup",
                "Import", tokens.accentText, tokens.pillActive,
                v -> startSettingsRestore()));
        content.addView(backupBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Updates (manual only)"));
        LinearLayout updBlock = OneUiStyle.focusBlock(this, tokens);
        String sub = updateStatusText != null ? updateStatusText
                : "Installed v" + ver + " \u00b7 Zero background network calls or analytics";
        updBlock.addView(OneUiStyle.actionRow(this, tokens,
                updateChecking ? "Checking GitHub Releases..." : "Check for updates",
                sub, "v" + ver, tokens.accentText, tokens.pillActive,
                v -> { if (!updateChecking) runUpdateCheck(ver); }));
        updBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        updBlock.addView(OneUiStyle.actionRow(this, tokens,
                "GitHub Releases", "Download official APKs and setup bundles",
                null, 0, 0, v -> openUrl(Config.URL_LATEST_RELEASE)));
        updBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        updBlock.addView(OneUiStyle.actionRow(this, tokens,
                "GitHub Setup Guide", "Source code, build steps, and compatibility notes",
                null, 0, 0, v -> openUrl(Config.URL_REPO)));
        updBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        updBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Download Gemma 4 E2B model", "Hugging Face (~2.58 GB, Apache 2.0)",
                null, 0, 0, v -> openUrl(Config.URL_GEMMA_MODEL)));
        content.addView(updBlock);

        renderSupportCommunitySection(content);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Reset"));
        LinearLayout resetBlock = OneUiStyle.focusBlock(this, tokens);
        resetBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Reset to safe defaults",
                "Restores default switches and clears manual overrides",
                "Reset", tokens.red, tokens.redSoft,
                v -> new AlertDialog.Builder(this)
                        .setTitle("Reset to safe defaults?")
                        .setMessage("This resets all Features Unlocker spoof switches, presets, and manual overrides to safe defaults.")
                        .setPositiveButton("Reset", (d, w) -> {
                            prefs.edit().clear().commit();
                            onAutoSaved();
                            renderPage();
                            toast("Reset to safe defaults.");
                        })
                        .setNegativeButton("Cancel", null)
                        .show()));
        content.addView(resetBlock);
    }

    private void startSettingsBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, SettingsBackupHelper.BACKUP_FILENAME);
        try {
            startActivityForResult(i, REQ_BACKUP_JSON);
        } catch (Throwable t) {
            toast("Could not open file saver.");
        }
    }

    private void startSettingsRestore() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "*/*"});
        try {
            startActivityForResult(i, REQ_RESTORE_JSON);
        } catch (Throwable t) {
            toast("Could not open file picker.");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();

        if (requestCode == REQ_EXPORT_TORCH_ZIP) {
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(TorchFixHelper.buildZipFromAssets(getApplicationContext()));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (finalErr == null) {
                        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.CONFIRM);
                        toast("Saved " + TorchFixHelper.ZIP_FILENAME);
                    } else {
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                        toast("Save failed: " + finalErr);
                    }
                });
            });
        } else if (requestCode == REQ_EXPORT_AI_XML_ZIP) {
            final boolean sepBasic = prefs.getBoolean(Config.K_FF_SEP_BASIC_BOOST, Config.D_FF_SEP_BASIC_BOOST);
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    os.write(FloatingFeaturePatchHelper.buildZipFromAssets(getApplicationContext(), sepBasic));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (finalErr == null) {
                        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.CONFIRM);
                        toast("Saved " + FloatingFeaturePatchHelper.ZIP_FILENAME);
                    } else {
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                        toast("Save failed: " + finalErr);
                    }
                });
            });
        } else if (requestCode == REQ_BACKUP_JSON) {
            final Map<String, ?> snapshot = new LinkedHashMap<>(prefs.getAll());
            runExclusiveAsync(() -> {
                String err = null;
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new IllegalStateException("Output stream unavailable");
                    String json = SettingsBackupHelper.exportJson(snapshot);
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                    os.flush();
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (finalErr == null) {
                        pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.CONFIRM);
                        toast("Backup saved (" + SettingsBackupHelper.BACKUP_FILENAME + ")");
                    } else {
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                        toast("Backup failed: " + finalErr);
                    }
                });
            });
        } else if (requestCode == REQ_RESTORE_JSON) {
            runExclusiveAsync(() -> {
                String err = null;
                Map<String, Object> parsed = null;
                try (InputStream is = getContentResolver().openInputStream(uri)) {
                    if (is == null) throw new IllegalStateException("Input stream unavailable");
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    byte[] buf = new byte[4096];
                    int total = 0;
                    int n;
                    while ((n = is.read(buf)) > 0 && total < 256 * 1024) {
                        baos.write(buf, 0, n);
                        total += n;
                    }
                    String json = new String(baos.toByteArray(), StandardCharsets.UTF_8);
                    parsed = SettingsBackupHelper.parseJson(json);
                } catch (Throwable t) {
                    err = t.getMessage();
                }
                final String finalErr = err;
                final Map<String, Object> finalParsed = parsed;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (finalErr != null) {
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                        toast("Restore failed: " + finalErr);
                        return;
                    }
                    if (finalParsed == null) {
                        OneUiHaptics.play(rootFrame, OneUiHaptics.Effect.REJECT);
                        toast("Invalid backup file. Make sure you chose a Features Unlocker JSON backup.");
                        return;
                    }
                    int count = SettingsBackupHelper.applyToPrefs(prefs, finalParsed);
                    OneUiHaptics.setEnabledCache(prefs.getBoolean(Config.K_HAPTICS, Config.D_HAPTICS));
                    pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                    applyBarDismissed = false;
                    renderPage();
                    syncApplyBar();
                    toast("Restored " + count + " settings. Tap Apply & restart if needed.");
                });
            });
        }
    }

    private void renderSupportCommunitySection(LinearLayout content) {
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Support & Community"));
        LinearLayout block = OneUiStyle.focusBlock(this, tokens);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(dp(20), dp(16), dp(20), dp(16));

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);

        ImageView emblem = OneUiStyle.heroEmblem(this, R.drawable.hero_emblem_v3, 44, 14,
                "Support Features Unlocker");
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(dp(44), dp(44));
        elp.setMarginEnd(dp(12));
        headRow.addView(emblem, elp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);
        TextView heading = new TextView(this);
        heading.setText("Support development");
        heading.setTextSize(16f);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        heading.setTextColor(tokens.textPrimary);
        textCol.addView(heading);

        TextView sub = new TextView(this);
        sub.setText("Free & open-source forever. Chip in via GitHub Sponsors if this helped!");
        sub.setTextSize(13f);
        sub.setTextColor(tokens.textSecondary);
        sub.setPadding(0, dp(3), 0, 0);
        textCol.addView(sub);
        headRow.addView(textCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(headRow);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(14);

        TextView beerBtn = OneUiStyle.softAccentButton(this, tokens, "Buy me a beer",
                v -> openUrl(Config.URL_SPONSORS));
        beerBtn.setMaxLines(1);
        beerBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams lLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        lLp.setMarginEnd(dp(6));
        btnRow.addView(beerBtn, lLp);

        TextView cakeBtn = OneUiStyle.softAccentButton(this, tokens, "Buy me a cake",
                v -> openUrl(Config.URL_SPONSORS));
        cakeBtn.setMaxLines(1);
        cakeBtn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
        rLp.setMarginStart(dp(6));
        btnRow.addView(cakeBtn, rLp);

        top.addView(btnRow, brLp);
        block.addView(top);

        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        block.addView(OneUiStyle.actionRow(this, tokens,
                "Follow @frankonedigital on X",
                "Release announcements, One UI tips, and updates",
                null, 0, 0,
                v -> openUrl(Config.URL_X_PROFILE)));

        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        block.addView(OneUiStyle.actionRow(this, tokens,
                "FrankOneDigital.com",
                "Guides, downloads, and projects",
                null, 0, 0,
                v -> openUrl(Config.URL_WEBSITE)));

        content.addView(block);
    }

    // ==================== SHARED HELPERS ====================
    private void applyEnabledState(View v, boolean enabled) {
        v.setEnabled(enabled);
        v.setClickable(enabled);
        v.setAlpha(enabled ? 1f : 0.45f);
    }

    private String pkgVersion(String pkg) {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(pkg, 0);
            if (pi == null) return null;
            return pi.versionName != null ? pi.versionName : String.valueOf(pi.getLongVersionCode());
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        } catch (Throwable t) {
            return null;
        }
    }

    private void addPrereqRow(LinearLayout parent, String title, String subtitle, String pill, boolean ok) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(14), dp(18), dp(14));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tvT = new TextView(this);
        tvT.setText(title);
        tvT.setTextSize(15.5f);
        tvT.setTextColor(tokens.textPrimary);
        col.addView(tvT);

        TextView tvS = new TextView(this);
        tvS.setText(subtitle);
        tvS.setTextSize(12.5f);
        tvS.setTextColor(tokens.textSecondary);
        tvS.setPadding(0, dp(2), 0, 0);
        col.addView(tvS);

        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        clp.setMarginEnd(dp(10));
        row.addView(col, clp);

        row.addView(OneUiStyle.statusPill(this, pill,
                ok ? tokens.green : tokens.orange,
                ok ? tokens.greenSoft : tokens.orangeSoft));
        parent.addView(row);
    }

    private void addNoteCard(LinearLayout parent, String heading, String body) {
        LinearLayout card = OneUiStyle.focusBlock(this, tokens);
        card.setPadding(dp(20), dp(16), dp(20), dp(16));
        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextSize(14.5f);
        h.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        h.setTextColor(tokens.textPrimary);
        card.addView(h);
        TextView b = new TextView(this);
        b.setText(body);
        b.setTextSize(13f);
        b.setTextColor(tokens.textSecondary);
        b.setPadding(0, dp(6), 0, 0);
        card.addView(b);
        parent.addView(card);
    }

    private void addFieldLabel(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(13f);
        tv.setTextColor(tokens.textSecondary);
        tv.setPadding(dp(4), dp(10), dp(4), dp(6));
        parent.addView(tv);
    }

    private boolean isPresetOn(String id) {
        Boolean def = Config.PRESET_DEFAULTS.get(id);
        return prefs.getBoolean(Config.K_PRESET_PREFIX + id, Boolean.TRUE.equals(def));
    }

    private Map<String, Boolean> readPresetMap() {
        Map<String, Boolean> presetMap = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
            presetMap.put(e.getKey(), prefs.getBoolean(Config.K_PRESET_PREFIX + e.getKey(), Boolean.TRUE.equals(e.getValue())));
        }
        return presetMap;
    }

    private RestartHelper.PrefsSnapshot readSnapshot() {
        return new RestartHelper.PrefsSnapshot(
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                prefs.getInt(Config.K_ONEUI, Config.D_ONEUI),
                prefs.getInt(Config.K_SEP, Config.D_SEP),
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES),
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP),
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON),
                prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION),
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON),
                prefs.getString(Config.K_MODEL, Config.D_MODEL),
                prefs.getString(Config.K_MARKETNAME, Config.D_MARKETNAME),
                prefs.getString(Config.K_DEVICE, Config.D_DEVICE),
                prefs.getString(Config.K_PRODUCT, Config.D_PRODUCT),
                prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                readPresetMap(),
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                prefs.getBoolean(Config.K_HEALTH_ASSIST, Config.D_HEALTH_ASSIST),
                prefs.getBoolean(Config.K_NOW_SUITE, Config.D_NOW_SUITE)
        );
    }

    private void promptRestart(final RestartHelper.RestartPlan plan) {
        new AlertDialog.Builder(this)
                .setTitle("Restart apps to apply changes?")
                .setMessage(plan.describeForUser()
                        + "\n\nGrant root (KernelSU or Magisk) if prompted. Apply these restarts now?")
                .setPositiveButton("Yes, restart now", (d, w) -> {
                    if (!runExclusiveAsync(() -> {
                        final RestartHelper.ExecResult res = RestartHelper.executeWithRoot(plan);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (res.rootAvailable) {
                                hideApplyBar(true);
                                pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                                toast(res.message);
                            } else {
                                new AlertDialog.Builder(this)
                                        .setTitle("Root permission needed")
                                        .setMessage(res.message)
                                        .setPositiveButton("OK", null)
                                        .show();
                            }
                        });
                    })) return;
                    toast("Restarting changed apps...");
                })
                .setNegativeButton("Later", (d, w) ->
                        toast("Saved. Force-stop changed apps manually when ready."))
                .show();
    }

    private long installedVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null) return pi.getLongVersionCode();
        } catch (Throwable ignored) {}
        return 24L;
    }

    private String installedVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (Throwable ignored) {}
        return "3.2";
    }

    private void runBugReport(final String installedVer) {
        final long code = installedVersionCode();
        if (!runExclusiveAsync(() -> {
            final String baseReport = BugReportCollector.collect(
                    getApplicationContext(), installedVer, code, worldReadable, isModuleActive(), prefs);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                final String[] activeReport = new String[]{baseReport};

                LinearLayout wrap = new LinearLayout(this);
                wrap.setOrientation(LinearLayout.VERTICAL);
                wrap.setPadding(dp(16), dp(10), dp(16), dp(6));

                final TextView rootLogsBtn = OneUiStyle.stadiumButton(this, tokens,
                        "Include root crash logs (su)", false, null);
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                blp.bottomMargin = dp(10);
                wrap.addView(rootLogsBtn, blp);

                ScrollView sv = new ScrollView(this);
                final TextView tv = new TextView(this);
                tv.setText(baseReport);
                tv.setTextSize(12);
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextIsSelectable(true);
                tv.setPadding(dp(4), dp(4), dp(4), dp(8));
                sv.addView(tv);
                wrap.addView(sv, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

                rootLogsBtn.setOnClickListener(v -> {
                    if (!runExclusiveAsync(() -> {
                        final String rootSection = BugReportCollector.collectRootLogs();
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            activeReport[0] = baseReport + "\n" + rootSection;
                            tv.setText(activeReport[0]);
                            rootLogsBtn.setText("Root crash logs included");
                            rootLogsBtn.setAlpha(0.6f);
                            pulseGlow(AiEdgeGlowOverlay.PulseKind.SAVE);
                        });
                    })) return;
                    rootLogsBtn.setEnabled(false);
                    rootLogsBtn.setText("Collecting root crash logs...");
                });

                new AlertDialog.Builder(this)
                        .setTitle("Bug & APK Report (review before sharing)")
                        .setView(wrap)
                        .setPositiveButton("Copy", (d, w) -> {
                            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Report", activeReport[0]));
                                toast("Report copied to clipboard.");
                            }
                        })
                        .setNeutralButton("Share...", (d, w) -> {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_SUBJECT, "Features Unlocker v" + installedVer + " diagnostic report");
                            send.putExtra(Intent.EXTRA_TEXT, activeReport[0]);
                            startActivity(Intent.createChooser(send, "Share diagnostic report"));
                        })
                        .setNegativeButton("GitHub Issue", (d, w) -> {
                            String issueTitle = "Report: " + Build.MODEL + " (v" + installedVer + ")";
                            openUrl(BugReportCollector.buildGitHubIssueUrl(issueTitle, activeReport[0]));
                        })
                        .show();
            });
        })) return;
        toast("Collecting diagnostic and APK report...");
    }

    private void runUpdateCheck(final String installedVer) {
        if (!runExclusiveAsync(() -> {
            final UpdateChecker.CheckResult res = UpdateChecker.fetchLatestRelease();
            runOnUiThread(() -> {
                updateChecking = false;
                if (isFinishing() || isDestroyed()) return;
                if (res.info == null) {
                    String err = res.error != null ? res.error : "Unknown update error";
                    updateStatusText = err;
                    renderPage();
                    new AlertDialog.Builder(this)
                            .setTitle("Update check failed")
                            .setMessage(err + "\n\nYou can still open GitHub Releases in your browser.")
                            .setPositiveButton("Open GitHub Releases", (d, w) -> openUrl(Config.URL_LATEST_RELEASE))
                            .setNegativeButton("Close", null)
                            .show();
                    return;
                }
                final UpdateChecker.ReleaseInfo info = res.info;
                pulseGlow(AiEdgeGlowOverlay.PulseKind.APPLY);
                if (UpdateChecker.isNewer(installedVer, info.tagName)) {
                    updateStatusText = "Update available: " + info.tagName;
                    renderPage();
                    StringBuilder msg = new StringBuilder();
                    msg.append("Installed: v").append(installedVer).append("\n");
                    msg.append("Latest: ").append(info.tagName).append("\n\n");
                    if (info.notes != null && !info.notes.isEmpty()) msg.append(info.notes).append("\n\n");
                    msg.append("Remember: restart System UI once after updating if System UI is scoped.");
                    final String dlUrl = info.apkDownloadUrl != null ? info.apkDownloadUrl : info.htmlUrl;
                    new AlertDialog.Builder(this)
                            .setTitle("Update available: " + info.tagName)
                            .setMessage(msg.toString())
                            .setPositiveButton("Download APK", (d, w) -> openUrl(dlUrl))
                            .setNeutralButton("Release page", (d, w) -> openUrl(info.htmlUrl))
                            .setNegativeButton("Later", null)
                            .show();
                } else {
                    updateStatusText = "Up to date (installed v" + installedVer + ", latest " + info.tagName + ")";
                    renderPage();
                    toast("You are on the latest version (" + info.tagName + ").");
                }
            });
        })) return;
        updateChecking = true;
        updateStatusText = "Checking GitHub Releases...";
        renderPage();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            toast("Could not open browser.");
        }
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; }
    }

    private int dp(int v) { return OneUiStyle.dp(this, v); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
