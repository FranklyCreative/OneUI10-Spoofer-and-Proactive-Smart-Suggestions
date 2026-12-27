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
    private static final String PRIVACY = "privacyChange";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private final Activity host;
    private final FrameLayout slot;
    private final SharedPreferences store;
    private boolean resumed, requesting, consentReady, destroyed;
    private boolean attempted;
    private static boolean privacyOpen;
    private final android.view.ViewTreeObserver.OnGlobalLayoutListener layout = this::refresh;
    private final android.view.ViewTreeObserver.OnWindowFocusChangeListener focus = focused -> {
        if (focused) refresh();
    };
    private final View.OnAttachStateChangeListener attachment = new View.OnAttachStateChangeListener() {
        @Override public void onViewAttachedToWindow(View view) {
            view.getViewTreeObserver().addOnGlobalLayoutListener(layout);
            view.getViewTreeObserver().addOnWindowFocusChangeListener(focus);
            view.post(SupportBanner.this::refresh);
        }
        @Override public void onViewDetachedFromWindow(View view) {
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

    public static void attach(Fragment owner, FrameLayout slot) {
        SupportBanner banner = new SupportBanner(owner.requireActivity(), slot);
        owner.getViewLifecycleOwner().getLifecycle().addObserver(banner);
    }

    private SupportBanner(Activity host, FrameLayout slot) {
        this.host = host;
        this.slot = slot;
        store = prefs(host);
        store.registerOnSharedPreferenceChangeListener(this);
        // Keep a measurable, zero-height row. Only a filled ad owns margins.
        slot.setVisibility(View.VISIBLE);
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
        if (CoffeeCode.valid(code) && !BuildConfig.SUPPORT_ORIGIN.isEmpty() &&
                (store.getBoolean(PENDING, false) ||
                 (store.getBoolean(ACTIVE, false) && System.currentTimeMillis() - store.getLong(LAST, 0) > 86400000L))) {
            // Only auto-check an unfinished checkout on return from the browser.
            store.edit().putBoolean(PENDING, false).apply();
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
        if (!ACTIVE.equals(key) && !PRIVACY.equals(key)) return;
        clear();
        consentReady = false;
        refresh();
    }

    private boolean eligible() {
        return resumed && !destroyed && !privacyOpen && !host.isFinishing() && !host.isDestroyed()
                && !store.getBoolean(ACTIVE, false) && slot.isAttachedToWindow() && slot.isShown()
                && BannerSpace.fits(slot.getWidth() - slot.getPaddingLeft() - slot.getPaddingRight(),
                    slot.getRootView().getHeight(), slot.getResources().getDisplayMetrics().density);
    }

    private void refresh() {
        if (!eligible()) { clear(); return; }
        if (requesting || attempted || ad != null || !host.hasWindowFocus()) return;
        attempted = true;
        if (consentReady) { load(); return; }
        requesting = true;
        ConsentInformation consent = UserMessagingPlatform.getConsentInformation(host);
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
        AdView next = new AdView(host);
        ad = next;
        next.setAdUnitId(BuildConfig.BANNER_UNIT);
        next.setAdSize(AdSize.BANNER);
        next.setAdListener(new AdListener() {
            @Override public void onAdLoaded() {
                if (ad != next || next.getParent() != null) return;
                if (!eligible() || !UserMessagingPlatform.getConsentInformation(host).canRequestAds()) {
                    clear();
                    return;
                }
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
            labels.add(host.getString(active ? R.string.ad_test_on : R.string.ad_test_off));
            actions.add(() -> p.edit().putBoolean(ACTIVE, !active).apply());
            labels.add(host.getString(R.string.ad_tip_only));
            actions.add(() -> browser(host));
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
                actions.add(() -> copy(host, saved));
            }
            labels.add(host.getString(R.string.ad_restore));
            actions.add(() -> restore(host));
        }
        if (UserMessagingPlatform.getConsentInformation(host).getPrivacyOptionsRequirementStatus()
                == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED) {
            labels.add(host.getString(R.string.ad_privacy));
            actions.add(() -> {
                privacyOpen = true;
                p.edit().putLong(PRIVACY, System.nanoTime()).apply();
                UserMessagingPlatform.showPrivacyOptionsForm(host, error -> {
                    privacyOpen = false;
                    if (error == null) p.edit().putLong(PRIVACY, System.nanoTime()).apply();
                    else toast(host, R.string.ad_unavailable);
                });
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
                    p.edit().putString(CODE, secret).putBoolean(PENDING, true).apply();
                    copy(host, note);
                    browser(host);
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
        host.getSystemService(ClipboardManager.class).setPrimaryClip(clip);
        toast(host, R.string.ad_copied);
    }

    private static void toast(Activity host, int message) {
        if (!host.isFinishing() && !host.isDestroyed()) Toast.makeText(host, message, Toast.LENGTH_LONG).show();
    }

    private static void browser(Activity host) {
        try { host.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(TIP))); }
        catch (android.content.ActivityNotFoundException e) { toast(host, R.string.ad_unavailable); }
    }

    private static void verify(Activity host, String code, boolean manual) {
        SharedPreferences p = prefs(host);
        IO.execute(() -> {
            String result = check(code);
            host.runOnUiThread(() -> {
                boolean current = code.equals(p.getString(CODE, ""));
                if (!manual && !current) return;
                if ("active".equals(result)) {
                    boolean changed = !p.getBoolean(ACTIVE, false);
                    p.edit().putString(CODE, code).putBoolean(ACTIVE, true).putBoolean(PENDING, false)
                            .putLong(LAST, System.currentTimeMillis()).apply();
                    if (changed || manual) toast(host, R.string.ad_active);
                } else if ("refunded".equals(result) && current) {
                    p.edit().remove(CODE).remove(ACTIVE).remove(PENDING).apply();
                    toast(host, R.string.ad_refunded);
                } else if (manual) {
                    toast(host, "pending".equals(result) ? R.string.ad_pending : R.string.ad_unavailable);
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
            c.setRequestProperty("Content-Type", "text/plain");
            c.setDoOutput(true);
            try (OutputStream out = c.getOutputStream()) { out.write(code.getBytes(StandardCharsets.US_ASCII)); }
            if (c.getResponseCode() != 200) return "";
            try (InputStream in = c.getInputStream()) {
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                for (int b; (b = in.read()) >= 0 && bytes.size() < 32;) bytes.write(b);
                return bytes.toString("US-ASCII").trim();
            }
        } catch (java.io.IOException e) { return ""; }
        finally { if (c != null) c.disconnect(); }
    }
}
