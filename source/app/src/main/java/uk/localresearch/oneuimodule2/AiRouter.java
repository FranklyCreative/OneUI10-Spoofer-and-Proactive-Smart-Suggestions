package uk.localresearch.oneuimodule2;

import android.content.Context;

import java.util.List;

/**
 * Unified AI generation router enforcing:
 *   1. On-device Gemma 4 first (whenever installed, enabled, and healthy)
 *   2. Opt-in ChatGPT fallback only if Gemma 4 cannot run or fails/times out
 *      (unless the user explicitly disabled Gemma-first ordering).
 */
final class AiRouter {
    private AiRouter() {}

    static final class ReplyOutcome {
        final List<String> replies;
        final String source; // "gemma" or "chatgpt"

        ReplyOutcome(List<String> replies, String source) {
            this.replies = replies;
            this.source = source;
        }
    }

    static final class ActionOutcome {
        final List<Suggestion> actions;
        final String source; // "gemma" or "chatgpt"

        ActionOutcome(List<Suggestion> actions, String source) {
            this.actions = actions;
            this.source = source;
        }
    }

    static final class NoteOutcome {
        final boolean ok;
        final String result;
        final String sourceLabel; // "Gemma 4" or "ChatGPT"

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
        return isGemmaAvailableNow(ctx) || ChatGptAuthStore.isFallbackActive(ctx);
    }

    static String activeRouteSummary(Context ctx) {
        if (ctx == null) return "Rules only";
        boolean gemmaReady = GemmaRuntime.usable(ctx);
        boolean gemmaPaused = GemmaRuntime.isCircuitOpen();
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);
        boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
        if (gemmaReady && !gemmaPaused && gptReady) {
            return gemmaFirst
                    ? "Gemma 4 first -> ChatGPT (" + ChatGptAuthStore.getModel(ctx) + ") fallback"
                    : "ChatGPT (" + ChatGptAuthStore.getModel(ctx) + ") primary -> Gemma 4";
        }
        if (gemmaReady && !gemmaPaused) return "Gemma 4 on device";
        if (gptReady) {
            return gemmaPaused
                    ? "Gemma 4 paused -> ChatGPT (" + ChatGptAuthStore.getModel(ctx) + ") active"
                    : "ChatGPT (" + ChatGptAuthStore.getModel(ctx) + ") fallback active";
        }
        if (gemmaPaused) return "Gemma 4 paused · Instant rules active";
        return "Instant rules active";
    }

    static ReplyOutcome generateReplies(Context ctx, NotifContext x, long waitMs) {
        if (ctx == null || x == null) return new ReplyOutcome(null, "none");
        boolean gemmaFirst = ChatGptAuthStore.isGemmaFirst(ctx);
        boolean gemmaReady = isGemmaAvailableNow(ctx);
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);

        if (gemmaFirst && gemmaReady) {
            GemmaRuntime.ensureStarted(ctx);
            List<String> local = GemmaRuntime.inferReplies(ctx, x, waitMs);
            if (local != null && !local.isEmpty()) {
                return new ReplyOutcome(local, "gemma");
            }
        }
        if (gptReady) {
            ChatGptFallbackClient.Result res = ChatGptFallbackClient.generateText(
                    ctx, GemmaRuntime.REPLY_SYSTEM_PROMPT, GemmaRuntime.buildReplyPrompt(x));
            if (res.ok) {
                List<String> parsed = GemmaRuntime.parseReplies(
                        res.text, x.allText(), GemmaRuntime.lastIncoming(x));
                if (parsed != null && !parsed.isEmpty()) {
                    return new ReplyOutcome(parsed, "chatgpt");
                }
            }
        }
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
        boolean gptReady = ChatGptAuthStore.isFallbackActive(ctx);

        if (gemmaFirst && gemmaReady) {
            GemmaRuntime.waitReady(ctx, 15_000L);
            List<Suggestion> local = GemmaRuntime.infer(ctx, pkg, title, text);
            if (local != null && !local.isEmpty()) {
                return new ActionOutcome(local, "gemma");
            }
        }
        if (gptReady) {
            String src = (title == null ? "" : title) + "\n" + (text == null ? "" : text);
            ChatGptFallbackClient.Result res = ChatGptFallbackClient.generateText(
                    ctx, GemmaRuntime.SYSTEM_PROMPT, GemmaRuntime.buildPrompt(pkg, title, text));
            if (res.ok) {
                List<Suggestion> parsed = GemmaRuntime.parse(res.text, pkg, src);
                if (parsed != null && !parsed.isEmpty()) {
                    return new ActionOutcome(parsed, "chatgpt");
                }
            }
        }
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
                    "Gemma could not finish. Check the model, available memory, or ChatGPT fallback in Smart Replies.",
                    "Gemma 4");
        }
        return new NoteOutcome(false,
                "Import a Gemma 4 model or enable ChatGPT fallback under System → Proactive Smart Replies.",
                "Gemma 4");
    }
}
