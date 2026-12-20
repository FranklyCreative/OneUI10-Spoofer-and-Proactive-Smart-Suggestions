package uk.localresearch.oneuimodule2;

import java.util.Locale;

/**
 * Pure-Java privacy-safe prompt builder and Gemini client for the Full-edition Setup Helper.
 * Never accepts or sends API keys, serial numbers, emails, logs, or personal media in prompts.
 */
final class SetupHelpClient {
    static final String DEFAULT_MODEL = "gemini-flash-latest";
    static final int MAX_QUESTION = 800;

    static final String[][] PRESETS = {
            {"Diagnose my current setup",
                    "Based on my current setup status, what steps should I do next?"},
            {"Gallery Shorts & Gen video",
                    "Why do Samsung Gallery Shorts or Gen video fail, and how do I use OneUi Pro\u2019s built-in options?"},
            {"Vector / LSPosed scope guide",
                    "Which apps should I enable in Vector or LSPosed for Galaxy AI without breaking banking apps?"},
            {"Fix Ask Bixby & AI Select",
                    "How do I get all 3 Ask Bixby checks passing and verify onboarding?"},
            {"Galaxy Labs conflicts",
                    "How should I avoid overlapping switches when Galaxy Labs is also installed?"}
    };

    private static final String SYSTEM_RULES =
            "You are the built-in setup assistant for OneUi Pro (an Xposed/LSPosed/Vector module for rooted Samsung Galaxy phones). "
            + "Reply with concise, accurate numbered steps tailored to the non-personal device status below. "
            + "Follow these strict safety rules:\n"
            + "- Never advise a KernelSU soft reboot (it can drop the home screen when Galaxy Labs Full folders is active); advise a full restart instead.\n"
            + "- If IncFS blocked is true, advise reinstalling with: adb install --no-incremental -r <apk>.\n"
            + "- Always warn to keep Gallery Zoom Enhancer OFF on One UI 9.5 beta (missing AI.zoom_enhancer column crash).\n"
            + "- Never advise enabling OneUi Pro on banking, payment, Settings, Galaxy Store, or Samsung Account apps.\n"
            + "- Clearly distinguish Samsung-server/Galaxy Premium features (Samsung Photo Assist Gen video, Samsung Shorts, Samsung My Collection) "
            + "from OneUi Pro\u2019s independent tools (offline Shorts MP4 export, Gemini Gen video/sequencing using the user\u2019s own paid-tier Gemini key, and HomeVideoService live wallpaper).\n"
            + "- Never ask the user to paste API keys, tokens, or personal files.";

    private SetupHelpClient() {}

    static String resolveModel(String configuredModel) {
        if (configuredModel == null) return DEFAULT_MODEL;
        String trimmed = configuredModel.trim();
        if (trimmed.isEmpty() || !trimmed.matches("[A-Za-z0-9._-]{1,128}")) return DEFAULT_MODEL;
        return trimmed;
    }

    private static String cleanField(String value, String fallback, int maxLen) {
        if (value == null) return fallback;
        String cleaned = value.replace('\r', ' ').replace('\n', ' ').trim();
        if (cleaned.isEmpty()) return fallback;
        if (cleaned.length() > maxLen) return cleaned.substring(0, maxLen);
        return cleaned;
    }

    static String buildContextSummary(String deviceModel, int sdkInt, String oneUiLabel,
                                      int romAiVersion, boolean hookActive, boolean prefsReadable,
                                      boolean incFsBlocked, boolean xmlPatched,
                                      boolean galaxyLabsInstalled, int pendingRestarts,
                                      int installedScopedApps) {
        String model = cleanField(deviceModel, "Unknown", 64);
        String oneUi = cleanField(oneUiLabel, "Unknown", 32);
        return String.format(Locale.US,
                "Device model: %s\n"
                        + "Android SDK: %d\n"
                        + "One UI: %s\n"
                        + "ROM AI version: %d\n"
                        + "Module hook active: %s\n"
                        + "Settings sharing readable: %s\n"
                        + "IncFS blocked: %s\n"
                        + "Live AI XML patched: %s\n"
                        + "Galaxy Labs installed: %s\n"
                        + "Pending app restarts: %d\n"
                        + "Installed matching scoped apps: %d",
                model,
                Math.max(0, sdkInt),
                oneUi,
                Math.max(0, romAiVersion),
                hookActive ? "yes" : "no",
                prefsReadable ? "yes" : "no",
                incFsBlocked ? "yes" : "no",
                xmlPatched ? "yes" : "no",
                galaxyLabsInstalled ? "yes" : "no",
                Math.max(0, pendingRestarts),
                Math.max(0, installedScopedApps));
    }

    static boolean mayContainCredential(String text) {
        return text != null && java.util.regex.Pattern.compile(
                "(?:AIza[0-9A-Za-z_-]{20,}|AQ[.][0-9A-Za-z_-]{20,}|sk-[0-9A-Za-z_-]{16,}|(?i:bearer)\\s+\\S{12,})")
                .matcher(text).find();
    }

    static String buildPrompt(String contextSummary, String userQuestion) {
        if (userQuestion == null) throw new IllegalArgumentException("Enter a setup question");
        String q = userQuestion.trim();
        if (q.isEmpty() || q.length() > MAX_QUESTION) {
            throw new IllegalArgumentException("Enter a setup question");
        }
        if (mayContainCredential(q)) throw new IllegalArgumentException("Remove private keys from the question");
        String ctx = (contextSummary == null || contextSummary.trim().isEmpty())
                ? "Device status unavailable."
                : contextSummary.trim();
        return SYSTEM_RULES + "\n\nCurrent non-personal setup status:\n" + ctx
                + "\n\nUser question:\n" + q;
    }

    static String ask(String apiKey, String configuredModel, String contextSummary, String userQuestion) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return "Add your Gemini API key under AI provider first.";
        }
        String prompt;
        try {
            prompt = buildPrompt(contextSummary, userQuestion);
        } catch (IllegalArgumentException invalid) {
            return invalid.getMessage() + ".";
        }
        return ManualPrompt.generate("gemini", resolveModel(configuredModel), apiKey, prompt);
    }
}
