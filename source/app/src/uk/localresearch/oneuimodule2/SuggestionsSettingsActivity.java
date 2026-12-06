package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Samsung One UI 9 styled settings screen for local on-device Proactive Smart Replies.
 * Uses the extracted One UI 9.5 sparkle animation and ScreenRig aurora border while Gemma runs.
 */
public final class SuggestionsSettingsActivity extends Activity {

    private static final int REQ_MODEL = 42;
    private static final int REQ_POST = 43;

    private SharedPreferences prefs;
    private OneUiStyle.Tokens tokens;
    private Switch enabled, quiet, onlyCharging;
    private EditText quietStart, quietEnd, maxPerHour, debounceSec;
    private TextView accessNote, modelStatus, progressNote, hookNote, circuitNote;
    private LinearLayout backendWrap, circuitBox;
    private ProgressBar progress;
    private AuroraBorderLayout gemmaAurora;
    private AiEdgeGlowOverlay aiGlow;
    private LinearLayout appList;
    private final List<Switch> appSwitches = new ArrayList<>();
    private final ExecutorService bgExec = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "suggestions-ui-bg");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean isBusy = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = SuggestionsConfig.prefs(this);
        tokens = OneUiStyle.tokens(this);
        OneUiStyle.applyEdgeToEdge(this, tokens);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(tokens.canvas);
        root.setForceDarkAllowed(false);

        root.addView(OneUiStyle.detailTopBar(this, tokens, "Proactive Smart Replies", this::finish));

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setClipToPadding(false);
        final LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setClipToPadding(false);
        content.setPadding(dp(14), dp(6), dp(14), dp(44));
        sv.addView(content, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            root.setPadding(bars.left, bars.top, bars.right, 0);
            sv.setPadding(0, 0, 0, dp(36) + bars.bottom);
            content.setPadding(dp(14), dp(6), dp(14), dp(12));
            return insets;
        });

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(tokens.canvas);
        frame.setForceDarkAllowed(false);
        frame.addView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        aiGlow = new AiEdgeGlowOverlay(this, tokens.dark);
        frame.addView(aiGlow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(frame);
        frame.post(() -> {
            if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.OPEN, isEdgeGlowEnabled());
        });

        // Master switch block
        LinearLayout master = OneUiStyle.focusBlock(this, tokens);
        enabled = OneUiStyle.switchRow(master, this, tokens,
                "Enable proactive suggestions",
                "Local on-device reply and action chips. Does not change One UI spoofing.",
                prefs.getBoolean(SuggestionsConfig.K_ENABLED, SuggestionsConfig.D_ENABLED),
                (btn, checked) -> {
                    prefs.edit().putBoolean(SuggestionsConfig.K_ENABLED, checked).commit();
                    if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
                    if (checked && !hasListenerAccess()) {
                        toast("Turned on. Grant notification access below to start receiving suggestions.");
                    }
                });
        master.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        OneUiStyle.switchRow(master, this, tokens,
                "Show replies inside the notification (System UI hook)",
                "Off by default: uses safe standalone suggestion cards with zero System UI hooks (prevents System UI, screenshot, and keyboard freezes). Turn on only for inline Galaxy AI pills inside notifications.",
                SysUiBridge.inlineEnabled(this),
                (btn, checked) -> {
                    SuggestionsConfig.setInlineRepliesPref(this, checked);
                    if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
                    if (hookNote != null) hookNote.setText(SysUiBridge.statusText());
                    if (checked) {
                        toast("Inline replies enabled. Tick System UI in Vector or LSPosed and restart System UI once.");
                        runBg(() -> {
                            SysUiBridge.push(getApplicationContext(), null, SysUiPayload.STATE_PING, null, 1500);
                            runOnUiThread(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (hookNote != null) hookNote.setText(SysUiBridge.statusText());
                            });
                        });
                    } else {
                        toast("Switched to safe standalone cards (zero System UI hooks).");
                    }
                });
        content.addView(master);

        // Notification access block
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Notification access"));
        LinearLayout accessBlock = OneUiStyle.focusBlock(this, tokens);
        LinearLayout accPad = new LinearLayout(this);
        accPad.setOrientation(LinearLayout.VERTICAL);
        accPad.setPadding(dp(20), dp(14), dp(20), dp(16));

        accessNote = new TextView(this);
        accessNote.setText(accessLabel());
        accessNote.setTextSize(13.5f);
        accessNote.setTextColor(hasListenerAccess() ? tokens.green : tokens.orange);
        accPad.addView(accessNote);

        TextView grant = OneUiStyle.stadiumButton(this, tokens, "Open notification access settings", true, v -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Throwable t) {
                toast("Could not open notification access settings");
            }
        });
        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        glp.topMargin = dp(12);
        accPad.addView(grant, glp);

        if (Build.VERSION.SDK_INT >= 33) {
            TextView post = OneUiStyle.stadiumButton(this, tokens, "Allow suggestion notifications", false, v ->
                    requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST));
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            plp.topMargin = dp(8);
            accPad.addView(post, plp);
        }
        accessBlock.addView(accPad);
        content.addView(accessBlock);

        // Gemma 4 model block with One UI 9.5 sparkle & ScreenRig aurora border
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Gemma 4 on-device model"));
        gemmaAurora = new AuroraBorderLayout(this, 26f, 2f);
        LinearLayout.LayoutParams aLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        aLp.bottomMargin = dp(14);

        LinearLayout gemmaBlock = OneUiStyle.focusBlock(this, tokens);
        LinearLayout.LayoutParams innerLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        innerLp.bottomMargin = 0;
        gemmaBlock.setLayoutParams(innerLp);
        gemmaBlock.setPadding(dp(20), dp(16), dp(20), dp(18));

        LinearLayout gemmaHead = new LinearLayout(this);
        gemmaHead.setOrientation(LinearLayout.HORIZONTAL);
        gemmaHead.setGravity(Gravity.CENTER_VERTICAL);
        OneUiSparkleView sparkle = new OneUiSparkleView(this, OneUiSparkleView.Mode.FULL_COLOR);
        LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        spLp.setMarginEnd(dp(12));
        gemmaHead.addView(sparkle, spLp);

        LinearLayout ghText = new LinearLayout(this);
        ghText.setOrientation(LinearLayout.VERTICAL);
        TextView ghTitle = new TextView(this);
        ghTitle.setText("Gemma 4 E2B (LiteRT-LM)");
        ghTitle.setTextSize(16f);
        ghTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        ghTitle.setTextColor(tokens.textPrimary);
        ghText.addView(ghTitle);

        modelStatus = new TextView(this);
        modelStatus.setText(GemmaRuntime.status(this));
        modelStatus.setTextSize(12.5f);
        modelStatus.setTextColor(tokens.textSecondary);
        ghText.addView(modelStatus);
        gemmaHead.addView(ghText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        gemmaBlock.addView(gemmaHead);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prLp.topMargin = dp(10);
        gemmaBlock.addView(progress, prLp);

        progressNote = new TextView(this);
        progressNote.setTextSize(12.5f);
        progressNote.setTextColor(tokens.accentText);
        progressNote.setVisibility(View.GONE);
        progressNote.setPadding(0, dp(4), 0, 0);
        gemmaBlock.addView(progressNote);

        LinearLayout btnRow1 = new LinearLayout(this);
        btnRow1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r1Lp.topMargin = dp(14);
        TextView pick = OneUiStyle.stadiumButton(this, tokens, "Import .litertlm", true, v -> pickModel());
        LinearLayout.LayoutParams halfL = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        halfL.setMarginEnd(dp(6));
        btnRow1.addView(pick, halfL);

        TextView dl = OneUiStyle.stadiumButton(this, tokens, "Download model", false, v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Config.URL_GEMMA_MODEL)));
            } catch (Throwable t) {
                toast("Could not open browser");
            }
        });
        LinearLayout.LayoutParams halfR = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        halfR.setMarginStart(dp(6));
        btnRow1.addView(dl, halfR);
        gemmaBlock.addView(btnRow1, r1Lp);

        final TextView testOut = new TextView(this);
        testOut.setTextSize(12f);
        testOut.setTextColor(tokens.textBody);
        testOut.setTextIsSelectable(true);
        testOut.setTypeface(Typeface.MONOSPACE);
        testOut.setPadding(0, dp(8), 0, 0);
        testOut.setVisibility(View.GONE);

        LinearLayout btnRow2 = new LinearLayout(this);
        btnRow2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(8);

        final TextView testBtn = OneUiStyle.stadiumButton(this, tokens, "Test Gemma", false, null);
        testBtn.setOnClickListener(v -> {
            OneUiHaptics.play(v, OneUiHaptics.Effect.TAP);
            if (!isBusy.compareAndSet(false, true)) {
                OneUiHaptics.play(v, OneUiHaptics.Effect.REJECT);
                toast("A model task is already running. Please wait a moment.");
                return;
            }
            testBtn.setEnabled(false);
            gemmaAurora.setAuroraActive(true);
            testOut.setVisibility(View.VISIBLE);
            testOut.setText("Loading Gemma and running one sample prompt (first load can take 10 to 60 seconds)...");
            final Handler h = new Handler(Looper.getMainLooper());
            try {
                bgExec.execute(() -> {
                    String r;
                    try {
                        r = GemmaRuntime.test(getApplicationContext());
                    } catch (Throwable t) {
                        r = "Test crashed: " + t;
                    } finally {
                        isBusy.set(false);
                    }
                    final String res = r;
                    h.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        testOut.setText(res);
                        modelStatus.setText(GemmaRuntime.status(this));
                        refreshCircuitBanner();
                        testBtn.setEnabled(true);
                        gemmaAurora.setAuroraActive(false);
                        boolean failed = res != null && (res.startsWith("Test crashed:") || res.contains("NOT ready") || res.contains("Run failed"));
                        OneUiHaptics.play(testBtn, failed ? OneUiHaptics.Effect.REJECT : OneUiHaptics.Effect.CONFIRM);
                        if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.APPLY, isEdgeGlowEnabled());
                    });
                });
            } catch (Throwable rejected) {
                isBusy.set(false);
                testBtn.setEnabled(true);
                gemmaAurora.setAuroraActive(false);
            }
        });
        btnRow2.addView(testBtn, halfL);

        TextView freeBtn = OneUiStyle.stadiumButton(this, tokens, "Unload RAM", false, v -> {
            GemmaRuntime.release();
            modelStatus.setText(GemmaRuntime.status(this));
            toast("Gemma unloaded");
        });
        btnRow2.addView(freeBtn, halfR);
        gemmaBlock.addView(btnRow2, r2Lp);

        TextView delBtn = OneUiStyle.stadiumButton(this, tokens, "Remove imported model", false, v -> {
            ModelStore.clear(this);
            modelStatus.setText(GemmaRuntime.status(this));
            toast("Model removed");
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = dp(8);
        gemmaBlock.addView(delBtn, dlp);
        gemmaBlock.addView(testOut);

        // Gemma backend selector chips (Auto / CPU Safe Mode / GPU)
        TextView backendLabel = new TextView(this);
        backendLabel.setText("Gemma hardware mode");
        backendLabel.setTextSize(13f);
        backendLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        backendLabel.setTextColor(tokens.textSecondary);
        backendLabel.setPadding(0, dp(14), 0, dp(6));
        gemmaBlock.addView(backendLabel);

        backendWrap = new LinearLayout(this);
        backendWrap.setOrientation(LinearLayout.VERTICAL);
        gemmaBlock.addView(backendWrap);
        renderBackendChips();

        // Circuit-breaker safety pause notice (shown only when tripped)
        circuitBox = new LinearLayout(this);
        circuitBox.setOrientation(LinearLayout.VERTICAL);
        circuitBox.setBackground(OneUiStyle.roundedBg(this, tokens.orangeSoft, 18));
        circuitBox.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = dp(12);

        circuitNote = new TextView(this);
        circuitNote.setTextSize(12.5f);
        circuitNote.setTextColor(tokens.orange);
        circuitBox.addView(circuitNote);

        TextView resetPauseBtn = OneUiStyle.stadiumButton(this, tokens, "Reset safety pause", false, v -> {
            GemmaRuntime.resetCircuitBreaker();
            refreshCircuitBanner();
            modelStatus.setText(GemmaRuntime.status(this));
            if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
            toast("Safety pause cleared.");
        });
        LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rpLp.topMargin = dp(8);
        circuitBox.addView(resetPauseBtn, rpLp);
        gemmaBlock.addView(circuitBox, cbLp);
        refreshCircuitBanner();

        TextView gemmaNote = new TextView(this);
        gemmaNote.setText("Use gemma-4-E2B-it.litertlm (~2.58 GB). Auto mode tries GPU and falls back to CPU safely. Unloads after 60s idle or low free RAM so System UI and keyboard stay smooth.");
        gemmaNote.setTextSize(12.5f);
        gemmaNote.setTextColor(tokens.textSecondary);
        gemmaNote.setPadding(0, dp(10), 0, 0);
        gemmaBlock.addView(gemmaNote);

        gemmaAurora.addView(gemmaBlock);
        content.addView(gemmaAurora, aLp);

        // Allowed apps block
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Apps that may share notifications"));
        LinearLayout appsBlock = OneUiStyle.focusBlock(this, tokens);
        appList = new LinearLayout(this);
        appList.setOrientation(LinearLayout.VERTICAL);
        appsBlock.addView(appList);
        fillAppList();
        content.addView(appsBlock);

        // Quiet hours and limits block
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Quiet hours & limits"));
        LinearLayout limBlock = OneUiStyle.focusBlock(this, tokens);
        quiet = OneUiStyle.switchRow(limBlock, this, tokens,
                "Quiet hours", "Pause suggestions during selected times",
                prefs.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET),
                (btn, checked) -> {
                    prefs.edit().putBoolean(SuggestionsConfig.K_QUIET, checked).commit();
                    if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
                });
        limBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        onlyCharging = OneUiStyle.switchRow(limBlock, this, tokens,
                "Only suggest while charging", "Saves battery on older devices",
                prefs.getBoolean(SuggestionsConfig.K_ONLY_CHARGING, SuggestionsConfig.D_ONLY_CHARGING),
                (btn, checked) -> {
                    prefs.edit().putBoolean(SuggestionsConfig.K_ONLY_CHARGING, checked).commit();
                    if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
                });
        limBlock.addView(OneUiStyle.indentedDivider(this, tokens, 20));

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(12), dp(20), dp(18));

        addFieldLabel(form, "Quiet hours start (HH:MM)");
        quietStart = OneUiStyle.styledEditText(this, tokens,
                SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START)),
                "22:00", InputType.TYPE_CLASS_TEXT);
        form.addView(quietStart);

        addFieldLabel(form, "Quiet hours end (HH:MM)");
        quietEnd = OneUiStyle.styledEditText(this, tokens,
                SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)),
                "07:00", InputType.TYPE_CLASS_TEXT);
        form.addView(quietEnd);

        addFieldLabel(form, "Maximum suggestions per hour");
        maxPerHour = OneUiStyle.styledEditText(this, tokens,
                String.valueOf(prefs.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR)),
                "6", InputType.TYPE_CLASS_NUMBER);
        form.addView(maxPerHour);

        addFieldLabel(form, "Ignore repeats from same app (seconds)");
        debounceSec = OneUiStyle.styledEditText(this, tokens,
                String.valueOf(prefs.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC)),
                "300", InputType.TYPE_CLASS_NUMBER);
        form.addView(debounceSec);

        TextView saveBtn = OneUiStyle.stadiumButton(this, tokens, "Save limits & app list", true, v -> save());
        LinearLayout.LayoutParams svLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        svLp.topMargin = dp(14);
        form.addView(saveBtn, svLp);
        limBlock.addView(form);
        content.addView(limBlock);

        // Privacy & System UI bridge block
        content.addView(OneUiStyle.sectionHeader(this, tokens, "Privacy & System UI bridge"));
        LinearLayout privBlock = OneUiStyle.focusBlock(this, tokens);
        privBlock.setPadding(dp(20), dp(16), dp(20), dp(16));
        hookNote = new TextView(this);
        hookNote.setText(SysUiBridge.statusText());
        hookNote.setTextSize(13.5f);
        hookNote.setTextColor(tokens.textPrimary);
        privBlock.addView(hookNote);
        if (SysUiBridge.inlineEnabled(this)) {
            runBg(() -> {
                SysUiBridge.push(getApplicationContext(), null, SysUiPayload.STATE_PING, null, 1500);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (hookNote != null) hookNote.setText(SysUiBridge.statusText());
                });
            });
        }

        TextView privText = new TextView(this);
        privText.setText("Notifications and Gemma 4 run 100% locally on this phone with zero analytics or accounts. Network access is used strictly if you tap Check for updates in Settings.\n\nRecent local suggestion cards: "
                + SuggestionLog.size(this) + " (auto-deleted after "
                + prefs.getInt(SuggestionsConfig.K_RETENTION_DAYS, SuggestionsConfig.D_RETENTION_DAYS) + " days).");
        privText.setTextSize(12.5f);
        privText.setTextColor(tokens.textSecondary);
        privText.setPadding(0, dp(8), 0, 0);
        privBlock.addView(privText);
        content.addView(privBlock);
    }

    @Override
    protected void onDestroy() {
        bgExec.shutdownNow();
        super.onDestroy();
    }

    private void runBg(Runnable r) {
        try {
            bgExec.execute(r);
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (accessNote != null) {
            accessNote.setText(accessLabel());
            accessNote.setTextColor(hasListenerAccess() ? tokens.green : tokens.orange);
        }
        if (modelStatus != null) {
            modelStatus.setText(GemmaRuntime.status(this));
        }
        refreshCircuitBanner();
        fillAppList();
    }

    private void renderBackendChips() {
        if (backendWrap == null) return;
        backendWrap.removeAllViews();
        String current = SuggestionsConfig.gemmaBackend(this);

        TextView autoChip = OneUiStyle.filterChip(this, tokens, "Auto (GPU \u2192 CPU fallback)",
                "auto".equals(current), v -> selectGemmaBackend("auto", "Auto (GPU -> CPU fallback)"));
        backendWrap.addView(autoChip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.topMargin = dp(8);

        TextView cpuChip = OneUiStyle.filterChip(this, tokens, "CPU Safe Mode",
                "cpu".equals(current), v -> selectGemmaBackend("cpu", "CPU Safe Mode"));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        cLp.setMarginEnd(dp(4));
        row2.addView(cpuChip, cLp);

        TextView gpuChip = OneUiStyle.filterChip(this, tokens, "GPU",
                "gpu".equals(current), v -> selectGemmaBackend("gpu", "GPU"));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        gLp.setMarginStart(dp(4));
        row2.addView(gpuChip, gLp);

        backendWrap.addView(row2, r2Lp);
    }

    private void selectGemmaBackend(String mode, String label) {
        SuggestionsConfig.setGemmaBackend(this, mode);
        renderBackendChips();
        if (modelStatus != null) modelStatus.setText(GemmaRuntime.status(this));
        refreshCircuitBanner();
        if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
        toast("Gemma hardware mode set to " + label + ".");
    }

    private void refreshCircuitBanner() {
        if (circuitBox == null || circuitNote == null) return;
        if (GemmaRuntime.isCircuitOpen()) {
            long secs = GemmaRuntime.circuitCooldownSec();
            long mins = Math.max(1L, (secs + 59L) / 60L);
            circuitNote.setText("Safety pause active (" + mins + " min left): Gemma timed out or errored twice, so instant rules are running instead to keep your phone smooth.");
            circuitBox.setVisibility(View.VISIBLE);
        } else {
            circuitBox.setVisibility(View.GONE);
        }
    }

    private void fillAppList() {
        if (appList == null) return;
        appList.removeAllViews();
        appSwitches.clear();
        Set<String> allow = SuggestionsConfig.allowlist(this);
        Set<String> pkgs = SuggestionsConfig.seenApps(this);
        pkgs.addAll(allow);
        if (pkgs.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No apps yet. Grant notification access, then use your phone as normal. Messaging apps will appear here.");
            empty.setTextSize(13f);
            empty.setTextColor(tokens.textSecondary);
            empty.setPadding(dp(20), dp(16), dp(20), dp(16));
            appList.addView(empty);
            return;
        }
        PackageManager pm = getPackageManager();
        List<String[]> rows = new ArrayList<>();
        for (String pkg : pkgs) {
            String label = pkg;
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                CharSequence cs = pm.getApplicationLabel(ai);
                if (cs != null && cs.length() > 0) label = cs.toString();
            } catch (Throwable ignored) {}
            rows.add(new String[]{label, pkg});
        }
        Collections.sort(rows, (a, b) -> a[0].compareToIgnoreCase(b[0]));
        for (int i = 0; i < rows.size(); i++) {
            String[] row = rows.get(i);
            Switch s = OneUiStyle.switchRow(appList, this, tokens,
                    row[0], row[1], allow.contains(row[1]),
                    (btn, checked) -> saveAllowlistImmediate());
            s.setTag(row[1]);
            appSwitches.add(s);
            if (i < rows.size() - 1) appList.addView(OneUiStyle.indentedDivider(this, tokens, 20));
        }
    }

    private void saveAllowlistImmediate() {
        Set<String> allow = new HashSet<>();
        for (Switch s : appSwitches) {
            if (s.isChecked() && s.getTag() instanceof String) allow.add((String) s.getTag());
        }
        prefs.edit().putStringSet(SuggestionsConfig.K_ALLOWLIST, allow).commit();
        if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
    }

    private void save() {
        int start = SuggestionsConfig.parseHhMm(quietStart.getText().toString(), SuggestionsConfig.D_QUIET_START);
        int end = SuggestionsConfig.parseHhMm(quietEnd.getText().toString(), SuggestionsConfig.D_QUIET_END);
        int max = parsePositive(maxPerHour.getText().toString(), SuggestionsConfig.D_MAX_PER_HOUR);
        int deb = parsePositive(debounceSec.getText().toString(), SuggestionsConfig.D_DEBOUNCE_SEC);
        Set<String> allow = new HashSet<>();
        for (Switch s : appSwitches) {
            if (s.isChecked() && s.getTag() instanceof String) allow.add((String) s.getTag());
        }
        boolean on = enabled.isChecked();
        prefs.edit()
                .putBoolean(SuggestionsConfig.K_ENABLED, on)
                .putBoolean(SuggestionsConfig.K_QUIET, quiet.isChecked())
                .putInt(SuggestionsConfig.K_QUIET_START, start)
                .putInt(SuggestionsConfig.K_QUIET_END, end)
                .putInt(SuggestionsConfig.K_MAX_PER_HOUR, max)
                .putInt(SuggestionsConfig.K_DEBOUNCE_SEC, deb)
                .putBoolean(SuggestionsConfig.K_ONLY_CHARGING, onlyCharging.isChecked())
                .putStringSet(SuggestionsConfig.K_ALLOWLIST, allow)
                .commit();
        if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.SAVE, isEdgeGlowEnabled());
        if (on && !hasListenerAccess()) {
            toast("Saved, but notification access is still off.");
        } else if (on && allow.isEmpty()) {
            toast("Saved. Enable at least one app for suggestions to appear.");
        } else {
            toast("Saved.");
        }
    }

    private void pickModel() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/octet-stream", "*/*"});
        try {
            startActivityForResult(i, REQ_MODEL);
        } catch (Throwable t) {
            toast("Could not open the file picker");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_MODEL || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        if (!isBusy.compareAndSet(false, true)) {
            toast("A model task is already running. Please wait a moment.");
            return;
        }
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {}
        gemmaAurora.setAuroraActive(true);
        progress.setVisibility(View.VISIBLE);
        progress.setProgress(0);
        progressNote.setVisibility(View.VISIBLE);
        progressNote.setText("Copying model into app storage...");
        final Handler main = new Handler(Looper.getMainLooper());
        try {
            bgExec.execute(() -> {
                try {
                    ModelStore.importUri(getApplicationContext(), uri, new ModelStore.Progress() {
                        @Override public void onProgress(long copied, long total) {
                            main.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                if (total > 0) {
                                    int pct = (int) Math.min(100, (copied * 100) / total);
                                    progress.setIndeterminate(false);
                                    progress.setProgress(pct);
                                    progressNote.setText("Copying " + GemmaRuntime.formatSize(copied)
                                            + " of " + GemmaRuntime.formatSize(total) + " (" + pct + "%)");
                                } else {
                                    progress.setIndeterminate(true);
                                    progressNote.setText("Copying " + GemmaRuntime.formatSize(copied) + "...");
                                }
                            });
                        }
                        @Override public void onDone(File file) {
                            main.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                gemmaAurora.setAuroraActive(false);
                                progress.setIndeterminate(false);
                                progress.setProgress(100);
                                progressNote.setText("Saved " + file.getName() + " (" + GemmaRuntime.formatSize(file.length()) + ")");
                                modelStatus.setText(GemmaRuntime.status(SuggestionsSettingsActivity.this));
                                OneUiHaptics.play(SuggestionsSettingsActivity.this, OneUiHaptics.Effect.CONFIRM);
                                if (aiGlow != null) aiGlow.pulseIfEnabled(AiEdgeGlowOverlay.PulseKind.APPLY, isEdgeGlowEnabled());
                                toast("Model imported");
                            });
                        }
                        @Override public void onError(String message) {
                            main.post(() -> {
                                if (isFinishing() || isDestroyed()) return;
                                gemmaAurora.setAuroraActive(false);
                                progress.setVisibility(View.GONE);
                                progressNote.setText("Import failed: " + message);
                                OneUiHaptics.play(SuggestionsSettingsActivity.this, OneUiHaptics.Effect.REJECT);
                                toast("Import failed");
                            });
                        }
                    });
                } finally {
                    isBusy.set(false);
                }
            });
        } catch (Throwable rejected) {
            isBusy.set(false);
            gemmaAurora.setAuroraActive(false);
            progress.setVisibility(View.GONE);
        }
    }

    private boolean hasListenerAccess() {
        try {
            ComponentName cn = new ComponentName(this, SuggestionsListenerService.class);
            if (Build.VERSION.SDK_INT >= 27) {
                NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
                if (nm != null) return nm.isNotificationListenerAccessGranted(cn);
            }
            String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
            if (flat == null) return false;
            return flat.contains(cn.flattenToString()) || flat.contains(getPackageName());
        } catch (Throwable t) {
            return false;
        }
    }

    private String accessLabel() {
        return hasListenerAccess()
                ? "Notification access: granted"
                : "Notification access: not granted yet";
    }

    private void addFieldLabel(LinearLayout parent, String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTextColor(tokens.textSecondary);
        tv.setPadding(dp(4), dp(10), dp(4), dp(6));
        parent.addView(tv);
    }

    private static int parsePositive(String s, int fallback) {
        try {
            int v = Integer.parseInt(s.trim());
            return v < 0 ? fallback : v;
        } catch (Throwable t) {
            return fallback;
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

    private int dp(int v) { return OneUiStyle.dp(this, v); }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
}
