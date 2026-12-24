package uk.localresearch.oneuimodule2;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared presentation and state model for Smart Replies and Gemma 4 across both
 * Full (SuggestionsSettingsActivity / SuggestionsPrefsFragment) and Play
 * (PlaySmartRepliesTabFragment) editions.
 */
final class SmartRepliesUiModel {
    private SmartRepliesUiModel() {}

    static final class GemmaCardInfo {
        final String displayName;
        final String badgeText;
        final DiagState badgeState;
        final String sizeLocalityLine;
        final String engineStateLine;
        final boolean hasUsableModel;
        final String primaryActionLabel;
        final List<String[]> detailRows;

        GemmaCardInfo(String displayName, String badgeText, DiagState badgeState,
                      String sizeLocalityLine, String engineStateLine,
                      boolean hasUsableModel, String primaryActionLabel,
                      List<String[]> detailRows) {
            this.displayName = displayName;
            this.badgeText = badgeText;
            this.badgeState = badgeState;
            this.sizeLocalityLine = sizeLocalityLine;
            this.engineStateLine = engineStateLine;
            this.hasUsableModel = hasUsableModel;
            this.primaryActionLabel = primaryActionLabel;
            this.detailRows = detailRows;
        }
    }

    /**
     * Subtitle for Smart Replies header. Uses privacy-oriented local-processing wording
     * because Smart Replies runs strictly on-device (deterministic rules + optional local Gemma 4).
     */
    static String headerSubtitle(Context ctx, boolean enabled, boolean hasListenerAccess) {
        if (!enabled) {
            return ctx.getString(R.string.sub_smart_replies_local);
        }
        if (!hasListenerAccess) {
            return "Notification access needed";
        }
        boolean gptActive = ChatGptAuthStore.isFallbackActive(ctx);
        boolean geminiActive = GeminiAuthStore.isFallbackActive(ctx);
        if (GemmaRuntime.isCircuitOpen()) {
            if (geminiActive) return "Gemini fallback · Gemma paused";
            return gptActive ? "ChatGPT fallback · Gemma paused" : "On-device rules · Gemma paused";
        }
        if (GemmaRuntime.usable(ctx)) {
            if (geminiActive && gptActive) return "Gemma 4 first · Gemini and ChatGPT ready";
            if (geminiActive) return "Gemma 4 first · Gemini fallback ready";
            return gptActive ? "Gemma 4 first · ChatGPT fallback ready" : "On-device · Gemma 4 ready";
        }
        if (geminiActive) {
            return "Gemini fallback · " + GeminiAuthStore.getModel(ctx);
        }
        if (gptActive) {
            return "ChatGPT fallback · " + ChatGptAuthStore.getModel(ctx);
        }
        return "On-device · Instant rules";
    }

    static String backendShortLabel(String mode) {
        if ("cpu".equals(mode)) return "CPU safe mode";
        if ("gpu".equals(mode)) return "GPU";
        return "Auto (GPU with CPU fallback)";
    }

    static String gemmaCompactSummary(Context ctx) {
        File model = GemmaRuntime.pickModel(ctx);
        if (GemmaRuntime.isCircuitOpen()) {
            long mins = Math.max(1L, (GemmaRuntime.circuitCooldownSec() + 59L) / 60L);
            return "Safety pause (" + mins + " min left) · Using instant rules";
        }
        if (model != null) {
            return GemmaRuntime.formatSize(model.length()) + " · On-device";
        }
        return "Not installed · Instant rules active";
    }

    static GemmaCardInfo inspectGemma(Context ctx) {
        File current = ModelStore.current(ctx);
        File usableModel = GemmaRuntime.pickModel(ctx);
        boolean libPresent = GemmaRuntime.libraryPresent();
        boolean circuitOpen = GemmaRuntime.isCircuitOpen();
        boolean loaded = GemmaRuntime.isEngineLoaded();
        boolean loading = GemmaRuntime.isInitInFlight();
        String activeBackend = GemmaRuntime.activeBackend();
        long initMs = GemmaRuntime.lastInitDurationMs();
        String lastErr = GemmaRuntime.lastErrorMessage();
        String backendPref = SuggestionsConfig.gemmaBackend(ctx);

        String displayName = ctx.getString(R.string.gemma_title_clean);
        if (usableModel != null) {
            String lower = usableModel.getName().toLowerCase(Locale.ROOT);
            if (!lower.contains("e2b")) {
                displayName = "Gemma 4 (custom)";
            }
        }

        boolean oversizedOnly = current != null && current.length() > GemmaRuntime.MAX_MODEL_BYTES && usableModel == null;
        String badgeText;
        DiagState badgeState;
        if (!libPresent) {
            badgeText = ctx.getString(R.string.diag_state_unavailable);
            badgeState = DiagState.UNSUPPORTED;
        } else if (circuitOpen) {
            badgeText = ctx.getString(R.string.gemma_badge_paused);
            badgeState = DiagState.WARNING;
        } else if (oversizedOnly) {
            badgeText = "Too large";
            badgeState = DiagState.WARNING;
        } else if (usableModel != null) {
            badgeText = ctx.getString(R.string.gemma_badge_installed);
            badgeState = DiagState.PASSED;
        } else {
            badgeText = ctx.getString(R.string.gemma_badge_missing);
            badgeState = DiagState.UNKNOWN;
        }

        String sizeLocalityLine;
        if (usableModel != null) {
            sizeLocalityLine = GemmaRuntime.formatSize(usableModel.length()) + " · On-device";
        } else if (oversizedOnly) {
            sizeLocalityLine = GemmaRuntime.formatSize(current.length()) + " · Exceeds 5 GB device limit";
        } else {
            sizeLocalityLine = "No model imported · Instant rules active";
        }

        String engineStateLine;
        if (!libPresent) {
            engineStateLine = "LiteRT-LM runtime unavailable in this build";
        } else if (circuitOpen) {
            long mins = Math.max(1L, (GemmaRuntime.circuitCooldownSec() + 59L) / 60L);
            engineStateLine = "Safety pause active · " + mins + " min left";
        } else if (loading) {
            engineStateLine = "Loading engine...";
        } else if (loaded) {
            engineStateLine = "Engine loaded (" + activeBackend + ")";
        } else if (usableModel != null) {
            engineStateLine = "Engine idle";
        } else {
            engineStateLine = "Import gemma-4-E2B-it.litertlm to enable";
        }

        boolean canTest = libPresent && usableModel != null && !circuitOpen;
        String actionLabel = usableModel != null
                ? ctx.getString(R.string.gemma_action_test)
                : ctx.getString(R.string.gemma_action_import);

        List<String[]> details = new ArrayList<>();
        details.add(new String[]{"Model file", usableModel != null ? usableModel.getName()
                : (current != null ? current.getName() + " (exceeds limit)" : "Not imported")});
        details.add(new String[]{"File size", usableModel != null ? GemmaRuntime.formatSize(usableModel.length())
                : (current != null ? GemmaRuntime.formatSize(current.length()) : "—")});
        details.add(new String[]{"Runtime", libPresent
                ? "LiteRT-LM " + GemmaRuntime.LITERTLM_VERSION + " (on-device)"
                : "Unavailable"});
        details.add(new String[]{"Hardware mode", backendShortLabel(backendPref)});
        details.add(new String[]{"Engine state", loaded
                ? ("Loaded on " + activeBackend + " (" + initMs + " ms)")
                : (loading ? "Loading" : "Idle (loads on demand)")});
        details.add(new String[]{"Memory guard", "Requires >= 2.2 GB free RAM"});
        details.add(new String[]{"Auto-unload", "60 seconds idle"});
        details.add(new String[]{"Safety pause", circuitOpen
                ? ("Active (" + GemmaRuntime.circuitCooldownSec() + " s remaining)")
                : "Clear (15 min cooldown after 2 failures)"});
        details.add(new String[]{"Network access", "None (100% local)"});
        if (lastErr != null && !lastErr.isEmpty()) {
            details.add(new String[]{"Last note", lastErr});
        }

        return new GemmaCardInfo(displayName, badgeText, badgeState,
                sizeLocalityLine, engineStateLine, canTest, actionLabel, details);
    }

    static String gatesCompactSummary(SharedPreferences prefs) {
        boolean quietOn = prefs.getBoolean(SuggestionsConfig.K_QUIET, SuggestionsConfig.D_QUIET);
        int maxHr = prefs.getInt(SuggestionsConfig.K_MAX_PER_HOUR, SuggestionsConfig.D_MAX_PER_HOUR);
        int debSec = prefs.getInt(SuggestionsConfig.K_DEBOUNCE_SEC, SuggestionsConfig.D_DEBOUNCE_SEC);
        boolean chargeOnly = prefs.getBoolean(SuggestionsConfig.K_ONLY_CHARGING, SuggestionsConfig.D_ONLY_CHARGING);
        String quietPart = quietOn
                ? ("Quiet " + SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_START, SuggestionsConfig.D_QUIET_START))
                        + "–" + SuggestionsConfig.formatMinutes(prefs.getInt(SuggestionsConfig.K_QUIET_END, SuggestionsConfig.D_QUIET_END)))
                : "Quiet hours off";
        return quietPart + " · Max " + maxHr + "/hr · " + debSec + "s debounce"
                + (chargeOnly ? " · Charging only" : "");
    }

    static String formatDetailsClipboard(GemmaCardInfo info) {
        StringBuilder sb = new StringBuilder("Gemma 4 Model Details\n");
        for (String[] row : info.detailRows) {
            sb.append(row[0]).append(": ").append(row[1]).append('\n');
        }
        return sb.toString().trim();
    }
}
