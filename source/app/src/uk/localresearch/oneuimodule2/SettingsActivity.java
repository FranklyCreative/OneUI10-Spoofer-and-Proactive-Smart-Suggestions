package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Samsung One UI 9 Galaxy Labs inspired interface for Features Unlocker.
 * Opened from the launcher or from LSPosed / Vector > Modules > settings.
 */
public final class SettingsActivity extends Activity {

    private static final int REQ_EXPORT_TORCH_ZIP = 77;

    private enum Page {
        HOME,
        AI_CORE,
        AI_SELECT,
        WRITING_TRANSCRIPT,
        OBJECT_ERASER,
        TORCH_FIX,
        HEADLINE,
        IDENTITY,
        TOOLS,
        APP_SETTINGS
    }

    private SharedPreferences prefs;
    private boolean worldReadable;
    private OneUiStyle.Tokens tokens;
    private CompatChecker.DeviceSnapshot device;
    private Map<String, CompatChecker.FeatureStatus> compat;
    private RestartHelper.PrefsSnapshot sessionBaseline;

    private Page currentPage = Page.HOME;
    private boolean showAppsTab = false;
    private boolean advancedNumericExpanded = false;
    private boolean riskyAppsExpanded = false;
    private boolean applyBarDismissed = false;
    private String updateStatusText = null;
    private boolean updateChecking = false;

    private FrameLayout rootFrame;
    private LinearLayout pageContainer;
    private LinearLayout applyBarWrap;
    private TextView applyBarBtn;
    private AiEdgeGlowOverlay aiGlow;
    private int insetTop, insetBottom, insetLeft, insetRight;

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
        rootFrame.post(() -> {
            if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.OPEN);
        });
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        if (aiGlow != null) {
            aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.OPEN);
        }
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
    public void onBackPressed() {
        if (currentPage != Page.HOME) {
            currentPage = Page.HOME;
            renderPage();
            return;
        }
        super.onBackPressed();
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
            applyBarWrap.setVisibility(View.GONE);
            toast("Saved. Force-stop changed apps (or tap Wrench > Apply) when ready.");
        });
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
    }

    private void syncApplyBar() {
        RestartHelper.RestartPlan plan = RestartHelper.computePlan(sessionBaseline, readSnapshot());
        if (plan.hasActions() && !applyBarDismissed) {
            int count = plan.packagesToForceStop.size() + (plan.needsSystemUiRestart ? 1 : 0);
            applyBarBtn.setText("Apply & restart (" + count + ")");
            applyBarWrap.setVisibility(View.VISIBLE);
        } else {
            applyBarWrap.setVisibility(View.GONE);
        }
    }

    private void hideApplyBar(boolean resetBaseline) {
        if (resetBaseline) sessionBaseline = readSnapshot();
        applyBarDismissed = false;
        applyBarWrap.setVisibility(View.GONE);
    }

    private void onAutoSaved() {
        applyBarDismissed = false;
        syncApplyBar();
        if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.SAVE);
    }

    private void openPage(Page p) {
        currentPage = p;
        renderPage();
    }

    private void renderPage() {
        pageContainer.removeAllViews();
        switch (currentPage) {
            case HOME: renderHome(); break;
            case AI_CORE: renderAiCoreDetail(); break;
            case AI_SELECT: renderAiSelectDetail(); break;
            case WRITING_TRANSCRIPT: renderWritingTranscriptDetail(); break;
            case OBJECT_ERASER: renderObjectEraserDetail(); break;
            case TORCH_FIX: renderTorchFixDetail(); break;
            case HEADLINE: renderHeadlineDetail(); break;
            case IDENTITY: renderIdentityDetail(); break;
            case TOOLS: renderToolsPage(); break;
            case APP_SETTINGS: renderAppSettingsPage(); break;
        }
        syncApplyBar();
    }

    private LinearLayout beginScrollablePage(View headerView) {
        if (headerView != null) pageContainer.addView(headerView);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(14), dp(4), dp(14), dp(104) + insetBottom);
        sv.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        pageContainer.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        return content;
    }

    // ==================== HOME (Samsung One UI 9 Galaxy Labs layout) ====================
    private void renderHome() {
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(22), dp(14), dp(12), dp(10));

        TextView title = new TextView(this);
        title.setText("Features Unlocker");
        title.setTextSize(22f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setTextColor(tokens.textPrimary);
        topBar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        topBar.addView(OneUiStyle.iconButton(this, tokens, OneUiStyle.IconType.WRENCH,
                "Tools and spoof check", v -> openPage(Page.TOOLS)));
        topBar.addView(OneUiStyle.iconButton(this, tokens, OneUiStyle.IconType.GEAR,
                "Settings and updates", v -> openPage(Page.APP_SETTINGS)));

        LinearLayout content = beginScrollablePage(topBar);

        // Segmented [ Features | Apps ] pill bar
        LinearLayout seg = OneUiStyle.segmentedToggle(
                this, tokens, "Features", "Apps", !showAppsTab,
                () -> { if (showAppsTab) { showAppsTab = false; renderPage(); } },
                () -> { if (!showAppsTab) { showAppsTab = true; renderPage(); } });
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segLp.setMargins(dp(4), dp(4), dp(4), dp(14));
        content.addView(seg, segLp);

        // Quiet alert banner ONLY if LSPosed / Vector settings sharing is not active
        if (!worldReadable) {
            LinearLayout warn = OneUiStyle.focusBlock(this, tokens);
            warn.setBackground(OneUiStyle.roundedBg(this, tokens.orangeSoft, 24));
            warn.setPadding(dp(18), dp(14), dp(18), dp(14));
            TextView wt = new TextView(this);
            wt.setText("Enable Features Unlocker in LSPosed or Vector");
            wt.setTextSize(14.5f);
            wt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            wt.setTextColor(tokens.orange);
            warn.addView(wt);
            TextView ws = new TextView(this);
            ws.setText("Settings sharing is inactive. Enable the module in LSPosed or Vector, then reopen this app.");
            ws.setTextSize(12.5f);
            ws.setTextColor(tokens.textBody);
            ws.setPadding(0, dp(3), 0, 0);
            warn.addView(ws);
            content.addView(warn);
        }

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
        final Runnable onClick;
        final boolean auroraHighlight;

        CatItem(String key, String group, SquircleIconView.Kind icon,
                String title, String subtitle, int subColor,
                Runnable onClick, boolean auroraHighlight) {
            this.key = key;
            this.group = group;
            this.icon = icon;
            this.title = title;
            this.subtitle = subtitle;
            this.subColor = subColor;
            this.onClick = onClick;
            this.auroraHighlight = auroraHighlight;
        }
    }

    private List<CatItem> buildAllCategories() {
        List<CatItem> list = new ArrayList<>();
        boolean masterOn = prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED);
        boolean aiOn = prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON);
        int aiVal = prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION);
        boolean aiSelOn = isPresetOn("aiselect");
        boolean aiAssistOn = prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE);
        boolean eraserOn = prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER);
        boolean headlineOn = prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE);
        boolean modelOn = prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON);
        boolean repliesOn = SuggestionsConfig.prefs(this).getBoolean(
                SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED);

        // Group: A (AI)
        int aiActiveCount = (masterOn ? 1 : 0) + (masterOn && aiOn ? 1 : 0);
        String aiSub = !masterOn ? "Paused"
                : (aiActiveCount + " active \u00b7 One UI " + Config.pretty(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI))
                + (aiOn ? " & AI " + aiVal : ""));
        list.add(new CatItem(CompatChecker.CAT_AI_CORE, "AI", SquircleIconView.Kind.AI_CORE,
                "Galaxy AI & One UI 10", aiSub,
                masterOn ? tokens.accentText : tokens.textSecondary,
                () -> openPage(Page.AI_CORE), false));

        CompatChecker.FeatureStatus stAiSel = compat.get(CompatChecker.CAT_AI_SELECT);
        String selSub = stAiSel != null && !stAiSel.available ? stAiSel.badge
                : (aiSelOn ? "1 active \u00b7 Ask Bixby & Capture" : "None active");
        list.add(new CatItem(CompatChecker.CAT_AI_SELECT, "AI", SquircleIconView.Kind.AI_SELECT,
                "AI Select & Ask Bixby", selSub,
                (stAiSel != null && !stAiSel.available) ? tokens.orange
                        : (aiSelOn ? tokens.textSecondary : tokens.textSecondary),
                () -> openPage(Page.AI_SELECT), false));

        CompatChecker.FeatureStatus stAssist = compat.get(CompatChecker.CAT_WRITING_TRANSCRIPT);
        String assistSub = stAssist != null && !stAssist.available ? stAssist.badge
                : (aiAssistOn ? "Active \u00b7 Writing, Transcript & Bixby (AI-safe)" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_WRITING_TRANSCRIPT, "AI", SquircleIconView.Kind.WRITING_TRANSCRIPT,
                "Writing, Transcript & Bixby AI", assistSub,
                (stAssist != null && !stAssist.available) ? tokens.orange
                        : (aiAssistOn ? tokens.accentText : tokens.textSecondary),
                () -> openPage(Page.WRITING_TRANSCRIPT), false));

        CompatChecker.FeatureStatus stEraser = compat.get(CompatChecker.CAT_OBJECT_ERASER);
        String erSub = stEraser != null && !stEraser.available ? stEraser.badge
                : (eraserOn ? "Active \u00b7 Gallery, Photo Editor & Cloud Core" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_OBJECT_ERASER, "AI", SquircleIconView.Kind.OBJECT_ERASER,
                "Photo Assist & Object Eraser", erSub,
                eraserOn ? tokens.accentText : tokens.textSecondary,
                () -> openPage(Page.OBJECT_ERASER), false));

        String repSub = repliesOn ? "1 active \u00b7 On-device Gemma 4" : "None active";
        list.add(new CatItem(CompatChecker.CAT_SMART_REPLIES, "AI", SquircleIconView.Kind.SMART_REPLIES,
                "Proactive Smart Replies", repSub,
                repliesOn ? tokens.accentText : tokens.textSecondary,
                () -> startActivity(new Intent(this, SuggestionsSettingsActivity.class)), repliesOn));

        // Group: C (Camera & System)
        CompatChecker.FeatureStatus stTorch = compat.get(CompatChecker.CAT_TORCH_FIX);
        String torchSub = stTorch != null && !stTorch.available ? stTorch.badge
                : (device.torchBindMounted ? "1 active \u00b7 Bind-mounted"
                : (device.torchFlagPresent ? "Active in stock ROM" : "Ready to install v2.1"));
        list.add(new CatItem(CompatChecker.CAT_TORCH_FIX, "Camera & System", SquircleIconView.Kind.TORCH_FIX,
                "Camera Assistant Torch Fix", torchSub,
                (device.torchBindMounted || device.torchFlagPresent) ? tokens.green : tokens.textSecondary,
                () -> openPage(Page.TORCH_FIX), false));

        CompatChecker.FeatureStatus stHl = compat.get(CompatChecker.CAT_HEADLINE);
        String hlSub = stHl != null && !stHl.available ? stHl.badge
                : (headlineOn ? "1 active \u00b7 System UI pill" : "Off (opt-in)");
        list.add(new CatItem(CompatChecker.CAT_HEADLINE, "Camera & System", SquircleIconView.Kind.HEADLINE,
                "Samsung Headline", hlSub,
                (stHl != null && !stHl.available) ? tokens.orange : tokens.textSecondary,
                () -> openPage(Page.HEADLINE), false));

        // Group: Device
        String idSub = modelOn
                ? ("1 active \u00b7 " + prefs.getString(Config.K_MODEL, Config.D_MODEL))
                : "Stock identity (" + Build.MODEL + ")";
        list.add(new CatItem(CompatChecker.CAT_IDENTITY, "Device", SquircleIconView.Kind.IDENTITY,
                "Device Identity & Version", idSub,
                modelOn ? tokens.accentText : tokens.textSecondary,
                () -> openPage(Page.IDENTITY), false));

        return list;
    }

    private void renderFeaturesTab(LinearLayout content) {
        Map<String, List<CatItem>> grouped = new LinkedHashMap<>();
        for (CatItem item : buildAllCategories()) {
            grouped.computeIfAbsent(item.group, k -> new ArrayList<>()).add(item);
        }
        renderGroupedCards(content, grouped);
    }

    private void renderAppsTab(LinearLayout content) {
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Safe app presets (" + countEnabledPresets() + " active)"));
        LinearLayout safeBlock = OneUiStyle.focusBlock(this, tokens);
        String[] safeIds = {"aiselect", "writing_assist", "transcript_assist", "bixby", "photoeditor", "camera", "goodlock", "samsungapps", "test"};
        for (int i = 0; i < safeIds.length; i++) {
            final String id = safeIds[i];
            String label = Config.PRESET_LABELS.get(id);
            String[] pkgs = Config.PRESETS.get(id);
            if (label == null || pkgs == null) continue;
            OneUiStyle.switchRow(safeBlock, this, tokens,
                    label, String.join(", ", pkgs), isPresetOn(id),
                    (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + id, checked).commit(); onAutoSaved(); });
            if (i < safeIds.length - 1) safeBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        }
        content.addView(safeBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Experimental"));
        LinearLayout expBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(expBlock, this, tokens,
                "Samsung Camera (experimental)",
                "Off by default. One UI 9 and non-S26 camera builds crash when spoofed to One UI 10. Model spoof is always skipped inside Camera.",
                isPresetOn("samsung_camera"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "samsung_camera", checked).commit(); onAutoSaved(); });
        content.addView(expBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Risky & advanced"));
        LinearLayout riskyBlock = OneUiStyle.focusBlock(this, tokens);
        riskyBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Risky presets & custom scope",
                "Galaxy Store, Settings, and allow any scoped app",
                riskyAppsExpanded ? "Hide" : "Show", tokens.orange, tokens.orangeSoft,
                v -> { riskyAppsExpanded = !riskyAppsExpanded; renderPage(); }));
        if (riskyAppsExpanded) {
            riskyBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            OneUiStyle.switchRow(riskyBlock, this, tokens,
                    "Galaxy Store", "May offer apps that will not run (com.sec.android.app.samsungapps)",
                    isPresetOn("store"),
                    (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "store", checked).commit(); onAutoSaved(); });
            riskyBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            OneUiStyle.switchRow(riskyBlock, this, tokens,
                    "Settings (risky)", "Can crash Android Settings (com.android.settings)",
                    isPresetOn("settings"),
                    (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "settings", checked).commit(); onAutoSaved(); });
            riskyBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
            OneUiStyle.switchRow(riskyBlock, this, tokens,
                    "Allow any other scoped app",
                    "Hook any app ticked in LSPosed or Vector even if not in a preset",
                    prefs.getBoolean(Config.K_ANY_SCOPED, Config.D_ANY_SCOPED),
                    (btn, checked) -> { prefs.edit().putBoolean(Config.K_ANY_SCOPED, checked).commit(); onAutoSaved(); });
        }
        content.addView(riskyBlock);

        addNoteCard(content, "Permanent safety blocklist",
                "Never version-spoofed even if scoped: Android System, System UI, Phone, Launcher, Samsung Pay/Wallet, Knox, Samsung Account, Find My Mobile, Google Play services, and Play Store.");

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Phone & One UI Compatibility"));
        renderCompatibilityCard(content);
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

    // ==================== DETAIL: GALAXY AI & ONE UI 10 ====================
    private void renderAiCoreDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Galaxy AI & One UI 10", () -> openPage(Page.HOME)));

        LinearLayout mainBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Master spoof switch",
                "Enable version and AI spoofing in ticked apps only",
                prefs.getBoolean(Config.K_ENABLED, Config.D_ENABLED),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_ENABLED, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Samsung AI version 20271",
                "Spoofs SemFloatingFeature AI version and sets DISABLE_NATIVE_AI to false",
                prefs.getBoolean(Config.K_AI_VERSION_ON, Config.D_AI_VERSION_ON),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_AI_VERSION_ON, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "One UI 10 feature flags",
                "Report com.samsung.android.oneui.version flags up to spoofed version",
                prefs.getBoolean(Config.K_FEATURES, Config.D_FEATURES),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_FEATURES, checked).commit(); onAutoSaved(); });
        mainBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        OneUiStyle.switchRow(mainBlock, this, tokens,
                "Answer getprop subprocesses",
                "Return spoofed values when an app executes /system/bin/getprop",
                prefs.getBoolean(Config.K_GETPROP, Config.D_GETPROP),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_GETPROP, checked).commit(); onAutoSaved(); });
        content.addView(mainBlock);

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

            addFieldLabel(form, "ro.build.version.oneui (100000 = One UI 10.0)");
            EditText etOneUi = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_ONEUI, Config.D_ONEUI)), "100000", InputType.TYPE_CLASS_NUMBER);
            form.addView(etOneUi);

            addFieldLabel(form, "ro.build.version.sep & SEM_PLATFORM_INT (190000 = One UI 10)");
            EditText etSep = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_SEP, Config.D_SEP)), "190000", InputType.TYPE_CLASS_NUMBER);
            form.addView(etSep);

            addFieldLabel(form, "Samsung AI version (20271 unlocks One UI 10 AI UI flags)");
            EditText etAi = OneUiStyle.styledEditText(this, tokens,
                    String.valueOf(prefs.getInt(Config.K_AI_VERSION, Config.D_AI_VERSION)), "20271", InputType.TYPE_CLASS_NUMBER);
            form.addView(etAi);

            TextView saveBtn = OneUiStyle.stadiumButton(this, tokens, "Save numeric values", true, v -> {
                int o = parse(etOneUi.getText().toString());
                int s = parse(etSep.getText().toString());
                int ai = parse(etAi.getText().toString());
                if (o < 10000 || o > 990000 || s < 100000 || s > 990000) {
                    toast("Values look wrong. Use e.g. 100000 and 190000.");
                    return;
                }
                if (!Config.validAiVersion(ai)) {
                    toast("AI version must be 5 digits like 20271 (20200-20999).");
                    return;
                }
                prefs.edit().putInt(Config.K_ONEUI, o).putInt(Config.K_SEP, s).putInt(Config.K_AI_VERSION, ai).commit();
                toast("Numeric values saved.");
                onAutoSaved();
                renderPage();
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            slp.topMargin = dp(14);
            form.addView(saveBtn, slp);
            advBlock.addView(form);
        }
        content.addView(advBlock);
    }

    // ==================== DETAIL: AI SELECT & ASK BIXBY ====================
    private void renderAiSelectDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "AI Select & Ask Bixby", () -> openPage(Page.HOME)));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable AI Select spoofing",
                "Hooks com.samsung.android.app.smartcapture for Ask Bixby and My Collection UI",
                isPresetOn("aiselect"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "aiselect", checked).commit(); onAutoSaved(); });
        content.addView(block);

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
        content.addView(prereq);

        addNoteCard(content, "Setup notes",
                "1. Tick Samsung Capture in LSPosed or Vector scope and complete Bixby onboarding once.\n"
                        + "2. On One UI 9.0 or earlier, installing S26 Ultra SmartCapture 6.3.50 (targetSdk 37) can enable Ask Bixby, but Screen Recorder may force close due to Android 17 framework differences. Uninstall updates to Samsung Capture in Android Settings if you need stock Screen Recorder back.");
    }

    // ==================== DETAIL: WRITING, TRANSCRIPT & BIXBY AI ====================
    private void renderWritingTranscriptDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Writing, Transcript & Bixby AI", () -> openPage(Page.HOME)));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Spoof Writing, Transcript & Bixby AI flags",
                "Sets LLM 0.81, 3B model, offline LLM, AI Agent, clears Awesome Intelligence cap, and sets sep_basic in Bixby. Skips One UI/SEP spoofing for early-One-UI safety.",
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE),
                (btn, checked) -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_AI_ASSIST_SUITE, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "writing_assist", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", true);
                    }
                    ed.commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Writing Assist preset",
                "Samsung Keyboard (honeyboard) & IntelliVoice Service",
                isPresetOn("writing_assist"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "writing_assist", checked).commit(); onAutoSaved(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Transcript Assist preset",
                "Samsung Voice Recorder (com.sec.android.app.voicenote)",
                isPresetOn("transcript_assist"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "transcript_assist", checked).commit(); onAutoSaved(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Bixby Agent preset (A-series / One UI 9)",
                "Spoofs sep_basic, AI Agent, and Long Key Service inside com.samsung.android.bixby.agent",
                isPresetOn("bixby"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "bixby", checked).commit(); onAutoSaved(); });
        content.addView(block);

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
        addPrereqRow(det, "IntelliVoice Service",
                device.intelliVoiceVer == null ? "Not installed" : "v" + device.intelliVoiceVer,
                device.intelliVoiceVer != null ? "Installed" : "Missing", device.intelliVoiceVer != null);
        det.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(det, "Bixby Agent",
                device.bixbyVer == null ? "Not installed" : "v" + device.bixbyVer,
                device.bixbyVer != null ? "Installed" : "Missing", device.bixbyVer != null);
        content.addView(det);

        addNoteCard(content, "Setup notes & early-One-UI safety",
                "1. Tick Samsung Keyboard, Voice Recorder, IntelliVoice Service (and Bixby if needed) in LSPosed or Vector scope, then tap Apply & restart.\n\n"
                        + "2. Early-One-UI AI-safe mode skips One UI and SEP version spoofing inside these packages to reduce compatibility risks. It cannot guarantee the features will work or prevent every crash.\n\n"
                        + "3. Language packs still download from Samsung servers. On budget A-series phones without preinstalled Bixby (such as Galaxy A16), Bixby also requires mounting as /system/priv-app with privapp-permissions via KernelSU or Magisk.");
    }

    // ==================== DETAIL: PHOTO ASSIST & OBJECT ERASER ====================
    private void renderObjectEraserDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Photo Assist & Object Eraser", () -> openPage(Page.HOME)));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Spoof Photo Assist & Object Eraser flags",
                "Sets OBJECT_ERASER, SHADOW_ERASER, REFLECTION_ERASER, SPOT_FIXER, SMART_LASSO, MIDAS_PRO, STYLE_TRANSFER, C2PA, and Gallery PBE/GENIMAGE flags",
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                (btn, checked) -> {
                    SharedPreferences.Editor ed = prefs.edit().putBoolean(Config.K_OBJECT_ERASER, checked);
                    if (checked) {
                        ed.putBoolean(Config.K_PRESET_PREFIX + "photoeditor", true);
                        ed.putBoolean(Config.K_PRESET_PREFIX + "samsungapps", true);
                    }
                    ed.commit();
                    onAutoSaved();
                    renderPage();
                });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Photo Assist scope preset",
                "Photo Editor, Visual Cloud Core, and AI Core (AI-safe mode: skips One UI/SEP spoof)",
                isPresetOn("photoeditor"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "photoeditor", checked).commit(); onAutoSaved(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(block, this, tokens,
                "Samsung Gallery preset",
                "Included in Samsung apps preset (com.sec.android.gallery3d)",
                isPresetOn("samsungapps"),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_PRESET_PREFIX + "samsungapps", checked).commit(); onAutoSaved(); });
        content.addView(block);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Detected Photo Assist components"));
        LinearLayout det = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(det, "Samsung Photo Editor",
                device.photoEditorVer == null ? "Not installed" : "v" + device.photoEditorVer,
                device.photoEditorVer != null ? "Installed" : "Missing", device.photoEditorVer != null);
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
                "Tick Gallery (com.sec.android.gallery3d), Photo Editor (com.sec.android.mimage.photoretouching), Visual Cloud Core (com.samsung.android.visual.cloudcore), and AI Core (com.samsung.android.aicore) in LSPosed or Vector scope, then tap Apply & restart.\n\n"
                        + "Hooking Visual Cloud Core refreshes Photo Assist availability in Settings > Galaxy AI without risking hooking Android Settings. Version spoofing is automatically skipped inside Photo Editor, Visual Cloud Core, and AI Core for early-One-UI safety.");
    }

    // ==================== DETAIL: CAMERA ASSISTANT TORCH FIX ====================
    private void renderTorchFixDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Camera Assistant Torch Fix", () -> openPage(Page.HOME)));

        TorchFixHelper.TorchStatus ts = TorchFixHelper.probeReadOnly();
        LinearLayout statusCard = OneUiStyle.focusBlock(this, tokens);
        addPrereqRow(statusCard, "Flashlight flag status",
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
                "Apply Torch Fix live (no reboot)", true, v -> runTorchLive());
        actCard.addView(liveBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView installBtn = OneUiStyle.stadiumButton(this, tokens,
                "Install persistent boot module (permanent root)", false, v -> runTorchInstall());
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = dp(10);
        actCard.addView(installBtn, ilp);

        TextView removeBtn = OneUiStyle.stadiumButton(this, tokens,
                "Remove Torch Fix live (no reboot)", false, v -> runTorchRemove());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        actCard.addView(removeBtn, rlp);

        TextView saveZipBtn = OneUiStyle.stadiumButton(this, tokens,
                "Save zip to phone for manual flash", false, v -> startTorchZipExport());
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
        toast("Applying Torch Fix live (no reboot)...");
        new Thread(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.applyLiveWithRoot();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok && aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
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
        }, "torch-live").start();
    }

    private void runTorchInstall() {
        toast("Installing Torch Fix v2.1...");
        new Thread(() -> {
            final TorchFixHelper.ActionResult r = TorchFixHelper.installWithRoot(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (r.ok && aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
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
        }, "torch-install").start();
    }

    private void runTorchRemove() {
        new AlertDialog.Builder(this)
                .setTitle("Remove Torch Fix live?")
                .setMessage("This unmounts the patched camera-feature.xml immediately with no reboot needed and removes any installed boot module.")
                .setPositiveButton("Remove", (d, w) -> {
                    toast("Removing Torch Fix live...");
                    new Thread(() -> {
                        final TorchFixHelper.ActionResult r = TorchFixHelper.removeWithRoot();
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (r.ok && aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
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
                    }, "torch-remove").start();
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
            toast("Could not open file saver");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT_TORCH_ZIP && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new IllegalStateException("Output stream unavailable");
                os.write(TorchFixHelper.buildZipFromAssets(this));
                os.flush();
                if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.SAVE);
                toast("Saved " + TorchFixHelper.ZIP_FILENAME);
            } catch (Throwable t) {
                toast("Save failed: " + t.getMessage());
            }
        }
    }

    // ==================== DETAIL: SAMSUNG HEADLINE ====================
    private void renderHeadlineDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Samsung Headline", () -> openPage(Page.HOME)));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Enable Samsung Headline in System UI",
                "Sets persist.debug.sysui.headline=true and AI 20271 inside System UI only without changing One UI version",
                prefs.getBoolean(Config.K_SYSUI_HEADLINE, Config.D_SYSUI_HEADLINE),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_SYSUI_HEADLINE, checked).commit(); onAutoSaved(); });
        content.addView(block);

        CompatChecker.FeatureStatus st = compat.get(CompatChecker.CAT_HEADLINE);
        addNoteCard(content, "Requirements",
                (st != null ? st.detail + "\n\n" : "")
                        + "1. Tick System UI (com.android.systemui) in LSPosed or Vector scope.\n"
                        + "2. Tap Apply & restart to reload System UI once.\n"
                        + "3. Check Good Lock > QuickStar so ongoing status chips are not hidden.");
    }

    // ==================== DETAIL: DEVICE IDENTITY ====================
    private void renderIdentityDetail() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Device Identity & Version", () -> openPage(Page.HOME)));

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(block, this, tokens,
                "Spoof model as Galaxy S27 Ultra",
                "Opt-in, off by default. Automatically skipped inside Samsung Camera.",
                prefs.getBoolean(Config.K_MODEL_ON, Config.D_MODEL_ON),
                (btn, checked) -> { prefs.edit().putBoolean(Config.K_MODEL_ON, checked).commit(); onAutoSaved(); });
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(14), dp(20), dp(18));

        addFieldLabel(form, "Model (SM-S958B = Galaxy S27 Ultra)");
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
                toast("Device codename must be lowercase letters, numbers, and _ only.");
                return;
            }
            String prod = etProd.getText().toString().trim();
            if (!prod.isEmpty() && !Config.validDevice(prod)) {
                toast("Product name must be lowercase letters, numbers, and _ only.");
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
                "Model spoofing can cause Samsung Account, Galaxy Store, Wearable, Pay, or warranty checks to misbehave. Keep it limited to test apps or Good Lock.");
    }

    // ==================== WRENCH: TOOLS & DIAGNOSTICS ====================
    private void renderToolsPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Tools & Diagnostics", () -> openPage(Page.HOME)));
        final String ver = installedVersionName();

        LinearLayout block = OneUiStyle.focusBlock(this, tokens);
        block.addView(OneUiStyle.actionRow(this, tokens,
                "Built-in Spoof Check",
                "Verify One UI 10, SEP 190000, AI 20271, and identity inside :spoofcheck",
                "Verify", tokens.accentText, tokens.pillActive,
                v -> startActivity(new Intent(this, SpoofTestActivity.class))));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Apply & restart scoped apps now",
                "Force-stops enabled scoped apps and restarts System UI if Headline is on",
                "Root", tokens.green, tokens.greenSoft,
                v -> {
                    RestartHelper.RestartPlan plan = RestartHelper.computePlan(null, readSnapshot());
                    if (!plan.hasActions()) toast("No scoped apps or System UI toggles are enabled.");
                    else promptRestart(plan);
                }));
        block.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        block.addView(OneUiStyle.actionRow(this, tokens,
                "Collect bug & APK report",
                "Inspect installed Samsung APK versions and sanitized logs before sharing",
                null, 0, 0,
                v -> runBugReport(ver)));
        content.addView(block);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Logging"));
        LinearLayout logBlock = OneUiStyle.focusBlock(this, tokens);
        OneUiStyle.switchRow(logBlock, this, tokens,
                "Verbose hook log",
                "Logs first 5 spoofed reads per value (adb logcat -s OneUI10Spoof)",
                prefs.getBoolean(Config.K_VERBOSE, Config.D_VERBOSE),
                (btn, checked) -> {
                    prefs.edit().putBoolean(Config.K_VERBOSE, checked).commit();
                    if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.SAVE);
                });
        content.addView(logBlock);

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Phone & One UI Compatibility"));
        renderCompatibilityCard(content);
    }

    // ==================== GEAR: SETTINGS & UPDATES ====================
    private void renderAppSettingsPage() {
        LinearLayout content = beginScrollablePage(
                OneUiStyle.detailTopBar(this, tokens, "Settings & Updates", () -> openPage(Page.HOME)));
        final String ver = installedVersionName();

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
                isModuleActive() ? "Module active in this process" : "Enable Features Unlocker in LSPosed or Vector",
                isModuleActive() ? "Active" : "Not hooked", isModuleActive());
        statusBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        addPrereqRow(statusBlock, "Settings sharing",
                worldReadable ? "Hooked apps can read your saved toggles" : "Blocked until enabled in LSPosed or Vector",
                worldReadable ? "OK" : "Unavailable", worldReadable);
        content.addView(statusBlock);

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

        content.addView(OneUiStyle.sectionHeader(this, tokens, "Reset"));
        LinearLayout resetBlock = OneUiStyle.focusBlock(this, tokens);
        resetBlock.addView(OneUiStyle.actionRow(this, tokens,
                "Reset to safe defaults",
                "Restores default switches (Camera and Object Eraser off)",
                "Reset", tokens.red, tokens.redSoft,
                v -> new AlertDialog.Builder(this)
                        .setTitle("Reset to safe defaults?")
                        .setMessage("This resets all Features Unlocker spoof switches and presets to safe defaults.")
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

    // ==================== SHARED HELPERS ====================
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

    private int countEnabledPresets() {
        int n = 0;
        for (String id : Config.PRESETS.keySet()) {
            if (isPresetOn(id)) n++;
        }
        return n;
    }

    private RestartHelper.PrefsSnapshot readSnapshot() {
        Map<String, Boolean> presetMap = new LinkedHashMap<>();
        for (Map.Entry<String, Boolean> e : Config.PRESET_DEFAULTS.entrySet()) {
            presetMap.put(e.getKey(), prefs.getBoolean(Config.K_PRESET_PREFIX + e.getKey(), Boolean.TRUE.equals(e.getValue())));
        }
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
                presetMap,
                prefs.getBoolean(Config.K_OBJECT_ERASER, Config.D_OBJECT_ERASER),
                prefs.getBoolean(Config.K_AI_ASSIST_SUITE, Config.D_AI_ASSIST_SUITE)
        );
    }

    private void promptRestart(final RestartHelper.RestartPlan plan) {
        new AlertDialog.Builder(this)
                .setTitle("Restart to apply changes?")
                .setMessage(plan.describeForUser()
                        + "\n\nGrant root (KernelSU / Magisk) if prompted. Apply these resets automatically now?")
                .setPositiveButton("Yes, restart now", (d, w) -> {
                    toast("Applying resets...");
                    new Thread(() -> {
                        final RestartHelper.ExecResult res = RestartHelper.executeWithRoot(plan);
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            if (res.rootAvailable) {
                                hideApplyBar(true);
                                if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
                                toast(res.message);
                            } else {
                                new AlertDialog.Builder(this)
                                        .setTitle("Root permission needed")
                                        .setMessage(res.message)
                                        .setPositiveButton("OK", null)
                                        .show();
                            }
                        });
                    }, "auto-restart").start();
                })
                .setNegativeButton("No, later", (d, w) ->
                        toast("Saved. Force-stop ticked apps (and restart System UI if changed) to apply."))
                .show();
    }

    private long installedVersionCode() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null) return pi.getLongVersionCode();
        } catch (Throwable ignored) {}
        return 22L;
    }

    private String installedVersionName() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (pi != null && pi.versionName != null && !pi.versionName.trim().isEmpty()) {
                return pi.versionName.trim();
            }
        } catch (Throwable ignored) {}
        return "2.20";
    }

    private void runBugReport(final String installedVer) {
        toast("Collecting diagnostic and APK report...");
        final long code = installedVersionCode();
        new Thread(() -> {
            final String report = BugReportCollector.collect(
                    getApplicationContext(), installedVer, code, worldReadable, isModuleActive(), prefs);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                ScrollView sv = new ScrollView(this);
                TextView tv = new TextView(this);
                tv.setText(report);
                tv.setTextSize(12);
                tv.setTypeface(Typeface.MONOSPACE);
                tv.setTextIsSelectable(true);
                tv.setPadding(dp(16), dp(12), dp(16), dp(12));
                sv.addView(tv);
                new AlertDialog.Builder(this)
                        .setTitle("Bug & APK Report (review before sharing)")
                        .setView(sv)
                        .setPositiveButton("Copy", (d, w) -> {
                            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                            if (cm != null) {
                                cm.setPrimaryClip(ClipData.newPlainText("Features Unlocker Report", report));
                                toast("Report copied to clipboard");
                            }
                        })
                        .setNeutralButton("Share...", (d, w) -> {
                            Intent send = new Intent(Intent.ACTION_SEND);
                            send.setType("text/plain");
                            send.putExtra(Intent.EXTRA_SUBJECT, "Features Unlocker v" + installedVer + " diagnostic report");
                            send.putExtra(Intent.EXTRA_TEXT, report);
                            startActivity(Intent.createChooser(send, "Share diagnostic report"));
                        })
                        .setNegativeButton("GitHub Issue", (d, w) -> {
                            String issueTitle = "Report: " + Build.MODEL + " (v" + installedVer + ")";
                            openUrl(BugReportCollector.buildGitHubIssueUrl(issueTitle, report));
                        })
                        .show();
            });
        }, "bug-report-collect").start();
    }

    private void runUpdateCheck(final String installedVer) {
        updateChecking = true;
        updateStatusText = "Checking GitHub Releases...";
        renderPage();
        new Thread(() -> {
            final UpdateChecker.CheckResult res = UpdateChecker.fetchLatestRelease();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                updateChecking = false;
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
                if (aiGlow != null) aiGlow.pulse(AiEdgeGlowOverlay.PulseKind.APPLY);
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
        }, "ota-update-check").start();
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Throwable t) {
            toast("Could not open browser");
        }
    }

    private static int parse(String s) {
        try { return Integer.parseInt(s.trim()); } catch (Throwable t) { return -1; }
    }

    private int dp(int v) { return OneUiStyle.dp(this, v); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
