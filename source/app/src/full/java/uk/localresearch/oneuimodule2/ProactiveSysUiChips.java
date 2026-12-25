package uk.localresearch.oneuimodule2;

import android.app.Notification;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.robv.android.xposed.XSharedPreferences;
import de.robv.android.xposed.XposedHelpers;

/**
 * Injects on-device Proactive Assistance chips into System UI smart-reply rows.
 * Every view operation is guarded so System UI cannot crash.
 */
final class ProactiveSysUiChips {
    private static final String TAG = "OneUI10ProactiveChips";
    private static final String CHIP_TAG = "oneui_pro_proactive_chip";

    private ProactiveSysUiChips() {}

    static void maybeAttach(Object entry, Object holder) {
        try {
            if (entry == null || holder == null) return;
            XSharedPreferences p = new XSharedPreferences(Config.PKG, Config.PREFS);
            try { p.reload(); } catch (Throwable ignored) {}
            if (!p.getBoolean(Config.K_ENABLED, Config.D_ENABLED)) return;
            if (!p.getBoolean(Config.K_PROACTIVE_ASSISTANCE, Config.D_PROACTIVE_ASSISTANCE)) return;

            StatusBarNotification sbn = statusBarNotification(entry);
            if (sbn == null || sbn.getNotification() == null) return;
            String pkg = sbn.getPackageName();
            if (ProactiveSuggestionExtractor.isHardDenied(pkg)) return;

            Notification n = sbn.getNotification();
            NotificationListenerService.Ranking ranking = rankingOf(entry);
            // Skips automatically when native Ranking.getNudgeActions already populated ZZLF chips.
            if (!ProactiveSuggestionExtractor.nudgeActionsEmpty(nudgeActions(ranking))) return;

            List<ProactiveSuggestionExtractor.Suggestion> suggestions = null;
            SysUiReplyHooks.ProactiveSt live = SysUiReplyHooks.liveProactive(sbn.getKey());
            if (live != null && !live.chips.isEmpty()) {
                suggestions = fromLiveChips(live.chips);
            }
            if (suggestions == null || suggestions.isEmpty()) {
                Set<String> allow = readAllowlist(p);
                if (!ProactiveSuggestionExtractor.isAllowedPackage(pkg, allow)) return;
                String title = extra(n, Notification.EXTRA_TITLE);
                String text = extra(n, Notification.EXTRA_TEXT);
                if (text == null || text.isEmpty()) text = extra(n, Notification.EXTRA_BIG_TEXT);
                boolean messaging = isMessaging(n);
                if (!ProactiveSuggestionExtractor.looksLikeMessaging(n.category, messaging, title, text)) return;
                suggestions = ProactiveSuggestionExtractor.extract(title, text);
            }
            if (suggestions == null || suggestions.isEmpty()) return;

            boolean googleEnergyOn = p.getBoolean(Config.K_HEADLINE_GOOGLE_ENERGY, Config.D_HEADLINE_GOOGLE_ENERGY);
            boolean gusTestOn = p.getBoolean(Config.K_SYSUI_NUDGE_GUS_TEST, Config.D_SYSUI_NUDGE_GUS_TEST);
            AiPresenceEffectView.Preset glowPreset = chipGlowPreset(googleEnergyOn, gusTestOn);

            View root = holderRoot(holder);
            if (root == null) return;
            ViewGroup host = findHost(root);
            if (host == null) return;
            if (alreadyAttached(host)) return;
            attachChips(host, sbn.getKey(), suggestions, glowPreset);
        } catch (Throwable t) {
            Log.w(TAG, "chip attach skipped: " + t.getClass().getSimpleName());
        }
    }

    static List<ProactiveSuggestionExtractor.Suggestion> fromLiveChips(List<SysUiPayload.ProactiveChip> chips) {
        List<ProactiveSuggestionExtractor.Suggestion> out = new ArrayList<>();
        if (chips == null) return out;
        for (SysUiPayload.ProactiveChip c : chips) {
            if (c == null || c.kind == null || c.label == null || c.payload == null) continue;
            out.add(new ProactiveSuggestionExtractor.Suggestion(c.kind, c.label, c.payload));
        }
        return out;
    }

    static AiPresenceEffectView.Preset chipGlowPreset(boolean googleEnergyOn, boolean gusTestOn) {
        return Config.shouldForceNudgeGoogleColors(googleEnergyOn, gusTestOn)
                ? AiPresenceEffectView.Preset.GOOGLE_NUDGE
                : AiPresenceEffectView.Preset.NUDGE;
    }

    static Set<String> readAllowlist(XSharedPreferences p) {
        Set<String> stored = null;
        try {
            stored = p.getStringSet(Config.K_PROACTIVE_ALLOWLIST, null);
        } catch (Throwable ignored) {}
        if (stored == null) return ProactiveSuggestionExtractor.defaultAllowlist();
        Set<String> clean = new HashSet<String>();
        for (String pkg : stored) {
            if (!ProactiveSuggestionExtractor.isHardDenied(pkg)) clean.add(pkg);
        }
        return clean;
    }

    private static void attachChips(ViewGroup host, String notifKey,
                                    List<ProactiveSuggestionExtractor.Suggestion> suggestions,
                                    AiPresenceEffectView.Preset glowPreset) {
        Context ctx = host.getContext();
        LinearLayout row = new LinearLayout(ctx);
        row.setTag(CHIP_TAG);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        int pad = dp(ctx, 4);
        row.setPaddingRelative(pad, pad, pad, pad);
        for (ProactiveSuggestionExtractor.Suggestion s : suggestions) {
            View chip = buildChip(ctx, notifKey, s, glowPreset);
            if (chip != null) row.addView(chip);
        }
        if (row.getChildCount() == 0) return;
        host.addView(row, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        try {
            host.setClipChildren(false);
            host.setClipToPadding(false);
        } catch (Throwable ignored) {}
    }

    private static View buildChip(final Context ctx, final String notifKey,
                                  final ProactiveSuggestionExtractor.Suggestion s,
                                  AiPresenceEffectView.Preset glowPreset) {
        try {
            FrameLayout wrap = new FrameLayout(ctx);
            int glow = dp(ctx, 3);
            wrap.setPadding(glow, glow, glow, glow);
            AiPresenceEffectView effect = new AiPresenceEffectView(ctx);
            effect.setPreset(glowPreset != null ? glowPreset : AiPresenceEffectView.Preset.NUDGE);
            wrap.addView(effect, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            Button chip = new Button(ctx);
            chip.setAllCaps(false);
            chip.setText(s.label);
            chip.setTextColor(0xFF1A1A1A);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            chip.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(Color.WHITE);
            bg.setCornerRadius(dp(ctx, 18));
            chip.setBackground(bg);
            chip.setPaddingRelative(dp(ctx, 12), dp(ctx, 6), dp(ctx, 12), dp(ctx, 6));
            try {
                Context module = ctx.createPackageContext(Config.PKG, Context.CONTEXT_IGNORE_SECURITY);
                int sparkle = module.getResources().getIdentifier("sparkle_vec", "drawable", Config.PKG);
                if (sparkle != 0) {
                    chip.setCompoundDrawablesRelativeWithIntrinsicBounds(
                            module.getResources().getDrawable(sparkle, module.getTheme()), null, null, null);
                    chip.setCompoundDrawablePadding(dp(ctx, 6));
                }
            } catch (Throwable ignored) {}
            chip.setOnClickListener(v -> launch(ctx, notifKey, s));
            wrap.addView(chip, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(ctx, 8));
            wrap.setLayoutParams(lp);
            wrap.setMinimumHeight(dp(ctx, 36));
            wrap.setMinimumWidth(dp(ctx, 96));
            return wrap;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void launch(Context ctx, String notifKey, ProactiveSuggestionExtractor.Suggestion s) {
        try {
            if (s == null || s.payload == null || SysUiPayload.hasUnsafeScheme(s.payload)) return;
            if (SysUiPayload.KIND_REPLY.equals(s.kind)) {
                SysUiReplyHooks.sendDirectReplyOrCopy(ctx, notifKey, s.payload);
                return;
            }
            if (SysUiPayload.KIND_COPY.equals(s.kind)) {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Proactive suggestion", s.payload));
                }
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = intentFor(s);
            if (intent == null) return;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "chip launch skipped: " + t.getClass().getSimpleName());
        }
    }

    static Intent intentFor(ProactiveSuggestionExtractor.Suggestion s) {
        if (s == null || s.payload == null || SysUiPayload.hasUnsafeScheme(s.payload)) return null;
        if (ProactiveSuggestionExtractor.KIND_ROUTE.equals(s.kind)) {
            String geo = ProactiveSuggestionExtractor.geoUri(s.payload);
            if (geo == null) return null;
            return new Intent(Intent.ACTION_VIEW, Uri.parse(geo));
        }
        if (ProactiveSuggestionExtractor.KIND_LINK.equals(s.kind)) {
            if (!ProactiveSuggestionExtractor.isSafeHttpUrl(s.payload)) return null;
            return new Intent(Intent.ACTION_VIEW, Uri.parse(s.payload));
        }
        if (SysUiPayload.KIND_DIAL.equals(s.kind)) {
            String tel = SysUiPayload.cleanProactivePayload(SysUiPayload.KIND_DIAL, s.payload);
            if (tel == null) return null;
            return new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(tel)));
        }
        if (ProactiveSuggestionExtractor.KIND_EVENT.equals(s.kind)) {
            String[] parts = s.payload.split("\n", 2);
            Intent insert = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
            insert.putExtra(CalendarContract.Events.TITLE, parts[0]);
            insert.putExtra(CalendarContract.Events.DESCRIPTION, parts.length > 1 ? parts[1] : s.payload);
            return insert;
        }
        if (ProactiveSuggestionExtractor.KIND_REMINDER.equals(s.kind)) {
            long begin = System.currentTimeMillis() + 60L * 60L * 1000L;
            Intent insert = new Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI);
            insert.putExtra(CalendarContract.Events.TITLE, s.payload);
            insert.putExtra(CalendarContract.Events.DESCRIPTION, s.payload);
            insert.putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, begin);
            insert.putExtra(CalendarContract.EXTRA_EVENT_END_TIME, begin + 30L * 60L * 1000L);
            return insert;
        }
        return null;
    }

    private static boolean alreadyAttached(ViewGroup host) {
        for (int i = 0; i < host.getChildCount(); i++) {
            View child = host.getChildAt(i);
            if (child != null && CHIP_TAG.equals(child.getTag())) return true;
        }
        return false;
    }

    private static View holderRoot(Object holder) {
        if (holder instanceof View) return (View) holder;
        try {
            Object v = XposedHelpers.getObjectField(holder, "smartReplyView");
            if (v instanceof View) return (View) v;
        } catch (Throwable ignored) {}
        try {
            for (java.lang.reflect.Field f : holder.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(holder);
                if (v instanceof View) return (View) v;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static ViewGroup findHost(View root) {
        if (root instanceof ViewGroup) {
            View smart = findSmartReply(root);
            if (smart instanceof ViewGroup) return (ViewGroup) smart;
            if (root.getParent() instanceof ViewGroup) return (ViewGroup) root.getParent();
            return (ViewGroup) root;
        }
        return root.getParent() instanceof ViewGroup ? (ViewGroup) root.getParent() : null;
    }

    private static View findSmartReply(View start) {
        View v = start;
        for (int i = 0; i < 8 && v != null; i++) {
            if (v.getClass().getName().contains("SmartReplyView")) return v;
            v = v.getParent() instanceof View ? (View) v.getParent() : null;
        }
        return start;
    }

    private static StatusBarNotification statusBarNotification(Object entry) {
        try {
            Object sbn = XposedHelpers.getObjectField(entry, "mSbn");
            if (sbn instanceof StatusBarNotification) return (StatusBarNotification) sbn;
        } catch (Throwable ignored) {}
        try {
            Object sbn = XposedHelpers.callMethod(entry, "getSbn");
            if (sbn instanceof StatusBarNotification) return (StatusBarNotification) sbn;
        } catch (Throwable ignored) {}
        return null;
    }

    private static NotificationListenerService.Ranking rankingOf(Object entry) {
        try {
            Object ranking = XposedHelpers.getObjectField(entry, "mRanking");
            if (ranking instanceof NotificationListenerService.Ranking) {
                return (NotificationListenerService.Ranking) ranking;
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object nudgeActions(NotificationListenerService.Ranking ranking) {
        if (ranking == null) return null;
        try {
            return ranking.getClass().getMethod("getNudgeActions").invoke(ranking);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isMessaging(Notification n) {
        try {
            if (Notification.CATEGORY_MESSAGE.equals(n.category)) return true;
            Bundle extras = n.extras;
            if (extras == null) return false;
            return extras.containsKey(Notification.EXTRA_MESSAGES)
                    || extras.containsKey(Notification.EXTRA_MESSAGING_PERSON);
        } catch (Throwable t) {
            return false;
        }
    }

    private static String extra(Notification n, String key) {
        try {
            CharSequence cs = n.extras == null ? null : n.extras.getCharSequence(key);
            return cs == null ? null : cs.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }
}
