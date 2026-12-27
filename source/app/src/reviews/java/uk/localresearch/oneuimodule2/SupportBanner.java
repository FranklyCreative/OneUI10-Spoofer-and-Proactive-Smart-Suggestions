package uk.localresearch.oneuimodule2;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import java.util.ArrayList;

/** Local reviews placement. No ad SDK, checkout, remote configuration or implicit web request. */
public final class SupportBanner implements DefaultLifecycleObserver,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String VERIFIED = "verified";
    private static final String HIDDEN = "hidden";
    private final View link;
    private final SharedPreferences reviews, coffee, demo;

    private static SharedPreferences store(Context context, String prefix) {
        return context.getSharedPreferences(prefix + CoffeeCode.APP, Context.MODE_PRIVATE);
    }

    public static boolean enabled() { return false; }
    public static void refreshSupport(Activity host) { }
    public static boolean adFree(Activity host) {
        return store(host, "coffee_").getBoolean(VERIFIED, false)
                || (BuildConfig.LOCAL_SUPPORT_PREVIEW && store(host, "demo_").getBoolean(VERIFIED, false));
    }

    public static void attach(Fragment owner, View root) {
        View link = root.findViewById(R.id.galaxy_reviews);
        if (link != null) owner.getViewLifecycleOwner().getLifecycle()
                .addObserver(new SupportBanner(owner.requireActivity(), link));
    }

    private SupportBanner(Activity host, View view) {
        link = view;
        reviews = store(host, "reviews_");
        coffee = store(host, "coffee_");
        demo = store(host, "demo_");
        reviews.registerOnSharedPreferenceChangeListener(this);
        coffee.registerOnSharedPreferenceChangeListener(this);
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW) demo.registerOnSharedPreferenceChangeListener(this);
        update();
    }

    private void update() {
        boolean hidden = reviews.getBoolean(HIDDEN, false) || coffee.getBoolean(VERIFIED, false)
                || (BuildConfig.LOCAL_SUPPORT_PREVIEW && demo.getBoolean(VERIFIED, false));
        link.setVisibility(hidden ? View.GONE : View.VISIBLE);
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (key == null || VERIFIED.equals(key) || HIDDEN.equals(key)) update();
    }

    @Override public void onDestroy(@NonNull LifecycleOwner owner) {
        reviews.unregisterOnSharedPreferenceChangeListener(this);
        coffee.unregisterOnSharedPreferenceChangeListener(this);
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW) demo.unregisterOnSharedPreferenceChangeListener(this);
    }

    public static boolean options(Activity host) {
        SharedPreferences preferences = store(host, "reviews_");
        SharedPreferences demo = store(host, "demo_");
        boolean verified = store(host, "coffee_").getBoolean(VERIFIED, false);
        boolean preview = BuildConfig.LOCAL_SUPPORT_PREVIEW && demo.getBoolean(VERIFIED, false);
        boolean hidden = preferences.getBoolean(HIDDEN, false);
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<Runnable> actions = new ArrayList<>();
        labels.add(host.getString(R.string.review_tip));
        actions.add(() -> ((SettingsHost)host).openUrl(CoffeePrompt.URL));
        if (!verified && !preview) {
            labels.add(host.getString(hidden ? R.string.review_show : R.string.review_hide));
            actions.add(() -> preferences.edit().putBoolean(HIDDEN, !hidden).apply());
        }
        if (BuildConfig.LOCAL_SUPPORT_PREVIEW && !verified) {
            labels.add(host.getString(preview ? R.string.review_preview_off : R.string.review_preview_on));
            actions.add(() -> demo.edit().putBoolean(VERIFIED, !preview).apply());
        }
        SeslGlassHelper.showGlassDialog(new AlertDialog.Builder(host)
                .setTitle(R.string.review_options)
                .setItems(labels.toArray(new String[0]), (dialog, which) -> actions.get(which).run())
                .setNegativeButton(android.R.string.cancel, null));
        return true;
    }
}
