package uk.localresearch.oneuimodule2;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Choreographer;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Full-only System UI floating Proactive Assistance popup controller.
 * Runs strictly inside already-scoped {@code com.android.systemui} (zero new manifest permissions,
 * zero API keys or network calls inside System UI, 100% Play-isolated).
 *
 * Renders a One UI 9.5 elevated frosted pill card with a diffuse Ask Gemini / 16-stop GoogleColors
 * outer aura, up to 3 actionable chips, swipe/outside-tap/button/8 s auto-dismiss, and strict
 * Keyguard / AoD / screen-off / IME / blocked-foreground-app suppression.
 */
final class ProactivePopupController {
    private static final String TAG = "OneUI10ProactivePopup";
    static final long AUTO_DISMISS_MS = 8_000L;
    private static final long GUARD_POLL_MS = 900L;
    static final int DISPLAY_STATE_ON = 2; // Display.STATE_ON
    private static final float CARD_CORNER_DP = 26f;
    private static final float AURA_PAD_DP = 10f;
    private static final float MAX_AURA_BLUR_PX = 12f;
    // Hidden framework System UI window types (System UI holds INTERNAL_SYSTEM_WINDOW natively).
    private static final int TYPE_STATUS_BAR_SUB_PANEL = 2017;
    private static final int TYPE_SYSTEM_DIALOG = 2008;

    private static final AtomicBoolean FATAL = new AtomicBoolean(false);
    private static final AtomicBoolean SCREEN_RX_REGISTERED = new AtomicBoolean(false);
    private static volatile boolean sDozing;
    private static volatile Context sAppContext;
    private static volatile Handler sMain;
    private static volatile View sCurrentWindow;
    private static volatile WindowManager sWindowManager;
    private static volatile boolean sCurrentIsSelfTest;
    private static volatile String sCurrentSourcePkg;

    private static final Runnable AUTO_DISMISS_TASK = ProactivePopupController::dismissOnMain;

    private static final Runnable GUARD_POLL_TASK = new Runnable() {
        @Override
        public void run() {
            try {
                if (sCurrentWindow == null) return;
                Context ctx = sAppContext;
                if (ctx == null) {
                    dismissOnMain();
                    return;
                }
                if (!canStayVisibleNow(ctx, sCurrentSourcePkg, sCurrentIsSelfTest)) {
                    dismissOnMain();
                    return;
                }
                Handler h = sMain;
                if (h != null && sCurrentWindow != null) {
                    h.postDelayed(this, GUARD_POLL_MS);
                }
            } catch (Throwable t) {
                dismissOnMain();
            }
        }
    };

    private ProactivePopupController() {}

    /**
     * Pure-Java gate deciding whether the device-wide floating Proactive Assistance popup may show.
     * Suppresses on Keyguard, AoD/Doze, non-ON display, active IME, or any blocked source/foreground
     * package (Settings, Galaxy Store, Samsung Pay/Wallet, Samsung Pass, banking/auth apps).
     */
    static boolean shouldShowPopup(boolean popupEnabled, boolean fatal, boolean interactive,
                                   int displayState, boolean dozing, boolean keyguardLocked,
                                   boolean imeVisible, String sourcePkg, String foregroundPkg,
                                   boolean isSelfTest, int chipCount) {
        if (!popupEnabled || fatal || !interactive || displayState != DISPLAY_STATE_ON
                || dozing || keyguardLocked || imeVisible || chipCount <= 0) {
            return false;
        }
        if (!isSelfTest && isBlockedPackage(sourcePkg)) return false;
        if (isBlockedPackage(foregroundPkg)) return false;
        return true;
    }

    /** True for Settings, Galaxy Store, Samsung Pay/Wallet, Samsung Pass, Knox, auth, and banking apps. */
    static boolean isBlockedPackage(String pkg) {
        if (pkg == null) return false;
        String p = pkg.trim();
        if (p.isEmpty()) return false;
        if (ProactiveSuggestionExtractor.isHardDenied(p)) return true;
        String lower = p.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("knox")
                || lower.contains("biometric")
                || lower.contains("authfw")
                || lower.contains("authenticator")
                || lower.contains("authy")
                || lower.contains("bitwarden")
                || lower.contains("1password")
                || lower.contains("onepassword")
                || lower.contains("keepass")
                || lower.contains("lastpass")
                || lower.contains("dashlane")
                || lower.contains("nordpass");
    }

    static void init(Context ctx) {
        if (ctx == null || FATAL.get()) return;
        try {
            Context app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
            sAppContext = app;
            if (sMain == null) sMain = new Handler(Looper.getMainLooper());
            if (SCREEN_RX_REGISTERED.compareAndSet(false, true)) {
                BroadcastReceiver rx = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent i) {
                        try {
                            if (i != null && Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                                dismiss();
                            }
                        } catch (Throwable ignored) {}
                    }
                };
                IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
                if (Build.VERSION.SDK_INT >= 33) {
                    app.registerReceiver(rx, f, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    app.registerReceiver(rx, f);
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "init skipped: " + t.getClass().getSimpleName());
        }
    }

    static void onDozingChanged(boolean dozing) {
        sDozing = dozing;
        if (dozing) dismiss();
    }

    static void dismiss() {
        Handler h = sMain;
        if (h == null) {
            if (Looper.myLooper() == Looper.getMainLooper()) dismissOnMain();
            return;
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            dismissOnMain();
        } else {
            h.post(ProactivePopupController::dismissOnMain);
        }
    }

    static void show(final Context ctx, final String notifKey, final String sourcePkg,
                     final String title, final String preview,
                     final List<SysUiPayload.ProactiveChip> chips,
                     final boolean popupEnabled, final boolean isSelfTest) {
        if (FATAL.get() || ctx == null || chips == null || chips.isEmpty()) return;
        init(ctx);
        final List<SysUiPayload.ProactiveChip> snapshot = new ArrayList<>(chips);
        Handler h = sMain;
        if (h == null) return;
        h.post(() -> showOnMain(notifKey, sourcePkg, title, preview, snapshot, popupEnabled, isSelfTest));
    }

    private static void showOnMain(String notifKey, String sourcePkg, String title, String preview,
                                   List<SysUiPayload.ProactiveChip> chips,
                                   boolean popupEnabled, boolean isSelfTest) {
        try {
            Context ctx = sAppContext;
            if (ctx == null || FATAL.get()) return;
            boolean interactive = isInteractive(ctx);
            int displayState = displayState(ctx);
            boolean keyguardLocked = isKeyguardLocked(ctx);
            boolean imeVisible = isImeVisible(ctx, sCurrentWindow);
            String fgPkg = currentForegroundPackage(ctx);

            if (!shouldShowPopup(popupEnabled, FATAL.get(), interactive, displayState, sDozing,
                    keyguardLocked, imeVisible, sourcePkg, fgPkg, isSelfTest, chips.size())) {
                return;
            }

            dismissOnMain();

            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            if (wm == null) return;
            sWindowManager = wm;
            sCurrentIsSelfTest = isSelfTest;
            sCurrentSourcePkg = sourcePkg;

            View root = buildPopupView(ctx, notifKey, title, preview, chips);
            if (root == null) return;

            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int maxW = Math.min(dm.widthPixels - dp(ctx, 16), dp(ctx, 420));
            int topY = statusBarTopInset(ctx) + dp(ctx, 8);
            int flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;

            int[] types = {
                    TYPE_STATUS_BAR_SUB_PANEL,
                    TYPE_SYSTEM_DIALOG,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            };
            boolean added = false;
            for (int type : types) {
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                        maxW, WindowManager.LayoutParams.WRAP_CONTENT,
                        type, flags, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                lp.y = topY;
                lp.setTitle("OneUiProProactivePopup");
                if (Build.VERSION.SDK_INT >= 28) {
                    lp.layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                }
                try {
                    wm.addView(root, lp);
                    added = true;
                    break;
                } catch (Throwable ignored) {}
            }
            if (!added) {
                Log.w(TAG, "WindowManager refused floating popup; skipping cleanly");
                return;
            }

            sCurrentWindow = root;
            root.setAlpha(0f);
            root.setTranslationY(-dp(ctx, 18));
            root.animate().alpha(1f).translationY(0f).setDuration(220L).start();

            Handler h = sMain;
            if (h != null) {
                h.removeCallbacks(AUTO_DISMISS_TASK);
                h.removeCallbacks(GUARD_POLL_TASK);
                h.postDelayed(AUTO_DISMISS_TASK, AUTO_DISMISS_MS);
                h.postDelayed(GUARD_POLL_TASK, GUARD_POLL_MS);
            }
        } catch (Throwable t) {
            Log.w(TAG, "popup show failed (disabled cleanly): " + t.getClass().getSimpleName());
            dismissOnMain();
        }
    }

    private static void dismissOnMain() {
        Handler h = sMain;
        if (h != null) {
            h.removeCallbacks(AUTO_DISMISS_TASK);
            h.removeCallbacks(GUARD_POLL_TASK);
        }
        View view = sCurrentWindow;
        sCurrentWindow = null;
        sCurrentSourcePkg = null;
        sCurrentIsSelfTest = false;
        WindowManager wm = sWindowManager;
        if (view != null && wm != null) {
            try {
                wm.removeViewImmediate(view);
            } catch (Throwable t) {
                try { wm.removeView(view); } catch (Throwable ignored) {}
            }
        }
    }

    private static boolean canStayVisibleNow(Context ctx, String sourcePkg, boolean isSelfTest) {
        return shouldShowPopup(true, FATAL.get(), isInteractive(ctx), displayState(ctx),
                sDozing, isKeyguardLocked(ctx), isImeVisible(ctx, sCurrentWindow),
                sourcePkg, currentForegroundPackage(ctx), isSelfTest, 1);
    }

    private static View buildPopupView(final Context ctx, final String notifKey,
                                       String title, String preview,
                                       List<SysUiPayload.ProactiveChip> chips) {
        boolean night = (ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int pad = dp(ctx, (int) AURA_PAD_DP);

        final FrameLayout root = new FrameLayout(ctx) {
            @Override
            public boolean onTouchEvent(MotionEvent event) {
                if (event != null && event.getAction() == MotionEvent.ACTION_OUTSIDE) {
                    dismissOnMain();
                    return true;
                }
                return super.onTouchEvent(event);
            }
        };
        root.setClipChildren(false);
        root.setClipToPadding(false);
        root.setPadding(pad, pad, pad, pad);

        // 1. Diffuse Ask Gemini / 16-stop GoogleColors outer aura behind the frosted pill card.
        PopupAuraView aura = new PopupAuraView(ctx, pad);
        FrameLayout.LayoutParams auraLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        auraLp.setMargins(-pad, -pad, -pad, -pad);
        root.addView(aura, auraLp);

        // 2. Elevated One UI 9.5 26dp frosted card surface.
        final LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(ctx, 16), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dp(ctx, (int) CARD_CORNER_DP));
        cardBg.setColor(night ? 0xF21B1E27 : 0xF8FFFFFF);
        cardBg.setStroke(Math.max(1, dp(ctx, 1)), night ? 0x4D8AB4F8 : 0x444285F4);
        card.setBackground(cardBg);
        card.setElevation(dp(ctx, 8));

        // Swipe-up or horizontal swipe to dismiss cleanly.
        attachSwipeToDismiss(ctx, root, card);

        // Header row: sparkle badge + sender/title + dismiss button.
        LinearLayout header = new LinearLayout(ctx);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView sparkle = new TextView(ctx);
        sparkle.setText("\u2726");
        sparkle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sparkle.setTextColor(night ? 0xFF8AB4F8 : 0xFF4285F4);
        sparkle.setPaddingRelative(0, 0, dp(ctx, 6), 0);
        header.addView(sparkle);

        TextView titleView = new TextView(ctx);
        String cleanTitle = SysUiPayload.cleanPopupTitle(title);
        titleView.setText(cleanTitle.isEmpty() ? "Proactive assistance" : cleanTitle);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleView.setTextColor(night ? 0xFFF3F6FF : 0xFF141820);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(titleView, titleLp);

        TextView closeBtn = new TextView(ctx);
        closeBtn.setText("\u00D7");
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        closeBtn.setTextColor(night ? 0xFFB5C0D4 : 0xFF5C6573);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setMinWidth(dp(ctx, 30));
        closeBtn.setMinHeight(dp(ctx, 30));
        closeBtn.setContentDescription("Dismiss");
        closeBtn.setOnClickListener(v -> dismissOnMain());
        header.addView(closeBtn);
        card.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        String cleanPreview = SysUiPayload.cleanPopupPreview(preview);
        if (!cleanPreview.isEmpty()) {
            TextView prevView = new TextView(ctx);
            prevView.setText(cleanPreview);
            prevView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            prevView.setTextColor(night ? 0xFFC5CEE0 : 0xFF4E5766);
            prevView.setSingleLine(true);
            prevView.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            prevLp.topMargin = dp(ctx, 2);
            card.addView(prevView, prevLp);
        }

        // Scrollable row of up to 3 sparkling actionable chips.
        HorizontalScrollView scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chipRow = new LinearLayout(ctx);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);

        Drawable sparkleDrawable = loadModuleSparkleDrawable(ctx);
        int limit = Math.min(SysUiPayload.MAX_PROACTIVE_CHIPS, chips.size());
        for (int i = 0; i < limit; i++) {
            final SysUiPayload.ProactiveChip chip = chips.get(i);
            if (chip == null) continue;
            TextView pill = new TextView(ctx);
            pill.setText(chip.label);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            pill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            pill.setTextColor(night ? 0xFFF5F8FF : 0xFF152033);
            pill.setGravity(Gravity.CENTER);
            pill.setSingleLine(true);
            pill.setPaddingRelative(dp(ctx, 13), dp(ctx, 7), dp(ctx, 13), dp(ctx, 7));

            GradientDrawable pillBg = new GradientDrawable();
            pillBg.setCornerRadius(dp(ctx, 18));
            pillBg.setColor(night ? 0xFF283244 : 0xFFEEF4FF);
            pillBg.setStroke(Math.max(1, dp(ctx, 1)), night ? 0x558AB4F8 : 0x554285F4);
            pill.setBackground(pillBg);

            if (sparkleDrawable != null) {
                Drawable icon = sparkleDrawable.getConstantState() != null
                        ? sparkleDrawable.getConstantState().newDrawable(ctx.getResources()).mutate()
                        : sparkleDrawable;
                int sz = dp(ctx, 14);
                icon.setBounds(0, 0, sz, sz);
                pill.setCompoundDrawablesRelative(icon, null, null, null);
                pill.setCompoundDrawablePadding(dp(ctx, 6));
            }

            pill.setOnClickListener(v -> {
                dismissOnMain();
                executeChipAction(ctx, notifKey, chip);
            });

            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) plp.setMarginStart(dp(ctx, 8));
            chipRow.addView(pill, plp);
        }

        scroll.addView(chipRow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = dp(ctx, 10);
        card.addView(scroll, scLp);

        root.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    private static void attachSwipeToDismiss(final Context ctx, final View root, final View card) {
        final float upThresh = dp(ctx, 32);
        final float sideThresh = dp(ctx, 72);
        card.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private boolean dragging;

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                if (ev == null) return false;
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = ev.getRawX();
                        downY = ev.getRawY();
                        dragging = false;
                        return false;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = ev.getRawX() - downX;
                        float dy = ev.getRawY() - downY;
                        if (!dragging && (Math.abs(dy) > dp(ctx, 10) || Math.abs(dx) > dp(ctx, 18))) {
                            dragging = true;
                        }
                        if (dragging) {
                            root.setTranslationX(dx * 0.65f);
                            root.setTranslationY(Math.min(0f, dy));
                            float prog = Math.max(Math.abs(dx) / (sideThresh * 1.4f),
                                    Math.max(0f, -dy) / (upThresh * 1.8f));
                            root.setAlpha(Math.max(0.25f, 1f - prog * 0.65f));
                            return true;
                        }
                        return false;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        if (dragging) {
                            float dx = ev.getRawX() - downX;
                            float dy = ev.getRawY() - downY;
                            if (dy < -upThresh || Math.abs(dx) > sideThresh) {
                                dismissOnMain();
                            } else {
                                root.animate().translationX(0f).translationY(0f).alpha(1f)
                                        .setDuration(140L).start();
                            }
                            dragging = false;
                            return true;
                        }
                        return false;
                    default:
                        return false;
                }
            }
        });
    }

    private static void executeChipAction(Context ctx, String notifKey, SysUiPayload.ProactiveChip chip) {
        try {
            if (chip == null || chip.kind == null || chip.payload == null) return;
            String clean = SysUiPayload.cleanProactivePayload(chip.kind, chip.payload);
            if (clean == null || SysUiPayload.hasUnsafeScheme(clean)) return;
            if (SysUiPayload.KIND_REPLY.equals(chip.kind)) {
                SysUiReplyHooks.sendDirectReplyOrCopy(ctx, notifKey, clean);
                return;
            }
            if (SysUiPayload.KIND_COPY.equals(chip.kind)) {
                ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
                if (cm != null) {
                    cm.setPrimaryClip(ClipData.newPlainText("Proactive suggestion", clean));
                }
                Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show();
                return;
            }
            ProactiveSuggestionExtractor.Suggestion s =
                    new ProactiveSuggestionExtractor.Suggestion(chip.kind, chip.label, clean);
            Intent intent = ProactiveSysUiChips.intentFor(s);
            if (intent == null) return;
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "popup action skipped: " + t.getClass().getSimpleName());
        }
    }

    private static Drawable loadModuleSparkleDrawable(Context ctx) {
        try {
            Context module = ctx.createPackageContext(Config.PKG, Context.CONTEXT_IGNORE_SECURITY);
            int id = module.getResources().getIdentifier("sparkle_vec", "drawable", Config.PKG);
            if (id != 0) return module.getResources().getDrawable(id, module.getTheme());
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean isInteractive(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            return pm == null || pm.isInteractive();
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static int displayState(Context ctx) {
        try {
            WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
            Display d = wm != null ? wm.getDefaultDisplay() : null;
            return d != null ? d.getState() : DISPLAY_STATE_ON;
        } catch (Throwable ignored) {
            return DISPLAY_STATE_ON;
        }
    }

    private static boolean isKeyguardLocked(Context ctx) {
        try {
            KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isImeVisible(Context ctx, View attachedView) {
        try {
            if (attachedView != null && Build.VERSION.SDK_INT >= 30) {
                WindowInsets wi = attachedView.getRootWindowInsets();
                if (wi != null && wi.isVisible(WindowInsets.Type.ime())) return true;
            }
        } catch (Throwable ignored) {}
        try {
            InputMethodManager imm = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                Method m = imm.getClass().getMethod("getInputMethodWindowVisibleHeight");
                Object v = m.invoke(imm);
                if (v instanceof Integer && ((Integer) v) > 0) return true;
            }
        } catch (Throwable ignored) {}
        return false;
    }

    @SuppressWarnings("deprecation")
    private static String currentForegroundPackage(Context ctx) {
        try {
            Class<?> atm = Class.forName("android.app.ActivityTaskManager");
            Object svc = atm.getMethod("getService").invoke(null);
            if (svc != null) {
                Object tasks = svc.getClass().getMethod("getTasks", int.class).invoke(svc, 1);
                if (tasks instanceof List && !((List<?>) tasks).isEmpty()) {
                    Object top = ((List<?>) tasks).get(0);
                    Object topAct = top.getClass().getField("topActivity").get(top);
                    if (topAct instanceof ComponentName) {
                        return ((ComponentName) topAct).getPackageName();
                    }
                }
            }
        } catch (Throwable ignored) {}
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                List<ActivityManager.RunningTaskInfo> list = am.getRunningTasks(1);
                if (list != null && !list.isEmpty() && list.get(0).topActivity != null) {
                    return list.get(0).topActivity.getPackageName();
                }
            }
        } catch (Throwable ignored) {}
        return "";
    }

    private static int statusBarTopInset(Context ctx) {
        try {
            int resId = ctx.getResources().getIdentifier("status_bar_height", "dimen", "android");
            if (resId > 0) return ctx.getResources().getDimensionPixelSize(resId);
        } catch (Throwable ignored) {}
        return dp(ctx, 36);
    }

    private static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    /**
     * Soft diffuse Ask Gemini / 16-stop GoogleColors outer aura rendered strictly outside the 26dp
     * card perimeter (AGSL RuntimeShader + RenderEffect blur on API 33+, SweepGradient fallback on
     * API 30-32; pauses automatically on detach, screen off, AoD, Reduce Motion, and Battery Saver).
     */
    private static final class PopupAuraView extends View implements Choreographer.FrameCallback {
        private static final long LOOP_MS = 4400L;
        private static final long MIN_FRAME_NS = 16_000_000L;
        private static final String AURA_AGSL =
                "uniform float2 iResolution;\n"
                + "uniform float iTime;\n"
                + "uniform float uPad;\n"
                + "uniform float uRadius;\n"
                + "float sdRoundBox(float2 p, float2 b, float r) {\n"
                + "    float2 q = abs(p) - b + float2(r, r);\n"
                + "    return length(max(q, float2(0.0, 0.0))) + min(max(q.x, q.y), 0.0) - r;\n"
                + "}\n"
                + "float3 geminiPalette(float t) {\n"
                + "    float u = fract(t) * 6.0;\n"
                + "    float i = floor(u);\n"
                + "    float f = smoothstep(0.0, 1.0, fract(u));\n"
                + "    float3 c0 = float3(0.259, 0.522, 0.957);\n"
                + "    float3 c1 = float3(0.302, 0.859, 0.941);\n"
                + "    float3 c2 = float3(0.541, 0.706, 0.973);\n"
                + "    float3 c3 = float3(0.576, 0.471, 1.000);\n"
                + "    float3 c4 = float3(0.400, 0.616, 0.965);\n"
                + "    float3 c5 = float3(0.718, 0.835, 1.000);\n"
                + "    float3 a = c0; float3 b = c1;\n"
                + "    if (i >= 1.0) { a = c1; b = c2; }\n"
                + "    if (i >= 2.0) { a = c2; b = c3; }\n"
                + "    if (i >= 3.0) { a = c3; b = c4; }\n"
                + "    if (i >= 4.0) { a = c4; b = c5; }\n"
                + "    if (i >= 5.0) { a = c5; b = c0; }\n"
                + "    return mix(a, b, f);\n"
                + "}\n"
                + "half4 main(float2 fragCoord) {\n"
                + "    float2 res = max(iResolution, float2(2.0, 2.0));\n"
                + "    float2 halfRes = res * 0.5;\n"
                + "    float2 p = fragCoord - halfRes;\n"
                + "    float pad = max(uPad, 2.0);\n"
                + "    float2 boxHalf = max(halfRes - float2(pad, pad), float2(6.0, 6.0));\n"
                + "    float r = min(uRadius, min(boxHalf.x, boxHalf.y));\n"
                + "    float d = sdRoundBox(p, boxHalf, r);\n"
                + "    float angle = atan(p.y, p.x) / 6.2831853 + 0.5;\n"
                + "    float wave = 0.5 + 0.5 * sin((angle - iTime) * 6.2831853);\n"
                + "    float3 col = mix(geminiPalette(angle - iTime * 0.85), float3(0.84, 0.93, 1.00), pow(wave, 3.0) * 0.35);\n"
                + "    float core = exp(-pow((d - pad * 0.06) / (pad * 0.34), 2.0));\n"
                + "    float aura = exp(-max(d, 0.0) / (pad * 0.44)) * smoothstep(-pad * 0.30, 0.5, d);\n"
                + "    float edgeFade = 1.0 - smoothstep(pad * 0.62, pad * 0.98, d);\n"
                + "    float a = clamp((core * 0.82 + aura * 0.55) * edgeFade * 0.92, 0.0, 1.0);\n"
                + "    return half4(half3(col * a), half(a));\n"
                + "}\n";

        private final float padPx;
        private final float radiusPx;
        private final float density;
        private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint fallbackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF fallbackRect = new RectF();
        private final Matrix sweepMatrix = new Matrix();
        private RuntimeShader shader;
        private SweepGradient sweep;
        private boolean running;
        private long startMs;
        private long lastFrameNs;
        private float phase = 0.12f;

        PopupAuraView(Context ctx, float padPx) {
            super(ctx);
            this.padPx = padPx;
            this.density = ctx.getResources().getDisplayMetrics().density;
            this.radiusPx = CARD_CORNER_DP * density;
            setClickable(false);
            setFocusable(false);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setForceDarkAllowed(false);
            setWillNotDraw(false);
            fallbackPaint.setStyle(Paint.Style.STROKE);

            if (Build.VERSION.SDK_INT >= 33) {
                try {
                    shader = new RuntimeShader(AURA_AGSL);
                    shaderPaint.setShader(shader);
                } catch (Throwable ignored) {
                    shader = null;
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                try {
                    float blur = Math.min(MAX_AURA_BLUR_PX, Math.max(3f, 2.8f * density));
                    setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP));
                } catch (Throwable ignored) {}
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w > 0 && h > 0) {
                int[] pal = {0xFF4285F4, 0xFF4DDBF0, 0xFF8AB4F8, 0xFF9378FF, 0xFF669DF6, 0xFF4285F4};
                sweep = new SweepGradient(w * 0.5f, h * 0.5f, pal, null);
            }
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            sync();
        }

        @Override
        protected void onDetachedFromWindow() {
            stop();
            super.onDetachedFromWindow();
        }

        private void sync() {
            boolean anim = isAttachedToWindow() && !sDozing && isInteractive(getContext())
                    && ValueAnimator.areAnimatorsEnabled();
            if (anim) {
                if (!running) {
                    running = true;
                    startMs = SystemClock.uptimeMillis();
                    lastFrameNs = 0L;
                    Choreographer.getInstance().postFrameCallback(this);
                }
            } else {
                stop();
                invalidate();
            }
        }

        private void stop() {
            if (!running) return;
            running = false;
            try { Choreographer.getInstance().removeFrameCallback(this); } catch (Throwable ignored) {}
        }

        @Override
        public void doFrame(long frameTimeNanos) {
            if (!running) return;
            if (!isAttachedToWindow() || sDozing || !isInteractive(getContext())
                    || !ValueAnimator.areAnimatorsEnabled()) {
                stop();
                return;
            }
            if (lastFrameNs == 0L || frameTimeNanos - lastFrameNs >= MIN_FRAME_NS) {
                lastFrameNs = frameTimeNanos;
                phase = ((SystemClock.uptimeMillis() - startMs) % LOOP_MS) / (float) LOOP_MS;
                invalidate();
            }
            if (running) Choreographer.getInstance().postFrameCallback(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            if (w <= 2 || h <= 2) return;
            if (Build.VERSION.SDK_INT >= 33 && shader != null) {
                try {
                    shader.setFloatUniform("iResolution", (float) w, (float) h);
                    shader.setFloatUniform("iTime", phase);
                    shader.setFloatUniform("uPad", Math.max(2f, padPx));
                    shader.setFloatUniform("uRadius", radiusPx);
                    canvas.drawRect(0f, 0f, w, h, shaderPaint);
                    return;
                } catch (Throwable ignored) {
                    shader = null;
                }
            }
            if (sweep != null) {
                sweepMatrix.setRotate(phase * 360f, w * 0.5f, h * 0.5f);
                sweep.setLocalMatrix(sweepMatrix);
                fallbackPaint.setShader(sweep);
                fallbackPaint.setStrokeWidth(Math.max(3f * density, padPx * 0.45f));
                fallbackPaint.setAlpha(185);
                fallbackRect.set(padPx * 0.7f, padPx * 0.7f, w - padPx * 0.7f, h - padPx * 0.7f);
                canvas.drawRoundRect(fallbackRect, radiusPx, radiusPx, fallbackPaint);
            }
        }
    }
}
