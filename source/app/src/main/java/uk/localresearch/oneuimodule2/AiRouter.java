package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.util.List;

/**
 * Unified AI generation router enforcing:
 *   1. On-device Gemma 4 first (whenever installed, enabled, and healthy)
 *   2. Opt-in Gemini API fallback when a user-supplied key is stored on the phone
 *   3. Opt-in ChatGPT fallback only if Gemma 4 cannot run or fails/times out
 *      (unless the user explicitly disabled Gemma-first ordering).
 */
final class AiRouter {
    private AiRouter() {}

    static final class ReplyOutcome {
        final List<String> replies;
        final String source; // "gemma", "gemini" or "chatgpt"

        ReplyOutcome(List<String> replies, String source) {
            this.replies = replies;
            this.source = source;
        }
    }

    static final class ActionOutcome {
        final List<Suggestion> actions;
        final String source; // "gemma", "gemini" or "chatgpt"

        ActionOutcome(List<Suggestion> actions, String source) {
            this.actions = actions;
            this.source = source;
        }
    }

    static final class NoteOutcome {
        final boolean ok;
        final String result;
        final String sourceLabel; // "Gemma 4", "Gemini" or "ChatGPT"

        NoteOutcome(boolean ok, String result, String sourceLabel) {
            this.ok = ok;
            this.result = result;
            this.sourceLabel = sourceLabel;
        }
    }

    static boolean isGemmaAvailableNow(Context ctx) {
        return ctx != null && GemmaRuntime.usable(ctx) && !GemmaRuntime.isCircuitOpen();
    }

    static boolean canUseAi(Context ctx) {
        return isGemmaAvailableNow(ctx)
                || GeminiAuthStore.isFallbackActive(ctx)
                || ChatGptAuthStore.isFallbackActive(ctx);
    }

    /** Pure-Java routing summary used by tests and settings copy. */
    static String describeRoute(boolean gemmaReady, boolean gemmaPaused, boolean gemmaFirst,
                                boolean geminiReady, String geminiModel,
                                boolean gptReady, String gptModel) {
        String gemini = geminiModel == null || geminiModel.isEmpty()
                ? GeminiAuthStore.DEFAULT_MODEL : geminiModel;
        String gpt = gptModel == null || gptModel.isEmpty()
                ? ChatGptAuthStore.DEFAULT_MODEL : gptModel;
        if (gemmaReady && !gemmaPaused && geminiReady && gptReady) {
            return gemmaFirst
                    ? "Gemma 4 first -> Gemini (" + gemini + ") -> ChatGPT (" + gpt + ")"
                    : "Gemini (" + gemini + ") / ChatGPT (" + gpt + ") primary -> Gemma 4";
        }
        if (gemmaReady && !gemmaPaused && geminiReady) {
            return gemmaFirst
                    ? "Gemma 4 first -> Gemini (" + gemini + ") fallback"
                    : "Gemini (" + gemini + ") primary -> Gemma 4";
        }
        if (gemmaReady && !gemmaPaused && gptReady) {
            return gemmaFirst
                    ? "Gemma 4 first -> ChatGPT (" + gpt + ") fallback"
                    : "ChatGPT (" + gpt + ") primary -> Gemma 4";
        }
        if (gemmaReady && !gemmaPaused) return "Gemma 4 on device";
        if (geminiReady && gptReady) {
            return gemmaPaused
                    ? "Gemma 4 paused -> Gemini (" + gemini + ") then ChatGPT (" + gpt + ")"
                    : "Gemini (" + gemini + ") then ChatGPT (" + gpt + ") fallback active";
        }
        if (geminiReady) {
            return gemmaPaused
                    ? "Gemma 4 paused -> Gemini (" + gemini + ") active"
                    : "Gemini (" + gemini + ") fallback active";
        }
        if (gptReady) {
            return gemmaPaused
                    ? "Gemma 4 paused -> ChatGPT (" + gpt + ") active"
                    : "ChatGPT (" + gpt + ") fallback active";
        }
        if (gemmaPaused) return "Gemma 4 paused · Instant rules active";
        return "Instant rules active";
    }

    static String missingCloudKeyMessage(boolean geminiEnabled, boolean geminiHasKey,
                                         boolean gptEnabled, boolean gptHasCred) {
        if (geminiEnabled && !geminiHasKey) {
            return GeminiFallbackClient.missingKeyMessage();
        }
        if (gptEnabled && !gptHasCred) {
            return "Sign in with ChatGPT or save an OpenAI API key first.";
        }
        return "Import a Gemma 4 model, or enable Gemini or ChatGPT fallback under System → Proactive Smart Replies.";
    }

    static String activeRouteSummary(Context ctx) {
        if (ctx == null) return "Rules only";
        return describeRoute(
                GemmaRuntime.usable(ctx),
                GemmaRuntime.isCircuitOpen(),
                ChatGptAuthStore.isGemmaFirst(ctx),
                GeminiAuthStore.isFallbackActive(ctx),
                GeminiAuthStore.getModel(ctx),
                ChatGptAuthStore.isFallbackActive(ctx),
                ChatGptAuthStore.getModel(ctx));
    }

    static ReplyOutcome generateReplies(Context ctx, NotifContext x, long waitMs) {
        if (ctx == null || x == null) return new ReplyOutcome(null, "none");
        boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
        boolean gemmaReady = isGemmaAvailableNow(ctx);
        boolean geminiReady = GeminiAuthStore.isFallbackActive(ctx);
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);

        if (gemmaFirst && gemmaReady) {
            GemmaRuntime.ensureStarted(ctx);
            List<String> local = GemmaRuntime.inferReplies(ctx, x, waitMs);
            if (local != null && !local.isEmpty()) {
                return new ReplyOutcome(local, "gemma");
            }
        }
        ReplyOutcome gemini = tryGeminiReplies(ctx, x, geminiReady);
        if (gemini != null) return gemini;
        ReplyOutcome gpt = tryChatGptReplies(ctx, x, gptReady);
        if (gpt != null) return gpt;
        if (!gemmaFirst && gemmaReady) {
            GemmaRuntime.ensureStarted(ctx);
            List<String> local = GemmaRuntime.inferReplies(ctx, x, waitMs);
            if (local != null && !local.isEmpty()) {
                return new ReplyOutcome(local, "gemma");
            }
        }
        return new ReplyOutcome(null, "none");
    }

    static ActionOutcome generateActions(Context ctx, String pkg, String title, String text) {
        if (ctx == null) return new ActionOutcome(null, "none");
        boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
        boolean gemmaReady = isGemmaAvailableNow(ctx);
        boolean geminiReady = GeminiAuthStore.isFallbackActive(ctx);
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);

        if (gemmaFirst && gemmaReady) {
            GemmaRuntime.waitReady(ctx, 15_000L);
            List<Suggestion> local = GemmaRuntime.infer(ctx, pkg, title, text);
            if (local != null && !local.isEmpty()) {
                return new ActionOutcome(local, "gemma");
            }
        }
        ActionOutcome gemini = tryGeminiActions(ctx, pkg, title, text, geminiReady);
        if (gemini != null) return gemini;
        ActionOutcome gpt = tryChatGptActions(ctx, pkg, title, text, gptReady);
        if (gpt != null) return gpt;
        if (!gemmaFirst && gemmaReady) {
            GemmaRuntime.waitReady(ctx, 15_000L);
            List<Suggestion> local = GemmaRuntime.infer(ctx, pkg, title, text);
            if (local != null && !local.isEmpty()) {
                return new ActionOutcome(local, "gemma");
            }
        }
        return new ActionOutcome(null, "none");
    }

    interface NoteParser {
        String parse(String raw);
    }

    static NoteOutcome generateNote(Context ctx, String instruction, String text, NoteParser parser) {
        if (ctx == null) {
            return new NoteOutcome(false, "AI runtime unavailable.", "Gemma 4");
        }
        boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
        boolean gemmaUsable = GemmaRuntime.usable(ctx);
        boolean gemmaHealthy = gemmaUsable && !GemmaRuntime.isCircuitOpen();
        boolean geminiReady = GeminiAuthStore.isFallbackActive(ctx);
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);

        if (gemmaFirst && gemmaHealthy) {
            try {
                if (GemmaRuntime.waitReady(ctx, 90_000L)) {
                    String parsed = parser != null
                            ? parser.parse(GemmaRuntime.runNote(instruction, text))
                            : GemmaRuntime.runNote(instruction, text);
                    if (parsed != null) {
                        return new NoteOutcome(true, parsed, "Gemma 4");
                    }
                }
            } catch (Throwable ignored) {}
        }

        if (geminiReady) {
            GeminiFallbackClient.Result res = GeminiFallbackClient.generateText(ctx, instruction, text);
            if (res.ok) {
                String parsed = parser != null ? parser.parse(res.text) : res.text;
                if (parsed != null) {
                    return new NoteOutcome(true, parsed, "Gemini");
                }
                if (!gptReady && !(gemmaHealthy && !gemmaFirst)) {
                    return new NoteOutcome(false,
                            "Gemini returned an unexpected format. Try a shorter note.", "Gemini");
                }
            } else if (!gptReady && !(gemmaHealthy && !gemmaFirst)) {
                return new NoteOutcome(false,
                        "Gemini fallback could not finish (" + res.message + ").", "Gemini");
            }
        } else if (GeminiAuthStore.isFallbackEnabled(ctx) && !GeminiAuthStore.hasApiKey(ctx)
                && !gptReady && !(gemmaHealthy && !gemmaFirst)) {
            return new NoteOutcome(false, GeminiFallbackClient.missingKeyMessage(), "Gemini");
        }

        if (gptReady) {
            ChatGptFallbackClient.Result res = ChatGptFallbackClient.generateText(ctx, instruction, text);
            if (res.ok) {
                String parsed = parser != null ? parser.parse(res.text) : res.text;
                if (parsed != null) {
                    return new NoteOutcome(true, parsed, "ChatGPT");
                }
                return new NoteOutcome(false,
                        "ChatGPT returned an unexpected format. Try a shorter note.", "ChatGPT");
            }
            if (!(gemmaHealthy && !gemmaFirst)) {
                return new NoteOutcome(false,
                        "ChatGPT fallback could not finish (" + res.message + ").", "ChatGPT");
            }
        }

        if (!gemmaFirst && gemmaHealthy) {
            try {
                if (GemmaRuntime.waitReady(ctx, 90_000L)) {
                    String parsed = parser != null
                            ? parser.parse(GemmaRuntime.runNote(instruction, text))
                            : GemmaRuntime.runNote(instruction, text);
                    if (parsed != null) {
                        return new NoteOutcome(true, parsed, "Gemma 4");
                    }
                    return new NoteOutcome(false,
                            "The model returned an unexpected format. Try a shorter note.", "Gemma 4");
                }
            } catch (Throwable ignored) {}
        }

        if (gemmaUsable) {
            return new NoteOutcome(false,
                    "Gemma could not finish. Check the model, available memory, or Gemini / ChatGPT fallback in Smart Replies.",
                    "Gemma 4");
        }
        return new NoteOutcome(false,
                missingCloudKeyMessage(
                        GeminiAuthStore.isFallbackEnabled(ctx),
                        GeminiAuthStore.hasApiKey(ctx),
                        ChatGptAuthStore.isFallbackEnabled(ctx),
                        ChatGptAuthStore.hasUsableCredential(ctx)),
                "Gemma 4");
    }

    private static ReplyOutcome tryGeminiReplies(Context ctx, NotifContext x, boolean geminiReady) {
        if (!geminiReady) return null;
        GeminiFallbackClient.Result res = GeminiFallbackClient.generateText(
                ctx, GemmaRuntime.REPLY_SYSTEM_PROMPT, GemmaRuntime.buildReplyPrompt(x));
        if (!res.ok) return null;
        List<String> parsed = GemmaRuntime.parseReplies(
                res.text, x.allText(), GemmaRuntime.lastIncoming(x));
        if (parsed != null && !parsed.isEmpty()) {
            return new ReplyOutcome(parsed, "gemini");
        }
        return null;
    }

    private static ReplyOutcome tryChatGptReplies(Context ctx, NotifContext x, boolean gptReady) {
        if (!gptReady) return null;
        ChatGptFallbackClient.Result res = ChatGptFallbackClient.generateText(
                ctx, GemmaRuntime.REPLY_SYSTEM_PROMPT, GemmaRuntime.buildReplyPrompt(x));
        if (!res.ok) return null;
        List<String> parsed = GemmaRuntime.parseReplies(
                res.text, x.allText(), GemmaRuntime.lastIncoming(x));
        if (parsed != null && !parsed.isEmpty()) {
            return new ReplyOutcome(parsed, "chatgpt");
        }
        return null;
    }

    private static ActionOutcome tryGeminiActions(Context ctx, String pkg, String title, String text,
                                                  boolean geminiReady) {
        if (!geminiReady) return null;
        String src = (title == null ? "" : title) + "\n" + (text == null ? "" : text);
        GeminiFallbackClient.Result res = GeminiFallbackClient.generateText(
                ctx, GemmaRuntime.SYSTEM_PROMPT, GemmaRuntime.buildPrompt(pkg, title, text));
        if (!res.ok) return null;
        List<Suggestion> parsed = GemmaRuntime.parse(res.text, pkg, src);
        if (parsed != null && !parsed.isEmpty()) {
            return new ActionOutcome(parsed, "gemini");
        }
        return null;
    }

    private static ActionOutcome tryChatGptActions(Context ctx, String pkg, String title, String text,
                                                   boolean gptReady) {
        if (!gptReady) return null;
        String src = (title == null ? "" : title) + "\n" + (text == null ? "" : text);
        ChatGptFallbackClient.Result res = ChatGptFallbackClient.generateText(
                ctx, GemmaRuntime.SYSTEM_PROMPT, GemmaRuntime.buildPrompt(pkg, title, text));
        if (!res.ok) return null;
        List<Suggestion> parsed = GemmaRuntime.parse(res.text, pkg, src);
        if (parsed != null && !parsed.isEmpty()) {
            return new ActionOutcome(parsed, "chatgpt");
        }
        return null;
    }
}
