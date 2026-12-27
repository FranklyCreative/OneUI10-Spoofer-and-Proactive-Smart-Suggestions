package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.AppCompatEditText;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import com.google.ads.mediation.admob.AdMobAdapter;
import com.google.android.gms.ads.AdListener;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.AdSize;
import com.google.android.gms.ads.AdView;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.ump.ConsentInformation;
import com.google.android.ump.ConsentRequestParameters;
import com.google.android.ump.UserMessagingPlatform;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Owned by the app's own scrolling page. No ad views in media, notifications or system UI. */
public final class SupportBanner implements DefaultLifecycleObserver,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TIP = "https://buymeacoffee.com/frankonedigital";
    private static final String ACTIVE = "verified";
    private static final String CODE = "restore";
    private static final String PENDING = "pending";
    private static final String LAST = "lastCheck";
    private static final String LAST_ATTEMPT = "lastAttempt";
    private static final CoffeeVerification checks = new CoffeeVerification();
    private static final String PRIVACY = "privacyChange";
    static final String TEST_BANNER = "test_banner";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Activity host;
    private View pane;
    private final FrameLayout slot;
    private final View reviews;
    private final SharedPreferences store;
    private boolean resumed, requesting, consentReady, destroyed;
    private boolean attempted;
    private static WeakReference<Activity> privacyDialog;
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener layout = this::refresh;
    private final android.view.ViewTreeObserver.OnWindowFocusChangeListener focus = focused -> {
        if (focused) refresh();
    };
    private final View.OnAttachStateChangeListener attachment = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View view) {
            pane = view.getRootView().findViewById(R.id.settings_coordinator);
            view.getViewTreeObserver().addOnGlobalLayoutListener(layout);
            view.getViewTreeObserver().addOnWindowFocusChangeListener(focus);
            view.post(SupportBanner.this::refresh);
        }
        @Override public void onViewDetachedFromWindow(View view) {
            pane = null;
            view.getViewTreeObserver().removeOnGlobalLayoutListener(layout);
            view.getViewTreeObserver().removeOnWindowFocusChangeListener(focus);
            clear();
        }
    };
    private AdView ad;

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences((BuildConfig.SUPPORT_ORIGIN.isEmpty() ? "demo_" : "coffee_") + CoffeeCode.APP, Context.MODE_PRIVATE);
    }

    public static boolean enabled() { return true; }
    public static boolean adFree(Activity host) { return prefs(host).getBoolean(ACTIVE, false); }

    public static void attach(Fragment owner, View root) {
        FrameLayout slot = root.findViewById(R.id.support_banner);
        if (slot == null) return;
        SupportBanner banner = new SupportBanner(owner.requireActivity(), slot, root.findViewById(R.id.galaxy_reviews));
        owner.getViewLifecycleOwner().getLifecycle().addObserver(banner);
    }

    private SupportBanner(Activity host, FrameLayout slot, View reviews) {
        this.host = host;
        this.slot = slot;
        this.reviews = reviews;
        store = prefs(host);
        store.registerOnSharedPreferenceChangeListener(this);
        // Keep a measurable, zero-height row. Only a filled ad owns margins.
        updatePlacement();
        slot.addOnAttachStateChangeListener(attachment);
        if (slot.isAttachedToWindow()) attachment.onViewAttachedToWindow(slot);
    }

    @Override public void onResume(@NonNull LifecycleOwner owner) {
        resumed = true;
        attempted = false;
        refresh();
    }

    public static void refreshSupport(Activity host) {
        SharedPreferences store = prefs(host);
        String code = store.getString(CODE, "");
        if (!BuildConfig.SUPPORT_ORIGIN.isEmpty() && CoffeeCode.valid(code)
                && CoffeeVerification.due(store.getBoolean(ACTIVE, false), store.getBoolean(PENDING, false),
                    store.getLong(LAST, 0L), store.getLong(LAST_ATTEMPT, 0L), System.currentTimeMillis())) {
            verify(host, code, false);
        }
    }

    @Override public void onPause(@NonNull LifecycleOwner owner) {
        resumed = false;
        clear();
    }

    @Override public void onDestroy(@NonNull LifecycleOwner owner) {
        destroyed = true;
        slot.removeOnAttachStateChangeListener(attachment);
        if (slot.isAttachedToWindow()) {
            slot.getViewTreeObserver().removeOnGlobalLayoutListener(layout);
            slot.getViewTreeObserver().removeOnWindowFocusChangeListener(focus);
        }
        store.unregisterOnSharedPreferenceChangeListener(this);
        clear();
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key != null && !ACTIVE.equals(key) && !PRIVACY.equals(key) && !TEST_BANNER.equals(key)) return;
        clear();
        updatePlacement();
        consentReady = false;
        refresh();
    }

    private static boolean bannerMode(SharedPreferences prefs) {
        return !BuildConfig.SUPPORT_ORIGIN.isEmpty() || prefs.getBoolean(TEST_BANNER, false);
    }

    private void updatePlacement() {
        // Direct downloads show a local reviews link until the publisher configuration
        // is ready. Preview testers can request Google's demo unit explicitly.
        boolean show = !store.getBoolean(ACTIVE, false);
        boolean banner = bannerMode(store);
        reviews.setVisibility(show && !banner ? View.VISIBLE : View.GONE);
        slot.setVisibility(show && banner ? View.VISIBLE : View.GONE);
    }

    private static boolean privacyOpen() {
        Activity owner = privacyDialog == null ? null : privacyDialog.get();
        return owner != null && !owner.isFinishing() && !owner.isDestroyed();
    }

    private boolean eligible() {
        // The decor can span both halves of a tabletop fold. Only the inset pane
        // containing Home is available to the scrolling banner.
        return resumed && !destroyed && bannerMode(store) && !privacyOpen() && !host.isFinishing() && !host.isDestroyed()
                && !store.getBoolean(ACTIVE, false) && slot.isAttachedToWindow() && slot.isShown()
                && pane != null && BannerSpace.fits(slot.getWidth() - slot.getPaddingLeft() - slot.getPaddingRight(),
                    pane.getHeight(), slot.getResources().getDisplayMetrics().density);
    }

    private void refresh() {
        if (!eligible()) { clear(); return; }
        if (requesting || attempted || ad != null || !host.hasWindowFocus()) return;
        attempted = true;
        ConsentInformation consent = UserMessagingPlatform.getConsentInformation(host);
        if (consentReady && consent.canRequestAds()) { load(); return; }
        consentReady = false;
        requesting = true;
        consent.requestConsentInfoUpdate(host, new ConsentRequestParameters.Builder().build(), () -> {
            if (!eligible() || !host.hasWindowFocus()) { requesting = attempted = false; return; }
            UserMessagingPlatform.loadAndShowConsentFormIfRequired(host, error -> {
                requesting = false;
                if (error != null || !eligible() || !consent.canRequestAds()) return;
                consentReady = true;
                MobileAds.initialize(host.getApplicationContext(), status -> host.runOnUiThread(this::load));
            });
        }, error -> requesting = false);
    }

    private void clear() {
        attempted = false;
        AdView old = ad;
        ad = null;
        if (old != null) {
            slot.removeView(old);
            old.destroy();
        }
    }

    private void load() {
        if (ad != null || !eligible() || !consentReady ||
                !UserMessagingPlatform.getConsentInformation(host).canRequestAds()) return;
        if (!host.hasWindowFocus()) { attempted = false; return; }
        AdView next = new AdView(host);
        ad = next;
        next.setAdUnitId(BuildConfig.BANNER_UNIT);
        next.setAdSize(AdSize.BANNER);
        next.setAdListener(new AdListener() {
            @Override public void onAdLoaded() {
                if (ad != next) return;
                if (!eligible() || !consentReady || !UserMessagingPlatform.getConsentInformation(host).canRequestAds()) {
                    clear();
                    return;
                }
                if (next.getParent() != null) return; // An automatic refresh of the existing view.
                float density = slot.getResources().getDisplayMetrics().density;
                FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                        Math.round(320 * density), Math.round(50 * density), Gravity.CENTER_HORIZONTAL);
                lp.topMargin = lp.bottomMargin = Math.round(24 * density);
                slot.addView(next, lp);
            }
            @Override public void onAdFailedToLoad(@NonNull LoadAdError error) {
                if (ad != next) return;
                clear();
                attempted = true; // Avoid retry loops on no-fill or network failure.
            }
        });
        Bundle extras = new Bundle();
        extras.putString("npa", "1");
        next.loadAd(new AdRequest.Builder().addNetworkExtrasBundle(AdMobAdapter.class, extras).build());
    }

    private static AlertDialog show(AlertDialog.Builder b) {
        return SeslGlassHelper.showGlassDialog(b);
    }

    public static boolean options(Activity host) {
        SharedPreferences p = prefs(host);
        boolean active = p.getBoolean(ACTIVE, false);
        boolean demo = BuildConfig.SUPPORT_ORIGIN.isEmpty();
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        if (demo) {
            if (!active) {
                labels.add(host.getString(bannerMode(p) ? R.string.show_reviews : R.string.show_test_ad));
                actions.add(() -> p.edit().putBoolean(TEST_BANNER, !bannerMode(p)).apply());
            }
            labels.add(host.getString(active ? R.string.ad_test_on : R.string.ad_test_off));
            actions.add(() -> p.edit().putBoolean(ACTIVE, !active).apply());
            labels.add(host.getString(R.string.ad_tip_only));
            actions.add(() -> {
                try { browser(host); }
                catch (RuntimeException blocked) { toast(host, R.string.ad_unavailable); }
            });
        } else {
            if (!active) {
                labels.add(host.getString(R.string.ad_remove));
                actions.add(() -> support(host));
            }
            String saved = p.getString(CODE, "");
            if (CoffeeCode.valid(saved)) {
                labels.add(host.getString(R.string.ad_check));
                actions.add(() -> verify(host, saved, true));
                labels.add(host.getString(R.string.ad_keep));
                actions.add(() -> {
                    try { copy(host, saved); }
                    catch (RuntimeException blocked) { toast(host, R.string.ad_unavailable); }
                });
            }
            labels.add(host.getString(R.string.ad_restore));
            actions.add(() -> restore(host));
        }
        if (bannerMode(p) && UserMessagingPlatform.getConsentInformation(host).getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            labels.add(host.getString(R.string.ad_privacy));
            actions.add(() -> {
                if (privacyOpen()) return;
                WeakReference<Activity> dialog = new WeakReference<>(host);
                privacyDialog = dialog;
                p.edit().putLong(PRIVACY, System.nanoTime()).apply();
                try {
                    UserMessagingPlatform.showPrivacyOptionsForm(host, error -> {
                        if (privacyDialog != dialog) return;
                        privacyDialog = null;
                        if (error == null) p.edit().putLong(PRIVACY, System.nanoTime()).apply();
                        else toast(dialog.get(), R.string.ad_unavailable);
                    });
                } catch (RuntimeException blocked) {
                    if (privacyDialog == dialog) privacyDialog = null;
                    toast(host, R.string.ad_unavailable);
                }
            });
        }
        labels.add(host.getString(R.string.ad_data));
        actions.add(() -> show(new AlertDialog.Builder(host).setTitle(R.string.ad_data)
                .setMessage(R.string.ad_data_info).setPositiveButton(android.R.string.ok, null)));
        show(new AlertDialog.Builder(host).setTitle(demo ? R.string.ad_demo :
                active ? R.string.ad_active : R.string.ad_title)
                .setItems(labels.toArray(new String[0]), (d, i) -> actions.get(i).run())
                .setNegativeButton(android.R.string.cancel, null));
        return true;
    }

    private static void support(Activity host) {
        SharedPreferences p = prefs(host);
        String code = p.getString(CODE, "");
        final String secret = CoffeeCode.valid(code) ? code : CoffeeCode.create();
        String note = CoffeeCode.note(secret);
        show(new AlertDialog.Builder(host).setTitle(R.string.ad_remove)
                .setMessage(host.getString(R.string.ad_explain, note))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.ad_open, (d, i) -> {
                    if (p.getBoolean(ACTIVE, false)) { toast(host, R.string.ad_active); return; }
                    if (checks.busy() || !code.equals(p.getString(CODE, ""))) {
                        toast(host, R.string.ad_unavailable);
                        return;
                    }
                    boolean launched = CoffeeVerification.handoff(() -> copy(host, note), () -> browser(host),
                            () -> p.edit().putString(CODE, secret).putBoolean(PENDING, true)
                                    .remove(LAST_ATTEMPT).remove(LAST).apply());
                    if (!launched) toast(host, R.string.ad_unavailable);
                }));
    }

    private static void restore(Activity host) {
        AppCompatEditText input = new AppCompatEditText(host);
        input.setHint(CoffeeCode.APP + "-…");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        AlertDialog dialog = show(new AlertDialog.Builder(host).setTitle(R.string.ad_restore)
                .setView(input).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.ad_check, null));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String code = input.getText().toString().trim();
            if (!CoffeeCode.valid(code)) { input.setError(host.getString(R.string.ad_invalid)); return; }
            dialog.dismiss();
            verify(host, code, true);
        });
    }

    private static void copy(Activity host, String text) {
        ClipData clip = ClipData.newPlainText("Coffee", text);
        android.os.PersistableBundle extras = new android.os.PersistableBundle();
        extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
        clip.getDescription().setExtras(extras);
        ClipboardManager clipboard = host.getSystemService(ClipboardManager.class);
        if (clipboard == null) throw new IllegalStateException("Clipboard unavailable");
        clipboard.setPrimaryClip(clip);
        toast(host, R.string.ad_copied);
    }

    private static void toast(Activity host, int message) {
        if (host != null && !host.isFinishing() && !host.isDestroyed()) {
            Toast.makeText(host, message, Toast.LENGTH_LONG).show();
        }
    }

    private static void browser(Activity host) {
        host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(TIP)));
    }

    private static void verify(Activity host, String code, boolean manual) {
        if (BuildConfig.SUPPORT_ORIGIN.isEmpty() || !CoffeeCode.valid(code)) return;
        SharedPreferences p = prefs(host);
        String before = p.getString(CODE, "");
        if ((!manual && !code.equals(before)) || !checks.begin(code, manual)) return;
        // Throttle scheduled attempts, including failures. A different restore
        // code must not reset the check schedule for the current entitlement.
        if (code.equals(before)) p.edit().putLong(LAST_ATTEMPT, System.currentTimeMillis()).apply();
        WeakReference<Activity> window = new WeakReference<>(host);
        java.util.concurrent.Executor main = host.getApplicationContext().getMainExecutor();
        IO.execute(() -> {
            String result = check(code);
            main.execute(() -> {
                boolean feedback = checks.finish(code);
                String current = p.getString(CODE, "");
                switch (CoffeeVerification.outcome(result, code, before, current, manual)) {
                    case ACTIVATE:
                        boolean changed = !p.getBoolean(ACTIVE, false);
                        long now = System.currentTimeMillis();
                        p.edit().putString(CODE, code).putBoolean(ACTIVE, true).remove(PENDING)
                                .putLong(LAST, now).putLong(LAST_ATTEMPT, now).apply();
                        if (changed || feedback) toast(window.get(), R.string.ad_active);
                        break;
                    case REVOKE:
                        p.edit().remove(CODE).remove(ACTIVE).remove(PENDING)
                                .remove(LAST).remove(LAST_ATTEMPT).apply();
                        toast(window.get(), R.string.ad_refunded);
                        break;
                    case PENDING:
                        if (feedback) toast(window.get(), R.string.ad_pending);
                        break;
                    case UNAVAILABLE:
                        if (feedback) toast(window.get(), R.string.ad_unavailable);
                        break;
                    case STALE:
                        break;
                }
            });
        });
    }

    // An outage, pending payment or bad restore attempt must not revoke a paid user's entitlement.
    private static String check(String code) {
        HttpsURLConnection c = null;
        try {
            c = (HttpsURLConnection) new URL(BuildConfig.SUPPORT_ORIGIN + "/v1/verify").openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(7000);
            c.setReadTimeout(7000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("Cache-Control", "no-store");
            c.setRequestProperty("Content-Type", "text/plain");
            c.setDoOutput(true);
            byte[] body = code.getBytes(StandardCharsets.US_ASCII);
            c.setFixedLengthStreamingMode(body.length);
            try (OutputStream out = c.getOutputStream()) { out.write(body); }
            if (c.getResponseCode() != 200) return "";
            try (InputStream in = c.getInputStream()) {
                return CoffeeVerification.readReply(in);
            }
        } catch (java.io.IOException | RuntimeException e) { return ""; }
        finally {
            if (c != null) try { c.disconnect(); } catch (RuntimeException ignored) { }
        }
    }
}
